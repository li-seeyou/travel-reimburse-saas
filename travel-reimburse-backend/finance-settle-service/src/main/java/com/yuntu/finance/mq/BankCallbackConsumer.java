package com.yuntu.finance.mq;

import com.rabbitmq.client.Channel;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.config.RabbitMQConfig;
import com.yuntu.finance.service.FinancePaymentService;
import com.yuntu.finance.service.MockBankService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

/**
 * ============================================================
 * 银行消息消费者（BankCallbackConsumer）
 * ============================================================
 *
 * 监听两个队列：
 *
 *  ① bank.transfer.queue  —— 接收企业的转账请求
 *     模拟银行内部处理（1-3 秒延迟），然后生成回调消息发到 callback 队列
 *
 *  ② bank.callback.queue  —— 接收银行的回调通知
 *     调用 FinancePaymentService 更新付款状态
 *
 * 关键设计：
 *  - 手动 ACK：处理成功才 ack，失败 nack 走重试/DLQ
 *  - 租户上下文切换：消息里带 tenantId，处理时切换
 *  - 幂等控制：重复消息由 service 层根据状态判断
 * ============================================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BankCallbackConsumer {

    private final MockBankService mockBankService;
    private final FinancePaymentService paymentService;

    /**
     * ① 消费转账请求（模拟银行处理端）
     */
    @RabbitListener(queues = RabbitMQConfig.BANK_TRANSFER_QUEUE)
    public void handleTransferRequest(@Payload BankTransferMessage message,
                                      Channel channel,
                                      @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        try {
            log.info("[银行消费者] 收到转账请求 | bizNo={} | 金额={} | 收款人={}",
                    message.getBizNo(), message.getAmount(), message.getToName());

            // 模拟银行处理时间（0-1.5 秒，模拟跨行转账延时）
            Thread.sleep(ThreadLocalRandom.current().nextInt(500, 1500));

            // 生成银行流水号 + 回调结果
            String bankSerialNo = mockBankService.generateBankSerialNo();
            BankCallbackMessage callback = mockBankService.buildCallbackResult(message, bankSerialNo);

            // 再模拟一点"银行内部记账"时间，然后发回调消息
            Thread.sleep(ThreadLocalRandom.current().nextInt(200, 800));

            mockBankService.sendBankCallback(callback);

            // 手动 ACK
            channel.basicAck(tag, false);

        } catch (Exception e) {
            log.error("[银行消费者] 处理转账请求异常 | bizNo={} | error={}",
                    message.getBizNo(), e.getMessage(), e);
            // 第二个参数 false=不重回队列，走重试/DLQ
            channel.basicNack(tag, false, false);
        }
    }

    /**
     * ② 消费银行回调（模拟企业接收端）
     */
    @RabbitListener(queues = RabbitMQConfig.BANK_CALLBACK_QUEUE)
    public void handleBankCallback(@Payload BankCallbackMessage message,
                                   Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        // 切换租户上下文（消息处理线程无登录态，手动注入）
        LoginUserContext.LoginUser prev = LoginUserContext.getUser();
        try {
            LoginUserContext.LoginUser sysUser = new LoginUserContext.LoginUser();
            sysUser.setTenantId(message.getTenantId());
            sysUser.setEmpId(null);
            sysUser.setRoleKey("SYSTEM");
            LoginUserContext.setUser(sysUser);

            log.info("[企业消费者] 收到银行回调 | bankSerial={} | bizNo={} | 结果={}",
                    message.getBankSerialNo(), message.getBizNo(), message.getResultCode());

            if ("SUCCESS".equals(message.getResultCode())) {
                // 成功：扣余额 + 写双流水 + 更新付款状态
                paymentService.processBankCallbackSuccess(
                        message.getPaymentId(),
                        message.getCardId(),
                        message.getAmount(),
                        message.getBizNo(),
                        message.getToAccount(),
                        message.getCallbackTime()
                );
            } else {
                // 失败：更新付款状态 + 记录失败原因
                paymentService.processBankCallbackFail(
                        message.getPaymentId(),
                        message.getFailReason(),
                        message.getCallbackTime()
                );
            }

            channel.basicAck(tag, false);

        } catch (Exception e) {
            log.error("[企业消费者] 处理银行回调异常 | bizNo={} | error={}",
                    message.getBizNo(), e.getMessage(), e);
            channel.basicNack(tag, false, false);
        } finally {
            // 恢复原上下文（如果有），避免 ThreadLocal 污染
            if (prev != null) {
                LoginUserContext.setUser(prev);
            } else {
                LoginUserContext.clear();
            }
        }
    }
}