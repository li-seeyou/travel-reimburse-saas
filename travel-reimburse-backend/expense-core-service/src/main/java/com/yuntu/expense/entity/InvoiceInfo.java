package com.yuntu.expense.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 发票信息实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("invoice_info")
public class InvoiceInfo extends TenantEntity {

    private Long billId;
    private Long empId;
    private String invoiceCode;
    private String invoiceNo;
    private LocalDate invoiceDate;
    private BigDecimal totalPrice;
    private String fileUrl;
    private Integer isPaid;
}
