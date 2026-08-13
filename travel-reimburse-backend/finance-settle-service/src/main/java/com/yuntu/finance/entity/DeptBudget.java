package com.yuntu.finance.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 部门预算实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("dept_budget")
public class DeptBudget extends TenantEntity {

    private Long deptId;
    private String budgetMonth;
    private BigDecimal totalAmount;
    private BigDecimal usedAmount;
    private BigDecimal surplusAmount;
}
