package com.yuntu.finance.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 财务统计分析模块统一响应 DTO
 * <p>
 * 4 个子页面共用此 DTO 的不同字段：
 * - 付款概览：KpiCards / Trend / DailyDistribution / PaymentMethodDistribution
 * - 部门费用排行：DeptRanking（支持点击钻取到员工明细）
 * - 费用类型分布：ExpenseTypeDistribution
 * - 人员报销排行：PersonRanking
 */
@Data
public class StatisticsDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 公共：查询月份 yyyy-MM（默认本月） */
    private String month;

    // ============ 1. 付款概览 ============

    /** 4 个 KPI 卡片 */
    private KpiCards kpiCards;

    /** 最近 12 个月付款趋势 */
    private List<MonthlyTrend> yearlyTrend;

    /** 本月每日付款分布（用于柱状图） */
    private List<DailyStat> dailyDistribution;

    /** 支付方式分布（饼图） */
    private List<NameValuePair> paymentMethodDistribution;

    // ============ 2. 部门费用排行（支持钻取） ============

    private List<DeptRankItem> deptRanking;

    /** 部门钻取详情：点击部门行后，返回该部门下员工排名 */
    private List<PersonRankItem> deptDrilldown;

    // ============ 3. 费用类型分布 ============

    /** 饼图：本月费用类型占比 */
    private List<NameValuePair> expenseTypeDistribution;

    /** 横向柱状图：本年各类型 TOP10 */
    private List<NameValuePair> expenseTypeTop10;

    // ============ 4. 人员报销排行（支持钻取） ============

    private List<PersonRankItem> personRanking;

    /** 人员钻取详情：点击员工行后，返回该员工的单据明细 */
    private List<BillDetailItem> personDrilldown;

    @Data
    public static class KpiCards implements Serializable {
        /** 本月付款总额 */
        private BigDecimal monthPayAmount;
        /** 待付款总额（pay_status = 0） */
        private BigDecimal pendingPayAmount;
        /** 本月付款笔数 */
        private Integer monthPayCount;
        /** 本月失败笔数 */
        private Integer monthFailCount;
        /** 较上月付款金额增长率（百分比，正数=增长，负数=下降，null=无上月数据） */
        private BigDecimal monthGrowthRate;
    }

    @Data
    public static class MonthlyTrend implements Serializable {
        private String month;        // yyyy-MM
        private BigDecimal amount;   // 付款金额
        private Integer count;       // 付款笔数
    }

    @Data
    public static class DailyStat implements Serializable {
        private String day;          // yyyy-MM-dd
        private BigDecimal amount;
        private Integer count;
    }

    @Data
    public static class NameValuePair implements Serializable {
        private String name;
        private BigDecimal value;
    }

    @Data
    public static class DeptRankItem implements Serializable {
        private Long deptId;
        private String deptName;
        private BigDecimal monthAmount;
        private BigDecimal yearAmount;
        /** 预算占比（百分比，0~100），若无预算则为 null */
        private BigDecimal budgetUsageRate;
        /** 是否预警（预算占比 > 80%） */
        private Boolean warning;
    }

    @Data
    public static class PersonRankItem implements Serializable {
        private Long empId;
        private String empName;
        private String deptName;
        private Integer monthCount;
        private BigDecimal monthAmount;
        /** 异常标记：HIGH_AMOUNT(高额预警) / HIGH_FREQ(频次预警) / null(正常) */
        private String alertFlag;
    }

    @Data
    public static class BillDetailItem implements Serializable {
        private Long billId;
        private String billNo;
        private String empName;
        private BigDecimal totalAmount;
        private String submitTime;
        private String statusName;
    }
}