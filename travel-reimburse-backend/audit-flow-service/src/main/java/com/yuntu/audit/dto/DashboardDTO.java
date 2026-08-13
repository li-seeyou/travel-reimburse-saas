package com.yuntu.audit.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Data
public class DashboardDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    // 部门主管统计
    private Integer pendingApprovals;
    private Integer teamMembers;
    private BigDecimal teamExpense;
    private BigDecimal budgetUsed;
    private BigDecimal budgetTotal;
    private Integer budgetUsage;

    // 待我审批列表（按类型分开）
    private List<PendingApproval> travelPendingList;
    private List<PendingApproval> expensePendingList;

    // 审批提醒
    private List<TodoItem> approvalTodos;

    // 系统通知/公告（按当前员工隔离）
    private List<NotificationItem> notifications;
    private Integer unreadCount;

    @Data
    public static class PendingApproval implements Serializable {
        private Long id;
        private Long billId;
        private String billNo;
        private String empName;
        private BigDecimal totalAmount;
        private String submitTime;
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
}
