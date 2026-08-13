package com.yuntu.finance.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 员工报销台账 Excel 模型
 */
@Data
public class EmployeeReportExcelDTO {

    @ExcelProperty("员工姓名")
    private String empName;

    @ExcelProperty("所属部门")
    private String deptName;

    @ExcelProperty("报销次数")
    private Integer billCount;

    @ExcelProperty("报销总额")
    private BigDecimal totalAmount;

    @ExcelProperty("平均单次金额")
    private BigDecimal avgAmount;
}
