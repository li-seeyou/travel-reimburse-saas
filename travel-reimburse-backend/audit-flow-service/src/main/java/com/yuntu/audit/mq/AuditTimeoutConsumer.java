package com.yuntu.audit.mq;

import com.rabbitmq.client.Channel;
import com.yuntu.audit.config.AuditDelayQueueConfig;
import com.yuntu.audit.entity.AuditRecord;
import com.yuntu.audit.mapper.AuditRecordMapper;
import com.yuntu.audit.mapper.SysNotificationMapper;
import com.yuntu.common.entity.SysNotification;
import com.yuntu.common.utils.LoginUserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * ============================================================
 * 审批超时提醒消费者（AuditTimeoutConsumer）
 * ============================================================
 *
 * 监听 audit.timeout.handle.queue，处理 24h 未审批的提醒。
 *
 * 关键设计：
 *  - 业务幂等：消息经过 24h 延迟到达时，先查 audit_record.audit_result
 *    · 仍为 NULL → 未审批 → 发提醒通知
 *    · 不为 NULL → 已审批 → 静默 ack 丢弃
 *  - 租户上下文切换：消息处理线程无登录态，手动注入 tenantId
 *  - 手动 ACK：处理成功才 ack，异常 nack 不重回（避免无限循环）
 * ============================================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditTimeoutConsumer {

    private final AuditRecordMapper auditRecordMapper;
    private final SysNotificationMapper sysNotificationMapper;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @RabbitListener(queues = AuditDelayQueueConfig.AUDIT_TIMEOUT_HANDLE_QUEUE)
    public void handleAuditTimeout(@Payload AuditTimeoutMessage message,
                                   Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        LoginUserContext.LoginUser prev = LoginUserContext.getUser();
        try {
            LoginUserContext.LoginUser sysUser = new LoginUserContext.LoginUser();
            sysUser.setTenantId(message.getTenantId());
            sysUser.setRoleKey("SYSTEM");
            LoginUserContext.setUser(sysUser);

            log.info("[审批超时] 收到延迟消息 | auditRecordId={} | billNo={} | submitTime={}",
                    message.getAuditRecordId(), message.getBillNo(), message.getSubmitTime());

            AuditRecord record = auditRecordMapper.selectById(message.getAuditRecordId());
            if (record == null) {
                log.warn("[审批超时] 审批记录不存在，丢弃 | auditRecordId={}", message.getAuditRecordId());
                channel.basicAck(tag, false);
                return;
            }

            // 幂等：已审批则静默丢弃
            if (record.getAuditResult() != null) {
                log.info("[审批超时] 已审批，跳过提醒 | auditRecordId={} | result={}",
                        message.getAuditRecordId(), record.getAuditResult());
                channel.basicAck(tag, false);
                return;
            }

            // 发提醒通知给审批人
            sendTimeoutNotification(message, record);

            channel.basicAck(tag, false);

        } catch (Exception e) {
            log.error("[审批超时] 处理异常 | auditRecordId={} | error={}",
                    message.getAuditRecordId(), e.getMessage(), e);
            // 不重回队列，避免无限重试；交给 RabbitMQ retry/DLQ
            channel.basicNack(tag, false, false);
        } finally {
            if (prev != null) {
                LoginUserContext.setUser(prev);
            } else {
                LoginUserContext.clear();
            }
        }
    }

    /**
     * 发送审批超时提醒通知。
     * 与 AuditRecordService.sendNotification 风格一致，但独立实现以避免循环依赖。
     */
    private void sendTimeoutNotification(AuditTimeoutMessage message, AuditRecord record) {
        if (message.getAuditEmpId() == null) {
            log.warn("[审批超时] 审批人ID为空，无法发提醒 | auditRecordId={}", message.getAuditRecordId());
            return;
        }
        String bizTypeName = message.getBizType() != null && message.getBizType() == 1 ? "报销单" : "出差申请";
        String billNo = message.getBillNo() != null ? message.getBillNo() : "未知";
        BigDecimal amount = record.getTotalAmount() != null ? record.getTotalAmount() : BigDecimal.ZERO;
        String submitTimeStr = message.getSubmitTime() != null
                ? message.getSubmitTime().format(TIME_FORMATTER)
                : "未知";
        String applicantName = record.getEmpName() != null ? record.getEmpName() : "员工";

        SysNotification notification = new SysNotification();
        notification.setTenantId(message.getTenantId());
        notification.setTargetEmpId(message.getAuditEmpId());
        notification.setType(SysNotification.TYPE_REMIND);
        notification.setTitle(String.format("审批超时提醒：%s【%s】待您审批", bizTypeName, billNo));
        notification.setContent(String.format(
                "您好，%s提交的%s【%s】（金额：%.2f 元）已超过 24 小时未审批，提交时间：%s，请您尽快处理。",
                applicantName, bizTypeName, billNo, amount, submitTimeStr));
        notification.setBizType(message.getBizType() != null && message.getBizType() == 1
                ? SysNotification.BIZ_TYPE_EXPENSE
                : SysNotification.BIZ_TYPE_TRAVEL);
        notification.setBizId(record.getBillId());
        notification.setIsRead(0);

        try {
            sysNotificationMapper.insert(notification);
            log.info("[审批超时] 已发送提醒通知 | auditRecordId={} | targetEmpId={}",
                    message.getAuditRecordId(), message.getAuditEmpId());
        } catch (Exception e) {
            log.error("[审批超时] 发送通知失败 | auditRecordId={} | error={}",
                    message.getAuditRecordId(), e.getMessage());
            // 通知失败不阻断 ACK（消息已消费），避免重复提醒
        }
    }
}
