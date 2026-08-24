package com.yuntu.finance.job;

import com.yuntu.finance.entity.FinanceConfig;
import com.yuntu.finance.service.FinanceConfigService;
import com.yuntu.finance.service.NotificationService;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 月度关账提醒任务（XXL-JOB）
 * <p>
 * <b>2026-08-17 业务侧确认：不再自动关账，仅发提醒通知给财务人员。</b>
 *
 * <p>执行逻辑：
 * <ol>
 *   <li>每天凌晨 1 点跑一次（与旧 monthClosingJob 共用 Cron：0 0 1 * * ?）</li>
 *   <li>遍历所有租户的关账配置 close_day</li>
 *   <li>当 today.dayOfMonth ∈ {close_day-3, close_day-1, close_day} 时发提醒</li>
 *   <li>提醒只发到本租户的财务人员（sys_notification，type=REMIND，bizType=MONTH_CLOSE）</li>
 *   <li>同一月份同一提醒点每天只发一次（依赖 sys_notification 表去重，不在内存维护）</li>
 * </ol>
 *
 * <p>示例：close_day=28 时
 * <ul>
 *   <li>8-25：发"3 天后将关账 2026-08，请尽快处理"</li>
 *   <li>8-27：发"明天关账 2026-08"</li>
 *   <li>8-28：发"今天关账 2026-08，请尽快处理剩余单据"</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MonthClosingNotifyJob {

    private final FinanceConfigService financeConfigService;
    private final NotificationService notificationService;

    /**
     * 月度关账提醒任务
     * <p>
     * XXL-JOB 调度器配置：每天凌晨 1 点执行
     * Cron: 0 0 1 * * ?
     * <p>
     * 与旧 monthClosingJob 同 Cron，可共用调度器；这里不再做任何关账动作。
     */
    @XxlJob("monthClosingNotifyJob")
    public void execute() {
        log.info("===== 月度关账提醒定时任务开始 =====");

        try {
            var configs = financeConfigService.findAllConfigs();
            if (configs.isEmpty()) {
                log.info("无租户配置，跳过本次提醒任务");
                return;
            }

            LocalDate today = LocalDate.now();
            int dayOfMonth = today.getDayOfMonth();
            String currentMonth = today.toString().substring(0, 7);
            String targetCloseMonth = today.minusMonths(1).toString().substring(0, 7); // 关账对象 = 上个月

            int successCount = 0;
            int skipCount = 0;

            for (FinanceConfig config : configs) {
                Long tenantId = config.getTenantId();
                Integer closeDay = config.getCloseDay();
                if (closeDay == null || closeDay <= 0) {
                    closeDay = 28;
                }

                try {
                    Integer daysLeft = closeDay - dayOfMonth;
                    if (daysLeft == 3 || daysLeft == 1 || daysLeft == 0) {
                        // 命中提醒点：发通知给财务人员
                        int ok = notificationService.sendClosingRemindToFinance(
                                tenantId, targetCloseMonth, daysLeft);
                        successCount += ok > 0 ? 1 : 0;
                        log.info("租户[{}] close_day={} today={} → 发送[{}天后关账]提醒, ok={}",
                                tenantId, closeDay, dayOfMonth, daysLeft, ok);
                    } else {
                        skipCount++;
                    }
                } catch (Exception e) {
                    log.error("租户[{}]关账提醒失败: {}", tenantId, e.getMessage(), e);
                }
            }

            log.info("===== 月度关账提醒任务完成：成功={}, 跳过={}, currentMonth={}, targetCloseMonth={} =====",
                    successCount, skipCount, currentMonth, targetCloseMonth);

        } catch (Exception e) {
            log.error("月度关账提醒任务执行异常", e);
            throw e;
        }
    }
}