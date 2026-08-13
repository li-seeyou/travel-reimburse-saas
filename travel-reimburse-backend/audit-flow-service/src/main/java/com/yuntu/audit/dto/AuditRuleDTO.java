package com.yuntu.audit.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 审批规则DTO
 */
@Data
public class AuditRuleDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String ruleName;
    /**
     * 业务类型：1=报销单 2=出差申请（仅报销单生效）
     */
    private Integer bizType;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private Boolean needDeptAudit;
    private Boolean needFinanceAudit;
    private BigDecimal freeAuditThreshold;
    private Integer status;
}
