package com.yuntu.expense.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报销单DTO
 */
@Data
public class ExpenseBillDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String billNo;
    private Long travelId;
    private Long empId;
    private String empName;
    private Long deptId;
    private String deptName;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusName;
    private String closeMonth;
    private String remark;
    /** 提交时间 = 报销单创建时间 */
    private LocalDateTime createTime;
    private List<ExpenseItemDTO> items;
}
