package com.yuntu.expense.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Data
public class DashboardDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    // 员工统计
    private Integer myBills;
    private BigDecimal totalExpense;
    private Integer travelCount;

    // 最近报销记录
    private List<BillItem> recentBills;

    // 我的待办
    private List<TodoItem> myTodos;

    // 系统通知/公告
    private List<NotificationItem> notifications;
    private Integer unreadCount;

    @Data
    public static class BillItem implements Serializable {
        private Long id;
        private String billNo;
        private BigDecimal totalAmount;
        private Integer status;
        private String statusName;
        private String createTime;
    }

    @Data
    public static class TodoItem implements Serializable {
        private Long id;
        private String title;
        private String description;
        private String type;
        private String link;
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
