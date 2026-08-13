package com.yuntu.finance.service;

import com.yuntu.finance.config.RabbitMQConfig;
import com.yuntu.finance.mq.BankCallbackMessage;
import com.yuntu.finance.mq.BankTransferMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Random;

/**
 * ============================================================
 * 模拟银行核心服务（MockBankService）— RabbitMQ 版
 * ============================================================
 *
 * 真实银企直连异步流程（基于消息队列）：
 *  1. 企业系统发起转账请求 → 发消息到 bank.transfer.queue
 *  2. 银行消费者接收，处理中（1-3秒）
 *  3. 银行处理完成 → 发消息到 bank.callback.queue
 *  4. 企业消费者接收回调，更新付款状态
 *
 * 与真实银行 API 的对比：
 *  ┌──────────────────┬────────────────────────┬─────────────────────────────┐
 *  │                  │  真实银行（如工行API）   │  我们（MockBankService）       │
 *  ├──────────────────┼────────────────────────┼─────────────────────────────┤
 *  │ 接口协议         │  SFTP / MQ / HTTP回调   │  RabbitMQ 异步消息              │
 *  │ 异步方式         │  银行主动推送回调通知     │  银行消费者发回调消息           │
 *  │ 失败原因         │  行号不存在/限额/风控     │  随机模拟 5% 失败率             │
 *  │ 幂等性           │  bankSerialNo 唯一约束   │  bankSerialNo + 数据库状态机     │
 *  │ 重试机制         │  银行侧自动重试3次        │  RabbitMQ 重试 + DLQ            │
 *  └──────────────────┴────────────────────────┴─────────────────────────────┘
 *
 * 简历亮点：
 *  - 引入 RabbitMQ 实现银企直连异步通知，生产/消费解耦
 *  - Direct Exchange + 两个队列（transfer/callback），业务边界清晰
 *  - 手动 ACK + 失败重试，保证银行回调可靠投递
 *  - 状态机驱动：PROCESSING → SUCCESS/FAILED，全程可追踪
 * ============================================================
 */
@Slf4j
@Service
public class MockBankService {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /** 成功率 95%（真实银行也差不多在这个区间） */
    private static final double SUCCESS_RATE = 0.95;
    private static final Random RANDOM = new Random();

    /**
     * 模拟失败原因池（和真实银行一致）
     */
    private static final String[] FAIL_REASONS = {
            "收款行行号不存在",
            "收款账户已冻结",
            "单笔限额超限",
            "反洗钱风控拦截",
            "银行系统维护中",
            "对方账户信息不匹配"
    };

    /**
     * 【第一步】生成银行流水号
     * 真实场景：调用银行 /api/bank/transfer 接口，返回 bankSerialNo
     */
    public String generateBankSerialNo() {
        return "BK" + System.currentTimeMillis()
                + String.format("%04d", RANDOM.nextInt(10000));
    }

    /**
     * 【第二步】企业系统 → 银行：发送转账请求到 RabbitMQ
     * 银行消费者（BankCallbackConsumer）会从 bank.transfer.queue 拉取处理
     */
    public void sendTransferRequest(BankTransferMessage message) {
        log.info("[模拟银行] 发送转账请求到 MQ | bizNo={} | 金额={} | 收款人={}",
                message.getBizNo(), message.getAmount(), message.getToName());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.BANK_TRANSFER_EXCHANGE,
                RabbitMQConfig.BANK_TRANSFER_ROUTING_KEY,
                message
        );
    }

    /**
     * 【第三步】银行 → 企业系统：发送异步回调到 RabbitMQ
     * 企业消费者（BankCallbackConsumer）会从 bank.callback.queue 拉取处理
     */
    public void sendBankCallback(BankCallbackMessage callback) {
        log.info("[模拟银行] 发送回调通知到 MQ | bankSerial={} | bizNo={} | 结果={}",
                callback.getBankSerialNo(), callback.getBizNo(), callback.getResultCode());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.BANK_CALLBACK_EXCHANGE,
                RabbitMQConfig.BANK_CALLBACK_ROUTING_KEY,
                callback
        );
    }

    /**
     * 生成回调结果（95% 成功 / 5% 失败）
     * 由银行消费者调用
     */
    public BankCallbackMessage buildCallbackResult(BankTransferMessage transfer, String bankSerialNo) {
        boolean isSuccess = RANDOM.nextDouble() < SUCCESS_RATE;
        String failReason = null;
        LocalDateTime callbackTime = LocalDateTime.now();

        if (!isSuccess) {
            failReason = FAIL_REASONS[RANDOM.nextInt(FAIL_REASONS.length)];
        }

        return BankCallbackMessage.builder()
                .bankSerialNo(bankSerialNo)
                .bizNo(transfer.getBizNo())
                .paymentId(transfer.getPaymentId())
                .tenantId(transfer.getTenantId())
                .cardId(transfer.getCardId())
                .amount(transfer.getAmount())
                .toAccount(transfer.getToAccount())
                .toName(transfer.getToName())
                .resultCode(isSuccess ? "SUCCESS" : "FAIL")
                .failReason(failReason)
                .callbackTime(callbackTime)
                .build();
    }

    /**
     * 模拟银行余额查询（占位实现）
     */
    public BigDecimal queryBalance(String cardNo) {
        return BigDecimal.ZERO;
    }

    private String maskCard(String cardNo) {
        if (cardNo == null || cardNo.length() < 8) return "****";
        return cardNo.substring(0, 4) + "****" + cardNo.substring(cardNo.length() - 4);
    }
}