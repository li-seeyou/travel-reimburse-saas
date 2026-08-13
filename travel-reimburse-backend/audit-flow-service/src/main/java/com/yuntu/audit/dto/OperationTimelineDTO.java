package com.yuntu.audit.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 单据操作时间线 DTO（用于企业管理员"出差/报销单详情"页底部时间线）
 *
 * <p>统一封装两类来源的节点：
 * <ul>
 *   <li>审批节点（来自 audit_record）：act ∈ SUBMIT / AGREE / REJECT</li>
 *   <li>付款节点（来自 finance_payment）：act = PAY</li>
 * </ul>
 */
@Data
public class OperationTimelineDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 节点唯一 id（审批记录 id 或付款记录 id 拼接前缀，例如 "A123" / "P45"） */
    private String nodeId;

    /** 节点类型：
     *  SUBMIT=已提交，AGREE=已同意，REJECT=已驳回，WITHDRAW=已撤回，PAY=已付款
     */
    private String act;

    /** 节点中文标签（前端直接渲染） */
    private String actName;

    /** 操作人姓名 */
    private String operatorName;

    /** 操作人角色（EMPLOYEE / DEPT_MANAGER / FINANCE / ENTERPRISE_ADMIN / PLATFORM_ADMIN） */
    private String operatorRole;

    /** 操作人角色中文标签 */
    private String operatorRoleName;

    /** 节点时间（已审批 → auditTime；已付款 → payTime；已提交 → createTime） */
    private LocalDateTime occurTime;

    /** 备注 / 审批意见 / 驳回原因 */
    private String comment;

    /** 付款金额（仅 PAY 节点） */
    private BigDecimal amount;

    /** 付款渠道（仅 PAY 节点，例如 "工商银行 尾号6688"） */
    private String channel;

    /** 付款状态（仅 PAY 节点：SUCCESS / FAILED / PENDING / PROCESSING） */
    private String payStatus;

    /** 来源标识：A=audit_record, P=finance_payment */
    private String source;
}