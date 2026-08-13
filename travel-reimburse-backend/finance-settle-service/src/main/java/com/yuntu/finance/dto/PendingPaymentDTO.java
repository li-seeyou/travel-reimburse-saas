package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 待付款清单 DTO（关账前检查）
 */
@Data
public class PendingPaymentDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String closeMonth;
    private Integer totalCount;
    private BigDecimal totalAmount;
    private List<PendingBillDTO> bills;

    @Data
    public static class PendingBillDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long billId;
        private String billNo;
        private String empName;
        private String deptName;
        private BigDecimal totalAmount;
        private String statusName;
        private String createTime;
    }
}
