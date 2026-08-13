package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 预算DTO
 */
@Data
public class BudgetDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long deptId;
    private String deptName;
    private String budgetMonth;
    private BigDecimal totalAmount;
    private BigDecimal usedAmount;
    private BigDecimal surplusAmount;
    private BigDecimal useRate;
}
