package com.yuntu.common.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 首页仪表盘数据
 */
@Data
public class DashboardDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    // ================== 统计卡片数据 ==================

    // 员工统计
    private Integer myBills;           // 我的报销单数量
    private BigDecimal totalExpense;   // 累计报销金额
    private Integer travelCount;       // 出差次数

    // 部门主管统计
    private Integer pendingApprovals;  // 待审批数量
    private Integer teamMembers;       // 团队成员数
    private BigDecimal teamExpense;    // 团队报销金额
    private Integer budgetUsage;       // 预算使用率(%)

    // 财务统计
    private Integer pendingPayments;   // 待付款数量
    private BigDecimal monthPayAmount; // 本月付款金额
    private Integer monthBills;        // 本月单据数量
    private Integer invoiceRate;       // 发票完整率(%)

    // 企业管理员统计
    private Integer employees;         // 员工总数
    private BigDecimal totalBudget;    // 总预算
    private BigDecimal avgExpense;     // 人均报销

    // 平台管理员统计
    private Integer tenants;           // 企业总数
    private Long users;               // 用户总数
    private Long totalBills;           // 单据总数
    private BigDecimal totalAmount;    // 总交易额

    // 默认统计
    private Integer pendingBills;      // 待审批单据
    private BigDecimal monthExpense;   // 本月报销金额
    private BigDecimal budgetSurplus;  // 剩余预算

    // ================== 列表数据 ==================

    // 最近报销记录（员工）
    private List<BillItem> recentBills;

    // 待我审批列表（部门主管）
    private List<PendingApproval> pendingApprovalList;

    // 待付款列表（财务）
    private List<PendingPayment> pendingPaymentList;

    // 部门报销概览（企业管理员）
    private List<DeptExpense> deptExpenseList;

    // 最近注册企业（平台管理员）
    private List<TenantItem> recentTenants;

    // ================== 待办事项 ==================

    // 我的待办（员工）
    private List<TodoItem> myTodos;

    // 审批提醒（部门主管）
    private List<TodoItem> approvalTodos;

    // 付款提醒（财务）
    private List<TodoItem> paymentTodos;

    // 管理提醒（企业管理员）
    private List<TodoItem> adminTodos;

    // 平台提醒（平台管理员）
    private List<TodoItem> platformTodos;

    // ================== 内部类 ==================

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
    public static class PendingApproval implements Serializable {
        private Long id;
        private String billNo;
        private String empName;
        private BigDecimal totalAmount;
        private String submitTime;
    }

    @Data
    public static class PendingPayment implements Serializable {
        private Long id;
        private String billNo;
        private String empName;
        private BigDecimal totalAmount;
        private String auditTime;
    }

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
}
