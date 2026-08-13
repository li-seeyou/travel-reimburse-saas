package com.yuntu.finance.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 银企直连 - 银行回调消息
 *
 * 流向：银行处理 → bank.callback.queue → 企业财务系统
 *
 * 真实银行回调字段（参考工行/招行 API）：
 * {
 *   "bankSerialNo": "BK17486912000001",   // 银行流水号
 *   "bizNo":         "PAY202606300001",   // 业务单号（企业付款单号）
 *   "resultCode":    "SUCCESS",            // SUCCESS / FAIL
 *   "failReason":    null,
 *   "amount":        1234.56,
 *   "callbackTime":  "2026-06-30T20:00:00",
 *   "payeeAccount":  "6225**********1234"
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankCallbackMessage implements Serializable {

    /** 银行流水号 */
    private String bankSerialNo;

    /** 业务单号（企业的付款单号） */
    private String bizNo;

    /** 付款记录主键 */
    private Long paymentId;

    /** 租户ID */
    private Long tenantId;

    /** 企业银行卡ID */
    private Long cardId;

    /** 转账金额 */
    private BigDecimal amount;

    /** 收款方账号 */
    private String toAccount;

    /** 收款方户名 */
    private String toName;

    /** 处理结果：SUCCESS / FAIL */
    private String resultCode;

    /** 失败原因（成功时为 null） */
    private String failReason;

    /** 银行处理时间（=回调时间） */
    private LocalDateTime callbackTime;
}