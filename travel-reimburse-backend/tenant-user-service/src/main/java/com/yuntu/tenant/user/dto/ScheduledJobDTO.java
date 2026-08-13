package com.yuntu.tenant.user.dto;

import lombok.Data;

/**
 * 定时任务 DTO
 */
@Data
public class ScheduledJobDTO {
    private String jobName;
    private String jobKey;
    private String cron;
    private Boolean status;
    private String lastRunTime;
}
