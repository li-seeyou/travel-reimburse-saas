package com.yuntu.tenant.user.dto;

import lombok.Data;

/**
 * MQ 队列状态 DTO
 */
@Data
public class MqQueueDTO {
    private String queueName;
    private Long pendingCount;
    private Long consumerCount;
    private String status;
}
