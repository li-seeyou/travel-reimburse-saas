package com.yuntu.tenant.user.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Data
public class DashboardDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    // 企业管理员统计
    private Integer employees;
    private BigDecimal totalBudget;
    private Integer monthBills;
    private BigDecimal avgExpense;

    // 平台管理员统计
    private Integer tenants;
    private Long users;
    private Long totalBills;
    private BigDecimal totalAmount;

    // 部门报销概览（企业管理员）
    private List<DeptExpense> deptExpenseList;

    // 最近注册企业（平台管理员）
    private List<TenantItem> recentTenants;

    // 管理提醒（企业管理员）
    private List<TodoItem> adminTodos;

    // 平台提醒（平台管理员）
    private List<TodoItem> platformTodos;

    // 系统通知/公告（按当前员工隔离）
    private List<NotificationItem> notifications;
    private Integer unreadCount;

    @Data
    public static class DeptExpense implements Serializable {
        private Long deptId;
        private String deptName;
        private Integer bills;
        private BigDecimal totalAmount;
        private BigDecimal budgetAmount;
        private Integer usageRate;
    }

    @Data
    public static class TenantItem implements Serializable {
        private Long tenantId;
        private String companyName;
        private String contactName;
        private String contactPhone;
        private Integer status;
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
