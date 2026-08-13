package com.yuntu.audit.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批超时提醒延迟消息体
 *
 * 流向：AuditRecordService.auditBill（创建二级审批后）
 *      → audit.timeout.delay.exchange
 *      → audit.timeout.delay.queue（TTL 24h）
 *      → audit.timeout.handle.exchange（死信转发）
 *      → audit.timeout.handle.queue
 *      → AuditTimeoutConsumer（检查 audit_result IS NULL 则发提醒）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditTimeoutMessage implements Serializable {

    /** 审批记录主键（audit_record.id） */
    private Long auditRecordId;

    /** 租户ID（多租户隔离） */
    private Long tenantId;

    /** 审批人ID（提醒目标） */
    private Long auditEmpId;

    /** 单据编号（用于提醒内容展示） */
    private String billNo;

    /** 业务类型：1=报销单, 2=出差申请 */
    private Integer bizType;

    /** 提交时间（用于提醒内容展示） */
    private LocalDateTime submitTime;
}
