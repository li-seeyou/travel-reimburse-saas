package com.yuntu.finance.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Data
public class DashboardDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    // 财务统计
    private Integer pendingPayments;
    private BigDecimal monthPayAmount;
    private Integer monthBills;
    private Integer invoiceRate;
    /** 待付款金额合计（pay_status = 0 的 pay_amount 总和） */
    private BigDecimal pendingPayAmount;

    // 待付款列表
    private List<PendingPayment> pendingPaymentList;

    // 财务待办（待审批 + 待付款）
    private List<TodoItem> financeTodos;

    // 系统通知/公告（按当前员工隔离）
    private List<NotificationItem> notifications;
    private Integer unreadCount;

    // ============ 图表数据 ============
    // 最近 6 个月付款趋势（折线图 + 柱状图）
    private List<MonthlyPayStat> monthlyPayStats;

    @Data
    public static class PendingPayment implements Serializable {
        private Long id;
        private Long billId;
        private String billNo;
        private String empName;
        private BigDecimal totalAmount;
        private String auditTime;
    }

    @Data
    public static class TodoItem implements Serializable {
        private Long id;
        private String title;
        private String description;
        private String type;
        private String link;
        private Long billId;
    }

    @Data
    public static class NotificationItem implements Serializable {
        private Long id;
        private String type;
        private String typeName;
        private String title;
        private String content;
        private String bizType;
        private Long bizId;
        private Integer isRead;
        private String createTime;
    }

    /** 月度付款聚合：用于折线图 / 柱状图 */
    @Data
    public static class MonthlyPayStat implements Serializable {
        private String month;        // yyyy-MM
        private Integer billCount;   // 付款笔数
        private BigDecimal payAmount;// 付款金额
    }
}
