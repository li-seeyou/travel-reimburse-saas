package com.yuntu.finance.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 发票台账 Excel 模型
 */
@Data
public class InvoiceReportExcelDTO {

    @ExcelProperty("发票代码")
    private String invoiceCode;

    @ExcelProperty("发票号码")
    private String invoiceNo;

    @ExcelProperty("开票日期")
    private String invoiceDate;

    @ExcelProperty("发票金额")
    private BigDecimal totalPrice;

    @ExcelProperty("员工姓名")
    private String empName;

    @ExcelProperty("所属部门")
    private String deptName;

    @ExcelProperty("关联报销单号")
    private String billNo;
}
