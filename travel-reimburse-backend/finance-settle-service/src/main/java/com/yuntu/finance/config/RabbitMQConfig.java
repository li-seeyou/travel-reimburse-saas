package com.yuntu.finance.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * ============================================================
 * RabbitMQ 配置（RabbitMQConfig）
 * ============================================================
 *
 * 银企直连异步通知架构：
 *
 *  企业财务系统                      RabbitMQ                        银行处理
 *       │                              │                                │
 *       │ ① 提交转账 ──────► [exchange] │                                │
 *       │                       │       │                                │
 *       │                       ▼       │                                │
 *       │              [bank.transfer]   │                                │
 *       │                       │       │                                │
 *       │                       │───────► 银行消费者拉取，处理中...       │
 *       │                       │       │                                │
 *       │                       │       │ ② 处理完成，发回调消息 ────────►│
 *       │                       │       │                                │
 *       │                       ▼       │                                │
 *       │              [bank.callback] ◄│────────────────────────────────┘
 *       │                       │       │
 *       │ ③ 收到回调 ◄───────────┘       │
 *       │   (状态变更+写流水)             │
 *
 * 为什么用 Direct Exchange + 两个队列：
 *  - transfer 队列：企业 → 银行（转账请求）
 *  - callback 队列：银行 → 企业（异步回调）
 *  - 业务边界清晰，便于后续接入真实银行
 *
 * 简历亮点：
 *  - 消息可靠投递：手动 ACK + 重试机制，保证银行回调不丢消息
 *  - 异步解耦：财务提交后立即返回，不阻塞用户
 *  - 状态机驱动：PROCESSING → SUCCESS/FAILED，便于追踪
 * ============================================================
 */
@Configuration
public class RabbitMQConfig {

    /** 转账请求交换机 */
    public static final String BANK_TRANSFER_EXCHANGE = "bank.transfer.exchange";

    /** 转账请求队列：企业 → 银行 */
    public static final String BANK_TRANSFER_QUEUE = "bank.transfer.queue";

    public static final String BANK_TRANSFER_ROUTING_KEY = "bank.transfer";

    /** 回调交换机 */
    public static final String BANK_CALLBACK_EXCHANGE = "bank.callback.exchange";

    /** 回调队列：银行 → 企业 */
    public static final String BANK_CALLBACK_QUEUE = "bank.callback.queue";

    public static final String BANK_CALLBACK_ROUTING_KEY = "bank.callback";

    // ==================== P1-1 付款失败重试延迟队列 ====================

    /** 付款重试延迟交换机（消息先进入延迟队列等待 TTL） */
    public static final String PAYMENT_RETRY_DELAY_EXCHANGE = "payment.retry.delay.exchange";

    /** 付款重试延迟队列：消息在此等待 30s，超时后转死信到处理交换机 */
    public static final String PAYMENT_RETRY_DELAY_QUEUE = "payment.retry.delay.queue";

    public static final String PAYMENT_RETRY_DELAY_ROUTING_KEY = "payment.retry.delay";

    /** 付款重试处理交换机（接收死信） */
    public static final String PAYMENT_RETRY_HANDLE_EXCHANGE = "payment.retry.handle.exchange";

    /** 付款重试处理队列：消费者监听此队列执行重试 */
    public static final String PAYMENT_RETRY_HANDLE_QUEUE = "payment.retry.handle.queue";

    public static final String PAYMENT_RETRY_HANDLE_ROUTING_KEY = "payment.retry.handle";

    /** 重试延迟 30 秒（毫秒）— 给银行系统恢复 / 余额回充留时间 */
    public static final long PAYMENT_RETRY_TTL_MS = 30L * 1000;

    /** 最大重试次数（超过则只发通知不再重试） */
    public static final int PAYMENT_RETRY_MAX = 3;

    // ==================== 队列/交换机声明 ====================

    @Bean
    public DirectExchange bankTransferExchange() {
        return ExchangeBuilder.directExchange(BANK_TRANSFER_EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange bankCallbackExchange() {
        return ExchangeBuilder.directExchange(BANK_CALLBACK_EXCHANGE).durable(true).build();
    }

    /**
     * 转账请求队列
     * - 持久化
     * - 死信路由：失败的消息进入 DLQ，便于排查
     */
    @Bean
    public Queue bankTransferQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", BANK_TRANSFER_EXCHANGE + ".dlx");
        args.put("x-dead-letter-routing-key", BANK_TRANSFER_ROUTING_KEY + ".dlq");
        return QueueBuilder.durable(BANK_TRANSFER_QUEUE).withArguments(args).build();
    }

    @Bean
    public Binding bankTransferBinding() {
        return BindingBuilder.bind(bankTransferQueue())
                .to(bankTransferExchange())
                .with(BANK_TRANSFER_ROUTING_KEY);
    }

    /**
     * 回调队列（银行 → 企业）
     * 关键点：这条队列由企业监听，接收银行的异步回调
     */
    @Bean
    public Queue bankCallbackQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", BANK_CALLBACK_EXCHANGE + ".dlx");
        args.put("x-dead-letter-routing-key", BANK_CALLBACK_ROUTING_KEY + ".dlq");
        return QueueBuilder.durable(BANK_CALLBACK_QUEUE).withArguments(args).build();
    }

    @Bean
    public Binding bankCallbackBinding() {
        return BindingBuilder.bind(bankCallbackQueue())
                .to(bankCallbackExchange())
                .with(BANK_CALLBACK_ROUTING_KEY);
    }

    // ==================== P1-1 付款失败重试延迟队列声明 ====================

    @Bean
    public DirectExchange paymentRetryDelayExchange() {
        return ExchangeBuilder.directExchange(PAYMENT_RETRY_DELAY_EXCHANGE).durable(true).build();
    }

    /**
     * 付款重试延迟队列：
     *  - x-message-ttl: 30s，消息在此队列等 30s 后变死信
     *  - x-dead-letter-exchange: 超时后转发到的交换机
     *  - x-dead-letter-routing-key: 转发到处理交换机时使用的 routing-key
     */
    @Bean
    public Queue paymentRetryDelayQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-message-ttl", PAYMENT_RETRY_TTL_MS);
        args.put("x-dead-letter-exchange", PAYMENT_RETRY_HANDLE_EXCHANGE);
        args.put("x-dead-letter-routing-key", PAYMENT_RETRY_HANDLE_ROUTING_KEY);
        return QueueBuilder.durable(PAYMENT_RETRY_DELAY_QUEUE).withArguments(args).build();
    }

    @Bean
    public Binding paymentRetryDelayBinding() {
        return BindingBuilder.bind(paymentRetryDelayQueue())
                .to(paymentRetryDelayExchange())
                .with(PAYMENT_RETRY_DELAY_ROUTING_KEY);
    }

    @Bean
    public DirectExchange paymentRetryHandleExchange() {
        return ExchangeBuilder.directExchange(PAYMENT_RETRY_HANDLE_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue paymentRetryHandleQueue() {
        return QueueBuilder.durable(PAYMENT_RETRY_HANDLE_QUEUE).build();
    }

    @Bean
    public Binding paymentRetryHandleBinding() {
        return BindingBuilder.bind(paymentRetryHandleQueue())
                .to(paymentRetryHandleExchange())
                .with(PAYMENT_RETRY_HANDLE_ROUTING_KEY);
    }

    // ==================== 消息转换器 ====================

    /**
     * RabbitMQ JSON 消息转换器
     *
     * 注意：必须显式注册 JavaTimeModule，否则 LocalDateTime / LocalDate
     * 等 java.time 类型会报：
     *   "Java 8 date/time type `java.time.LocalDateTime` not supported by default"
     */
    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        // 时间序列化为 ISO-8601 字符串（而不是时间戳数字），便于跨语言消费
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // 字段为 null 时不参与序列化，消息体更干净
        objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jackson2JsonMessageConverter());
        // 开启 Mandatory：消息无法路由时返回回调（便于排查）
        template.setMandatory(true);
        return template;
    }
}