package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 付款DTO
 */
@Data
public class PaymentDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long billId;
    private String billNo;
    private String payeeName;
    private String paymentNo;
    private BigDecimal payAmount;
    private Integer payStatus;
    private String payStatusName;
    private String failReason;
    private Long financeEmpId;
    private String financeEmpName;
    /** 银行流水号 */
    private String bankSerialNo;
    /** 银行回调时间 */
    private LocalDateTime callbackTime;
}
