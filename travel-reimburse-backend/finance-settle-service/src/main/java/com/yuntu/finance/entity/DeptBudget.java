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

    /**
     * 部门名称（来自 sys_department，非持久化字段）
     */
    @TableField(exist = false)
    private String deptName;

    /**
     * 已付款报销单数（按 close_month = budgetMonth 动态统计，非持久化字段）
     */
    @TableField(exist = false)
    private Integer billCount;
}
