package com.yuntu.expense.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 审批记录实体（expense-core-service 本地副本）
 * <p>
 * bizType: 1=报销单, 2=出差申请
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("audit_record")
public class AuditRecord extends TenantEntity {

    private Long billId;
    private Long travelId;
    private Integer bizType;
    private String billNo;
    private String empName;
    private String deptName;
    private Long deptId;
    private BigDecimal totalAmount;
    private String travelAddr;

    private Long auditEmpId;
    private String auditEmpName;
    private Integer auditLevel;
    private Integer auditResult;
    private String auditOpinion;
    private LocalDateTime auditTime;
}
