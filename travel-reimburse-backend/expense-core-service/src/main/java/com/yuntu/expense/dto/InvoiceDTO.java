package com.yuntu.expense.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 发票DTO
 */
@Data
public class InvoiceDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long billId;
    private Long empId;
    private String empName;
    private String invoiceCode;
    private String invoiceNo;
    private LocalDate invoiceDate;
    private BigDecimal totalPrice;
    private String fileUrl;
    private Integer isPaid;
    private String isPaidName;
}
