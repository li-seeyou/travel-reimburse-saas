package com.yuntu.finance.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 财务付款台账实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_payment")
public class FinancePayment extends TenantEntity {

    private Long billId;
    private String paymentNo;
    private BigDecimal payAmount;
    private Integer payStatus;
    private LocalDateTime payTime;
    private String failReason;
    private Long financeEmpId;
    /** 付款使用的企业银行卡ID */
    private Long cardId;
    /** 银行流水号（模拟银行返回） */
    private String bankSerialNo;
    /** 银行回调时间 */
    private LocalDateTime callbackTime;

    @TableField(exist = false)
    private String billNo;
    @TableField(exist = false)
    private String payeeName;
    @TableField(exist = false)
    private String financeEmpName;
    /** 冗余展示用：银行卡脱敏 */
    @TableField(exist = false)
    private String cardNoSnapshot;
}
