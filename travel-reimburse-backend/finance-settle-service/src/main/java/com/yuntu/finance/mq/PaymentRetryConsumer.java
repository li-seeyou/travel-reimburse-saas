package com.yuntu.finance.mq;

import com.rabbitmq.client.Channel;
import com.yuntu.common.entity.SysNotification;
import com.yuntu.common.enums.PaymentStatusEnum;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.config.RabbitMQConfig;
import com.yuntu.finance.entity.FinancePayment;
import com.yuntu.finance.mapper.FinancePaymentMapper;
import com.yuntu.finance.mapper.SysNotificationMapper;
import com.yuntu.finance.service.FinancePaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * ============================================================
 * 付款失败重试消费者（PaymentRetryConsumer）
 * ============================================================
 *
 * 监听 payment.retry.handle.queue，处理 30s 延迟后的付款重试消息。
 *
 * 重试状态机：
 *   首次失败（doProcessBankCallbackFail）→ 发 retryCount=0 延迟消息
 *       ↓ 30s 后
 *   消费者收到 retryCount=0
 *     · payment.status=FAILED → 调用 retryPayment + submitToBank → 发 retryCount=1
 *     · payment.status≠FAILED → 静默丢弃（已成功或处理中）
 *       ↓ 30s 后（若仍失败）
 *   消费者收到 retryCount=1 → 同上 → 发 retryCount=2
 *       ↓ 30s 后（若仍失败）
 *   消费者收到 retryCount=2 → 同上 → 发 retryCount=3
 *       ↓ 30s 后（若仍失败）
 *   消费者收到 retryCount=3 (== maxRetry) → 不再重试，发通知给财务
 *
 * 关键设计：
 *  - 业务幂等：消费者校验 payment.payStatus，非 FAILED 则静默丢弃
 *  - 重试上限：retryCount >= maxRetry 时只发通知，不再投递下一条延迟消息
 *  - 租户上下文切换：消息处理线程无登录态，手动注入 tenantId
 *  - 手动 ACK：处理成功才 ack，异常 nack 不重回（避免无限循环）
 * ============================================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentRetryConsumer {

    private final FinancePaymentMapper financePaymentMapper;
    private final FinancePaymentService paymentService;
    private final SysNotificationMapper sysNotificationMapper;
    private final JdbcTemplate jdbcTemplate;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_RETRY_HANDLE_QUEUE)
    public void handlePaymentRetry(@Payload PaymentRetryMessage message,
                                   Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        LoginUserContext.LoginUser prev = LoginUserContext.getUser();
        try {
            LoginUserContext.LoginUser sysUser = new LoginUserContext.LoginUser();
            sysUser.setTenantId(message.getTenantId());
            sysUser.setRoleKey("SYSTEM");
            LoginUserContext.setUser(sysUser);

            log.info("[付款重试] 收到延迟消息 | paymentId={} | retryCount={}/{}",
                    message.getPaymentId(), message.getRetryCount(), message.getMaxRetry());

            FinancePayment payment = financePaymentMapper.selectById(message.getPaymentId());
            if (payment == null) {
                log.warn("[付款重试] 付款记录不存在，丢弃 | paymentId={}", message.getPaymentId());
                channel.basicAck(tag, false);
                return;
            }

            // 幂等：非 FAILED 状态静默丢弃（已成功 / 处理中 / 已被人工取消）
            if (payment.getPayStatus() == null
                    || payment.getPayStatus() != PaymentStatusEnum.FAILED.getCode()) {
                log.info("[付款重试] 非失败状态，跳过 | paymentId={} | status={}",
                        message.getPaymentId(), payment.getPayStatus());
                channel.basicAck(tag, false);
                return;
            }

            int maxRetry = message.getMaxRetry() != null ? message.getMaxRetry() : RabbitMQConfig.PAYMENT_RETRY_MAX;
            int currentRetry = message.getRetryCount() != null ? message.getRetryCount() : 0;

            // 达到上限：发通知给财务，不再重试
            if (currentRetry >= maxRetry) {
                log.warn("[付款重试] 已达最大重试次数，发通知给财务 | paymentId={} | retryCount={}",
                        message.getPaymentId(), currentRetry);
                sendMaxRetryNotification(payment, message);
                channel.basicAck(tag, false);
                return;
            }

            // 执行重试：retryPayment(FAILED→PROCESSING) + submitToBank(发转账消息)
            try {
                paymentService.retryPayment(message.getPaymentId());
                // 复用原 cardId 重试；若 cardId 为空则由财务人工介入
                if (message.getCardId() != null) {
                    paymentService.submitToBank(message.getPaymentId(), message.getCardId());
                    log.info("[付款重试] 重试已提交银行 | paymentId={} | retryCount={}",
                            message.getPaymentId(), currentRetry + 1);
                } else {
                    log.warn("[付款重试] cardId 为空，无法自动重试银行提交 | paymentId={}",
                            message.getPaymentId());
                    sendMaxRetryNotification(payment, message);
                    channel.basicAck(tag, false);
                    return;
                }

                // 投递下一条延迟消息（若下次回调仍失败，30s 后再次重试）
                sendNextRetryMessage(message, currentRetry + 1);
            } catch (Exception e) {
                log.error("[付款重试] 重试执行异常 | paymentId={} | error={}",
                        message.getPaymentId(), e.getMessage(), e);
                // 不重回队列，发通知给财务人工处理
                sendMaxRetryNotification(payment, message);
            }

            channel.basicAck(tag, false);

        } catch (Exception e) {
            log.error("[付款重试] 处理异常 | paymentId={} | error={}",
                    message.getPaymentId(), e.getMessage(), e);
            channel.basicNack(tag, false, false);
        } finally {
            if (prev != null) {
                LoginUserContext.setUser(prev);
            } else {
                LoginUserContext.clear();
            }
        }
    }

    /**
     * 投递下一条重试延迟消息（TTL 30s 后再消费）。
     */
    private void sendNextRetryMessage(PaymentRetryMessage current, int nextRetryCount) {
        try {
            PaymentRetryMessage next = PaymentRetryMessage.builder()
                    .paymentId(current.getPaymentId())
                    .tenantId(current.getTenantId())
                    .cardId(current.getCardId())
                    .retryCount(nextRetryCount)
                    .maxRetry(current.getMaxRetry())
                    .failReason(current.getFailReason())
                    .firstFailTime(current.getFirstFailTime())
                    .build();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.PAYMENT_RETRY_DELAY_EXCHANGE,
                    RabbitMQConfig.PAYMENT_RETRY_DELAY_ROUTING_KEY,
                    next);
            log.info("[付款重试] 已投递下一条延迟消息 | paymentId={} | nextRetryCount={}",
                    current.getPaymentId(), nextRetryCount);
        } catch (Exception e) {
            log.error("[付款重试] 投递下一条延迟消息失败 | paymentId={} | error={}",
                    current.getPaymentId(), e.getMessage());
        }
    }

    /**
     * 达到最大重试次数或重试异常时，发通知给财务人员人工介入。
     */
    private void sendMaxRetryNotification(FinancePayment payment, PaymentRetryMessage message) {
        Long financeEmpId = payment.getFinanceEmpId();
        // 兜底：payment 上没有 financeEmpId 时，查租户内第一个 FINANCE 角色员工
        if (financeEmpId == null) {
            try {
                var rs = jdbcTemplate.queryForRowSet(
                        "SELECT id FROM sys_employee WHERE tenant_id = ? AND role_key = 'FINANCE' " +
                                "AND status = 1 AND is_deleted = 0 LIMIT 1",
                        payment.getTenantId());
                if (rs.next()) {
                    financeEmpId = rs.getLong("id");
                }
            } catch (Exception e) {
                log.warn("[付款重试] 查询财务人员失败 | tenantId={} | error={}",
                        payment.getTenantId(), e.getMessage());
            }
        }
        if (financeEmpId == null) {
            log.warn("[付款重试] 无财务人员可通知 | paymentId={}", payment.getId());
            return;
        }

        String paymentNo = payment.getPaymentNo() != null ? payment.getPaymentNo() : String.valueOf(payment.getId());
        BigDecimal amount = payment.getPayAmount() != null ? payment.getPayAmount() : BigDecimal.ZERO;
        String failReason = message.getFailReason() != null ? message.getFailReason() : "未知";
        String firstFailTimeStr = message.getFirstFailTime() != null
                ? message.getFirstFailTime().format(TIME_FORMATTER)
                : "未知";

        SysNotification notification = new SysNotification();
        notification.setTenantId(payment.getTenantId());
        notification.setTargetEmpId(financeEmpId);
        notification.setType(SysNotification.TYPE_REMIND);
        notification.setTitle(String.format("付款重试失败，需人工介入：%s", paymentNo));
        notification.setContent(String.format(
                "您好，付款单【%s】（金额：%.2f 元）经过 %d 次自动重试后仍失败，请人工核查处理。" +
                        "首次失败时间：%s，最近失败原因：%s。",
                paymentNo, amount,
                message.getMaxRetry() != null ? message.getMaxRetry() : RabbitMQConfig.PAYMENT_RETRY_MAX,
                firstFailTimeStr, failReason));
        notification.setBizType(SysNotification.BIZ_TYPE_EXPENSE);
        notification.setBizId(payment.getBillId());
        notification.setIsRead(0);

        try {
            sysNotificationMapper.insert(notification);
            log.info("[付款重试] 已发送人工介入通知 | paymentId={} | financeEmpId={}",
                    payment.getId(), financeEmpId);
        } catch (Exception e) {
            log.error("[付款重试] 发送通知失败 | paymentId={} | error={}",
                    payment.getId(), e.getMessage());
        }
    }
}
