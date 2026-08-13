package com.yuntu.audit.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报销单实体（audit-flow-service 本地副本）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("expense_bill")
public class ExpenseBill extends TenantEntity {

    private String billNo;
    private String msgId;
    private String lockId;
    private LocalDateTime expireTime;
    private Long travelId;
    private Long empId;
    private Long deptId;
    private BigDecimal totalAmount;
    private Integer status;
    private String closeMonth;
    private String remark;
}
