package com.yuntu.finance.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 银企直连 - 转账请求消息
 *
 * 流向：企业财务系统 → bank.transfer.queue → 银行处理
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankTransferMessage implements Serializable {

    /** 业务单号（付款单号） */
    private String bizNo;

    /** 付款记录主键 */
    private Long paymentId;

    /** 租户ID（多租户隔离） */
    private Long tenantId;

    /** 企业银行卡ID */
    private Long cardId;

    /** 企业银行卡号（脱敏） */
    private String cardNo;

    /** 收款方账号 */
    private String toAccount;

    /** 收款方户名 */
    private String toName;

    /** 转账金额 */
    private BigDecimal amount;

    /** 收款方卡号提示（员工卡号脱敏） */
    private String empCardHint;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** 重试次数（用于幂等控制） */
    private Integer retryCount;
}