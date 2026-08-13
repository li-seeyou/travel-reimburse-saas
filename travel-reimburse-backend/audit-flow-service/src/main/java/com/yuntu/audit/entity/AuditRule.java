package com.yuntu.audit.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 审批规则实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("audit_rule")
public class AuditRule extends TenantEntity {

    private String ruleName;
    /**
     * 业务类型：1=报销单 2=出差申请（本表规则仅对报销单生效，差旅固定走部门主管）
     */
    private Integer bizType;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private Integer needDeptAudit;
    private Integer needFinanceAudit;
    private BigDecimal freeAuditThreshold;
    private Integer status;
}
