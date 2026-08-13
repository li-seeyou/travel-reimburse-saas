package com.yuntu.expense.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 报销明细DTO
 */
@Data
public class ExpenseItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long billId;
    private Integer costType;
    private String costTypeName;
    private BigDecimal amount;
    private LocalDate travelDate;
    private Long invoiceId;
    private String invoiceFileUrl;
    private String remark;
}
