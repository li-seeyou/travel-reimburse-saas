package com.yuntu.finance.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 部门费用报表 Excel 模型
 */
@Data
public class DeptReportExcelDTO {

    @ExcelProperty("部门名称")
    private String deptName;

    @ExcelProperty("月度预算")
    private BigDecimal budgetTotal;

    @ExcelProperty("已使用")
    private BigDecimal usedAmount;

    @ExcelProperty("剩余预算")
    private BigDecimal surplusAmount;

    @ExcelProperty("报销单数")
    private Integer billCount;

    @ExcelProperty("使用率(%)")
    private BigDecimal usageRate;
}
