package com.yuntu.audit.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * ============================================================
 * 审批超时提醒延迟队列配置（AuditDelayQueueConfig）
 * ============================================================
 *
 * 经典 TTL + DLX 延迟队列模式：
 *
 *  AuditRecordService.auditBill
 *       │ 创建二级审批记录后
 *       ▼
 *  [audit.timeout.delay.exchange] ──► [audit.timeout.delay.queue]
 *                                         │  TTL = 24h
 *                                         │  消息在此"等待"24小时
 *                                         ▼ （超时后变死信，自动转发）
 *                                  [audit.timeout.handle.exchange]
 *                                         │
 *                                         ▼
 *                                  [audit.timeout.handle.queue]
 *                                         │
 *                                         ▼
 *                                  AuditTimeoutConsumer
 *                                  检查 audit_record.audit_result IS NULL
 *                                  → 给审批人发提醒通知
 *
 * 关键设计：
 *  - 延迟队列通过 x-message-ttl 设置统一 TTL（24h = 86400000ms）
 *  - x-dead-letter-exchange + x-dead-letter-routing-key 把超时消息转给处理交换机
 *  - 在消息粒度上不单独设置 expiration，统一走队列 TTL（避免队头阻塞）
 *  - 消费者通过 audit_record 状态判断"是否已审批"，已审批则静默丢弃
 *
 * 简历亮点：
 *  - 使用 RabbitMQ TTL+DLX 实现延迟任务，无需引入额外组件
 *  - 业务幂等：消费者校验 audit_result，已审批的不发提醒
 *  - 手动 ACK + 重试，确保延迟消息不丢
 * ============================================================
 */
@Configuration
public class AuditDelayQueueConfig {

    /** 延迟交换机（消息先进入延迟队列） */
    public static final String AUDIT_TIMEOUT_DELAY_EXCHANGE = "audit.timeout.delay.exchange";

    /** 延迟队列：消息在此等待 24h，超时后转死信到处理交换机 */
    public static final String AUDIT_TIMEOUT_DELAY_QUEUE = "audit.timeout.delay.queue";

    public static final String AUDIT_TIMEOUT_DELAY_ROUTING_KEY = "audit.timeout.delay";

    /** 处理交换机（接收死信） */
    public static final String AUDIT_TIMEOUT_HANDLE_EXCHANGE = "audit.timeout.handle.exchange";

    /** 处理队列：消费者监听此队列发提醒通知 */
    public static final String AUDIT_TIMEOUT_HANDLE_QUEUE = "audit.timeout.handle.queue";

    public static final String AUDIT_TIMEOUT_HANDLE_ROUTING_KEY = "audit.timeout.handle";

    /** 24 小时（毫秒）— 审批超时阈值 */
    public static final long AUDIT_TIMEOUT_TTL_MS = 24L * 60 * 60 * 1000;

    // ==================== 延迟侧 ====================

    @Bean
    public DirectExchange auditTimeoutDelayExchange() {
        return ExchangeBuilder.directExchange(AUDIT_TIMEOUT_DELAY_EXCHANGE).durable(true).build();
    }

    /**
     * 延迟队列：
     *  - x-message-ttl: 24h，消息在此队列等 24h 后变死信
     *  - x-dead-letter-exchange: 超时后转发到的交换机
     *  - x-dead-letter-routing-key: 转发到处理交换机时使用的 routing-key
     */
    @Bean
    public Queue auditTimeoutDelayQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-message-ttl", AUDIT_TIMEOUT_TTL_MS);
        args.put("x-dead-letter-exchange", AUDIT_TIMEOUT_HANDLE_EXCHANGE);
        args.put("x-dead-letter-routing-key", AUDIT_TIMEOUT_HANDLE_ROUTING_KEY);
        return QueueBuilder.durable(AUDIT_TIMEOUT_DELAY_QUEUE).withArguments(args).build();
    }

    @Bean
    public Binding auditTimeoutDelayBinding() {
        return BindingBuilder.bind(auditTimeoutDelayQueue())
                .to(auditTimeoutDelayExchange())
                .with(AUDIT_TIMEOUT_DELAY_ROUTING_KEY);
    }

    // ==================== 处理侧 ====================

    @Bean
    public DirectExchange auditTimeoutHandleExchange() {
        return ExchangeBuilder.directExchange(AUDIT_TIMEOUT_HANDLE_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue auditTimeoutHandleQueue() {
        return QueueBuilder.durable(AUDIT_TIMEOUT_HANDLE_QUEUE).build();
    }

    @Bean
    public Binding auditTimeoutHandleBinding() {
        return BindingBuilder.bind(auditTimeoutHandleQueue())
                .to(auditTimeoutHandleExchange())
                .with(AUDIT_TIMEOUT_HANDLE_ROUTING_KEY);
    }

    // ==================== 消息转换器 ====================

    /**
     * RabbitMQ JSON 消息转换器
     *
     * 注意：必须显式注册 JavaTimeModule，否则 LocalDateTime 等 java.time 类型会报：
     *   "Java 8 date/time type `java.time.LocalDateTime` not supported by default"
     *
     * Spring Boot AMQP 自动配置会拾取此 MessageConverter Bean 并应用到自动创建的
     * RabbitTemplate 上，因此无需在此手动声明 RabbitTemplate。
     */
    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
