package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 月度关账状态 DTO
 * <p>
 * 修改 2026-08-17：增加 pendingStatistics 字段，关账前展示待处理单据明细，
 * 财务人员可一键看到当前月份是否"可关账"。
 */
@Data
public class MonthClosingStatusDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private String closeMonth;
    private Boolean isClosed;
    private String closedByName;
    private String closedAt;
    private String closedRemark;
    private String reopenedByName;
    private String reopenedAt;
    private String reopenRemark;
    private Integer pendingPaymentCount;
    private BigDecimal pendingPaymentAmount;

    /**
     * 关账前/关账后的待办统计（关账前用于判断是否可关账；关账后展示仍需处理的存量单数量）
     * <p>
     * 字段说明：
     *   pendingSubmitCount    待提交（DRAFT 状态）
     *   pendingAuditCount     待审批（一级审批 LEVEL1_APPROVAL 状态）
     *   pendingPaymentCount2  待付款（PENDING_PAYMENT 状态）
     *   failedCount           付款失败待重试（PAY_FAILED 状态）
     *   totalPending          总待办数（用于前端判断"是否可以关账"）
     */
    private Integer pendingSubmitCount;
    private Integer pendingAuditCount;
    private Integer pendingPaymentCount2;
    private Integer failedCount;
    private Integer totalPending;

    /**
     * 是否可以关账（仅当 totalPending=0 时为 true）
     * <p>
     * 关账硬约束：必须有 pendingSubmitCount=0, pendingAuditCount=0, failedCount=0
     * PENDING_PAYMENT 状态虽然也包含在 totalPending 里，但只要 pendingPaymentCount2 != 0 就不允许
     * 前端用这个字段显示"立即关账"按钮的禁用状态
     */
    private Boolean closeable;
}
