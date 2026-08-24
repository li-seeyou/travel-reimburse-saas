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
 * <b>2026-08-17 业务侧确认：本任务已废弃，保留仅为兼容旧调度器配置。</b>
 * <ul>
 *   <li>关账动作不再自动执行，由财务人员手动点击</li>
 *   <li>提醒通知由 {@link MonthClosingNotifyJob} 负责</li>
 *   <li>旧 xxl-job admin 上的 "monthClosingJob" 调度器请下线，避免误解</li>
 * </ul>
 *
 * <p>本任务现在只做日志输出，不做任何业务操作。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MonthClosingJob {

    private final FinanceConfigService financeConfigService;
    private final MonthClosingService monthClosingService;

    /**
     * 历史兼容入口（旧 Cron：0 0 1 * * ?）
     * <p>
     * 不再自动关账。如有需要请用 {@link MonthClosingNotifyJob} 替代。
     */
    @XxlJob("monthClosingJob")
    public void execute() {
        log.info("===== [monthClosingJob] 已废弃（2026-08-17），不再自动关账。请使用 monthClosingNotifyJob =====");
        // 保留方法以兼容旧 xxl-job 调度器配置；不再做关账动作
    }
}