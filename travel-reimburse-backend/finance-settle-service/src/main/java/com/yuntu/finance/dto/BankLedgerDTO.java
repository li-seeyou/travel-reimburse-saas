package com.yuntu.finance.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 银行流水 DTO
 */
@Data
public class BankLedgerDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long cardId;
    /** 脱敏卡号 */
    private String cardNoSnapshot;
    /** 方向：1=收入 2=支出 */
    private Integer direction;
    private String directionName;
    private BigDecimal amount;
    private String bizType;
    private Long bizId;
    private String bizNo;
    private Long empId;
    private String empName;
    private String empCardNoSnapshot;
    private String remark;
    private LocalDateTime happenedTime;

    /** 冗余展示：付款收款人姓名 / 操作人姓名等 */
    private String cardName;
}
