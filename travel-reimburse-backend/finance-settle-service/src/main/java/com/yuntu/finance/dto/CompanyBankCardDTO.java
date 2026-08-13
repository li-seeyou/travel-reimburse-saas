package com.yuntu.finance.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 企业银行卡 DTO（前端展示用）
 */
@Data
public class CompanyBankCardDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String cardNo;             // 明文（仅后端内部使用，前端尽量只展示脱敏）
    private String cardNoMasked;       // 脱敏展示：****1234
    private String cardName;
    private String bankName;
    private String accountHolder;
    private BigDecimal balance;
    private Integer status;           // 0停用 1启用
    private String remark;
    private LocalDateTime createTime;
}
