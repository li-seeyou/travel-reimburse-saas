package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 月度关账状态 DTO
 */
@Data
public class MonthClosingStatusDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private String closeMonth;
    private Boolean isClosed;
    private String closedByName;
    private String closedAt;
    private String closedRemark;
    private String reopenedByName;
    private String reopenedAt;
    private String reopenRemark;
    private Integer pendingPaymentCount;
    private BigDecimal pendingPaymentAmount;
}
