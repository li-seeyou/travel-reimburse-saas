package com.yuntu.finance.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 付款失败重试延迟消息体
 *
 * 流向：FinancePaymentService.doProcessBankCallbackFail（付款失败后）
 *      → payment.retry.delay.exchange
 *      → payment.retry.delay.queue（TTL 30s）
 *      → payment.retry.handle.exchange（死信转发）
 *      → payment.retry.handle.queue
 *      → PaymentRetryConsumer（校验 retryCount < maxRetry → 调用 retryPayment + submitToBank）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRetryMessage implements Serializable {

    /** 付款记录主键（finance_payment.id） */
    private Long paymentId;

    /** 租户ID（多租户隔离） */
    private Long tenantId;

    /** 企业银行卡ID（重试时复用同一张卡） */
    private Long cardId;

    /** 当前重试次数（从 0 开始，每次重试 +1） */
    private Integer retryCount;

    /** 最大重试次数（达到则不再重试，只发通知） */
    private Integer maxRetry;

    /** 失败原因（用于日志和通知展示） */
    private String failReason;

    /** 首次失败时间（用于通知展示） */
    private LocalDateTime firstFailTime;
}
