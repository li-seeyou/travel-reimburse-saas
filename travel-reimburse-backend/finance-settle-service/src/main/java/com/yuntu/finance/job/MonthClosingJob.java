package com.yuntu.finance.job;

import com.yuntu.finance.entity.FinanceConfig;
import com.yuntu.finance.service.FinanceConfigService;
import com.yuntu.finance.service.MonthClosingService;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 月度关账定时任务（XXL-JOB）
 * <p>
 * 执行逻辑：
 * 1. 查询所有租户的关账配置
 * 2. 计算应关账月份（当前月 - 1）
 * 3. 对每个租户：检查是否已关账 → 未关账则执行关账
 * 4. 关账前检查：当月是否有 PENDING_PAYMENT 的单据，有则告警不关账
 * 5. 幂等保证：已关账的租户直接跳过
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MonthClosingJob {

    private final FinanceConfigService financeConfigService;
    private final MonthClosingService monthClosingService;

    /**
     * 月度关账任务
     * <p>
     * XXL-JOB 调度器配置：每天凌晨 1 点执行
     * Cron: 0 0 1 * * ?
     */
    @XxlJob("monthClosingJob")
    public void execute() {
        log.info("===== 月度关账定时任务开始 =====");

        try {
            // 1. 查询所有租户的关账配置
            var configs = financeConfigService.findAllConfigs();
            if (configs.isEmpty()) {
                log.info("无租户配置，跳过本次关账任务");
                return;
            }

            LocalDate today = LocalDate.now();
            String currentMonth = today.toString().substring(0, 7); // 当前月份
            String previousMonth = today.minusMonths(1).toString().substring(0, 7); // 上个月

            int successCount = 0;
            int skipCount = 0;
            int failCount = 0;

            for (FinanceConfig config : configs) {
                Long tenantId = config.getTenantId();
                try {
                    // 2. 检查当前日期是否 >= 关账日
                    int closeDay = config.getCloseDay() != null ? config.getCloseDay() : 28;
                    int dayOfMonth = today.getDayOfMonth();

                    if (dayOfMonth < closeDay) {
                        log.info("租户[{}]当前日期[{}] < 关账日[{}]，跳过",
                                tenantId, dayOfMonth, closeDay);
                        skipCount++;
                        continue;
                    }

                    // 3. 尝试关账上个月
                    log.info("租户[{}]开始关账月份[{}]", tenantId, previousMonth);
                    monthClosingService.autoCloseMonth(tenantId, previousMonth);
                    successCount++;

                } catch (Exception e) {
                    failCount++;
                    log.error("租户[{}]关账失败: {}", tenantId, e.getMessage(), e);
                }
            }

            log.info("===== 月度关账定时任务完成：成功={}, 跳过={}, 失败={}, 总租户数={} =====",
                    successCount, skipCount, failCount, configs.size());

        } catch (Exception e) {
            log.error("月度关账定时任务执行异常", e);
            throw e;
        }
    }
}
