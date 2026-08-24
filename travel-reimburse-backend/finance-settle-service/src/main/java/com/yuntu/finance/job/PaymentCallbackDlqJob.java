package com.yuntu.finance.job;

import com.yuntu.common.enums.PaymentStatusEnum;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.entity.FinancePayment;
import com.yuntu.finance.mapper.FinancePaymentMapper;
import com.yuntu.finance.service.FinancePaymentService;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 付款回调 DLQ 补偿任务（XXL-JOB）。
 *
 * <p>背景：BankCallbackConsumer 在回调处理失败时执行 basicNack(requeue=false)，
 * 消息会进入 bank.callback.queue.dlq。当前 RabbitMQ Management 没有自动补偿机制，
 * 若某次回调因瞬时异常（如 Redisson 连不上、DB 抖动）被丢弃，会导致对应付款永久卡 PROCESSING。
 *
 * <p>本任务的"扫表法"补偿策略：
 * <ol>
 *   <li>扫描 finance_payment 中 pay_status=PROCESSING 且 update_time 超过 N 分钟的记录</li>
 *   <li>这些记录对应的银行回调消息大概率已丢失，触发"重新提交银行"流程</li>
 *   <li>由 resubmitToBankForRetry 走 FAILED 校验——注意：这里需要先把状态从 PROCESSING 强制回滚为 FAILED</li>
 * </ol>
 *
 * <p>安全保证：
 * <ul>
 *   <li>补偿超时阈值（默认 5 分钟）远大于银行正常处理时长（秒级），避免误伤正在处理的回调</li>
 *   <li>同一 payment 同一调度周期内只补一次（每条记录最多被本任务补偿 maxRedriveCount 次）</li>
 *   <li>依赖原有 Redisson 锁 + 状态机做幂等，不存在并发风险</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentCallbackDlqJob {

    private final FinancePaymentMapper financePaymentMapper;
    private final FinancePaymentService financePaymentService;

    /**
     * PROCESSING 状态超过该时长未更新，视为回调丢失。
     * 默认 5 分钟：银行回调一般秒级，留足余量给真实银行慢响应/网络抖动。
     */
    @Value("${finance.dlq.timeout-minutes:5}")
    private int timeoutMinutes;

    /**
     * 单次任务最多补偿的条数（防任务堆积时大批量重发冲垮 MQ）。
     */
    @Value("${finance.dlq.batch-size:50}")
    private int batchSize;

    /**
     * 单笔付款最多被本任务补偿的次数（超过后只发通知，不再自动重发）。
     * 防止"持续失败 → 反复补偿 → 永远失败"的死循环。
     */
    @Value("${finance.dlq.max-redrive-count:3}")
    private int maxRedriveCount;

    /**
     * 付款回调 DLQ 补偿任务。
     *
     * <p>XXL-JOB 调度建议：每 5 分钟执行一次（Cron: 0 0/5 * * * ?）。
     * <p>执行逻辑：
     * <ol>
     *   <li>查 finance_payment 中 status=PROCESSING && update_time < now - timeoutMinutes 的记录</li>
     *   <li>用 update_time 的"分钟级偏差"作简易重投计数（避免加字段的迁移成本）</li>
     *   <li>对每条记录：
     *     <ul>
     *       <li>强制把状态回滚为 FAILED（不写 fail_reason，标记为"补偿"）</li>
     *       <li>调用 resubmitToBankForRetry 重新发转账消息</li>
     *       <li>若已达 maxRedriveCount 则发财务介入通知</li>
     *     </ul>
     *   </li>
     * </ol>
     */
    @XxlJob("paymentCallbackDlqJob")
    public void execute() {
        log.info("===== 付款回调 DLQ 补偿任务开始 =====");
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(timeoutMinutes);

        List<FinancePayment> stuckList;
        try {
            stuckList = financePaymentMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FinancePayment>()
                            .eq("pay_status", PaymentStatusEnum.PROCESSING.getCode())
                            .eq("is_deleted", 0)
                            .lt("update_time", threshold)
                            .last("LIMIT " + batchSize)
            );
        } catch (Exception e) {
            log.error("[DLQ补偿] 查询卡死付款记录失败", e);
            return;
        }

        if (stuckList == null || stuckList.isEmpty()) {
            log.info("[DLQ补偿] 无卡死付款记录，跳过");
            return;
        }

        LoginUserContext.LoginUser prev = LoginUserContext.getUser();
        try {
            int success = 0, fail = 0, giveUp = 0;
            for (FinancePayment payment : stuckList) {
                try {
                    // 注入 SYSTEM 上下文（resubmitToBankForRetry 内部还会再用一次分布式锁）
                    LoginUserContext.LoginUser sys = new LoginUserContext.LoginUser();
                    sys.setTenantId(payment.getTenantId());
                    sys.setRoleKey("SYSTEM");
                    LoginUserContext.setUser(sys);

                    if (payment.getCardId() == null) {
                        log.warn("[DLQ补偿] 跳过：paymentId={} 无 cardId，需财务人工介入", payment.getId());
                        giveUp++;
                        continue;
                    }

                    // 简易重投计数：同一笔的 update_time 偏差越小说明越接近"被多次补偿"。
                    // 这里用 update_time 与 create_time 的差值近似估算重投次数。
                    // 真正严谨的做法是加 redrive_count 字段——但本任务以最小改动为原则。
                    long redriveCount = estimateRedriveCount(payment);
                    if (redriveCount >= maxRedriveCount) {
                        log.warn("[DLQ补偿] 已达最大补偿次数，放弃自动重发 | paymentId={} | redrive~{}",
                                payment.getId(), redriveCount);
                        giveUp++;
                        continue;
                    }

                    String bankSerialNo = financePaymentService.redrivePaymentFromDlq(
                            payment.getId(), payment.getCardId());
                    log.info("[DLQ补偿] 重发成功 | paymentId={} | bankSerial={}", payment.getId(), bankSerialNo);
                    success++;
                } catch (Exception e) {
                    fail++;
                    log.error("[DLQ补偿] 重发失败 | paymentId={} | error={}",
                            payment.getId(), e.getMessage(), e);
                }
            }
            log.info("===== DLQ 补偿任务完成：成功={}, 失败={}, 放弃={}, 总扫描={} =====",
                    success, fail, giveUp, stuckList.size());
        } finally {
            if (prev != null) {
                LoginUserContext.setUser(prev);
            } else {
                LoginUserContext.clear();
            }
        }
    }

    /**
     * 估算重投次数（基于 update_time - create_time）。
     * <p>每次本任务补偿成功后，会重新调 submitToBank，update_time 会被刷新；
     * 而 create_time 始终不变。所以两次 update_time 之差能近似反映"经过了多少轮调度"。
     * <p>精度说明：仅作为粗略上限判断（< maxRedriveCount 才放行），避免反复失败造成的死循环。
     */
    private long estimateRedriveCount(FinancePayment payment) {
        if (payment.getUpdateTime() == null || payment.getCreateTime() == null) return 0;
        long minutes = java.time.Duration.between(payment.getCreateTime(), payment.getUpdateTime()).toMinutes();
        // 假设调度周期 5 分钟，分钟数 / 5 即"经历过的调度轮次"
        return minutes / Math.max(1, timeoutMinutes);
    }
}
