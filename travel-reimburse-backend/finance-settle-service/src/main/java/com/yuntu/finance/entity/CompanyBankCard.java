package com.yuntu.finance.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 企业银行卡
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_company_bank_card")
public class CompanyBankCard extends TenantEntity {

    /** 银行卡号（明文） */
    private String cardNo;
    /** 卡名（基本户-工行XXX支行） */
    private String cardName;
    /** 银行名称 */
    private String bankName;
    /** 持卡主体 */
    private String accountHolder;
    /** 当前余额 */
    private BigDecimal balance;
    /** 状态：0停用 1启用 */
    private Integer status;
    /** 备注 */
    private String remark;
}
