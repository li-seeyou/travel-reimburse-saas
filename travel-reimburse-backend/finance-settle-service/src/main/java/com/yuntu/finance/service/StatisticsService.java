package com.yuntu.finance.service;

import com.yuntu.common.utils.RedisUtil;
import com.yuntu.finance.dto.StatisticsDTO.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 财务统计分析服务
 * <p>
 * 设计要点：
 * 1. 全部用 JdbcTemplate + 原生 SQL 聚合，避免多表 JOIN 在 MyBatis Plus 中难维护
 * 2. 所有方法带 tenantId 隔离，调用方无需关心
 * 3. 月度统计以 {@code month} 参数为锚点（yyyy-MM），默认本月
 * 4. 钻取接口（drilldown）是"按需查询"，不做缓存
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final RedisUtil redisUtil;
    private final JdbcTemplate jdbcTemplate;

    private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 高额预警阈值：单月报销金额 ≥ 10000 */
    private static final BigDecimal HIGH_AMOUNT_THRESHOLD = new BigDecimal("10000");
    /** 频次预警阈值：单月报销笔数 ≥ 10 */
    private static final int HIGH_FREQ_THRESHOLD = 10;
    /** 预算占比预警阈值 */
    private static final BigDecimal BUDGET_WARNING_RATE = new BigDecimal("80");

    // ===================================================================
    // 1. 付款概览
    // ===================================================================

    public KpiCards getKpiCards(Long tenantId, String month) {
        YearMonth ym = parseMonth(month);
        LocalDateTime monthStart = ym.atDay(1).atStartOfDay();
        LocalDateTime monthEnd = ym.plusMonths(1).atDay(1).atStartOfDay();
        YearMonth prevYm = ym.minusMonths(1);
        LocalDateTime prevStart = prevYm.atDay(1).atStartOfDay();

        KpiCards kpi = new KpiCards();

        // 本月付款总额 + 笔数 + 失败笔数
        try {
            Map<String, Object> row = jdbcTemplate.queryForMap(
                    "SELECT COALESCE(SUM(CASE WHEN pay_status = 1 THEN pay_amount ELSE 0 END), 0) AS amount, " +
                            "  SUM(CASE WHEN pay_status = 1 THEN 1 ELSE 0 END) AS cnt, " +
                            "  SUM(CASE WHEN pay_status = 3 THEN 1 ELSE 0 END) AS failCnt " +
                            "FROM finance_payment WHERE tenant_id = ? AND is_deleted = 0 " +
                            "  AND create_time >= ? AND create_time < ?",
                    tenantId, monthStart, monthEnd);
            kpi.setMonthPayAmount(toBigDecimal(row.get("amount")));
            kpi.setMonthPayCount(toInt(row.get("cnt")));
            kpi.setMonthFailCount(toInt(row.get("failCnt")));
        } catch (Exception e) {
            log.warn("查询KPI失败", e);
            kpi.setMonthPayAmount(BigDecimal.ZERO);
            kpi.setMonthPayCount(0);
            kpi.setMonthFailCount(0);
        }

        // 待付款总额
        try {
            BigDecimal pending = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(pay_amount), 0) FROM finance_payment " +
                            "WHERE tenant_id = ? AND pay_status = 0 AND is_deleted = 0",
                    BigDecimal.class, tenantId);
            kpi.setPendingPayAmount(pending != null ? pending : BigDecimal.ZERO);
        } catch (Exception e) {
            kpi.setPendingPayAmount(BigDecimal.ZERO);
        }

        // 增长率（本月 vs 上月）
        try {
            BigDecimal prevAmount = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(pay_amount), 0) FROM finance_payment " +
                            "WHERE tenant_id = ? AND pay_status = 1 AND is_deleted = 0 " +
                            "  AND create_time >= ? AND create_time < ?",
                    BigDecimal.class, tenantId, prevStart, monthStart);
            if (prevAmount != null && prevAmount.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal rate = kpi.getMonthPayAmount()
                        .subtract(prevAmount)
                        .divide(prevAmount, 4, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"));
                kpi.setMonthGrowthRate(rate);
            } else {
                kpi.setMonthGrowthRate(null);
            }
        } catch (Exception e) {
            kpi.setMonthGrowthRate(null);
        }

        return kpi;
    }

    public List<MonthlyTrend> getYearlyTrend(Long tenantId) {
        Map<String, MonthlyTrend> map = new LinkedHashMap<>();
        YearMonth now = YearMonth.now();
        for (int i = 11; i >= 0; i--) {
            String ym = now.minusMonths(i).format(YM);
            MonthlyTrend t = new MonthlyTrend();
            t.setMonth(ym);
            t.setAmount(BigDecimal.ZERO);
            t.setCount(0);
            map.put(ym, t);
        }
        LocalDateTime start = now.minusMonths(11).atDay(1).atStartOfDay();
        try {
            jdbcTemplate.query(
                    "SELECT DATE_FORMAT(create_time, '%Y-%m') AS ym, " +
                            "  COALESCE(SUM(pay_amount), 0) AS amount, " +
                            "  COUNT(*) AS cnt " +
                            "FROM finance_payment " +
                            "WHERE tenant_id = ? AND pay_status = 1 AND is_deleted = 0 " +
                            "  AND create_time >= ? " +
                            "GROUP BY DATE_FORMAT(create_time, '%Y-%m')",
                    rs -> {
                        String ym = rs.getString("ym");
                        if (ym != null && map.containsKey(ym)) {
                            map.get(ym).setAmount(rs.getBigDecimal("amount"));
                            map.get(ym).setCount(rs.getInt("cnt"));
                        }
                    }, tenantId, start);
        } catch (Exception e) {
            log.warn("查询年度趋势失败", e);
        }
        return new ArrayList<>(map.values());
    }

    public List<DailyStat> getDailyDistribution(Long tenantId, String month) {
        YearMonth ym = parseMonth(month);
        Map<String, DailyStat> map = new LinkedHashMap<>();
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            String d = ym.atDay(day).format(YMD);
            DailyStat s = new DailyStat();
            s.setDay(d);
            s.setAmount(BigDecimal.ZERO);
            s.setCount(0);
            map.put(d, s);
        }
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();
        try {
            jdbcTemplate.query(
                    "SELECT DATE_FORMAT(create_time, '%Y-%m-%d') AS d, " +
                            "  COALESCE(SUM(pay_amount), 0) AS amount, " +
                            "  COUNT(*) AS cnt " +
                            "FROM finance_payment " +
                            "WHERE tenant_id = ? AND pay_status = 1 AND is_deleted = 0 " +
                            "  AND create_time >= ? AND create_time < ? " +
                            "GROUP BY DATE_FORMAT(create_time, '%Y-%m-%d')",
                    rs -> {
                        String d = rs.getString("d");
                        if (d != null && map.containsKey(d)) {
                            map.get(d).setAmount(rs.getBigDecimal("amount"));
                            map.get(d).setCount(rs.getInt("cnt"));
                        }
                    }, tenantId, start, end);
        } catch (Exception e) {
            log.warn("查询日分布失败", e);
        }
        return new ArrayList<>(map.values());
    }

    public List<NameValuePair> getPaymentMethodDistribution(Long tenantId, String month) {
        YearMonth ym = parseMonth(month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();
        List<NameValuePair> result = new ArrayList<>();
        try {
            // 项目当前 finance_payment 表没有 payment_method 字段，按 pay_status 拆分（已付/待付/失败）作为简化版
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT pay_status, COALESCE(SUM(pay_amount), 0) AS amount " +
                            "FROM finance_payment " +
                            "WHERE tenant_id = ? AND is_deleted = 0 " +
                            "  AND create_time >= ? AND create_time < ? " +
                            "GROUP BY pay_status",
                    tenantId, start, end);
            for (Map<String, Object> row : rows) {
                NameValuePair p = new NameValuePair();
                int st = toInt(row.get("pay_status"));
                p.setName(switch (st) {
                    case 1 -> "已付款";
                    case 0 -> "待付款";
                    case 3 -> "付款失败";
                    default -> "其他";
                });
                p.setValue(toBigDecimal(row.get("amount")));
                result.add(p);
            }
        } catch (Exception e) {
            log.warn("查询支付方式失败", e);
        }
        return result;
    }

    // ===================================================================
// 4. 部门费用排行（含钻取）
        // ===================================================================

    /**
     * 部门费用排行
     * <p>
     * 数据筛选条件：
     * - 报销单 status IN (0待提交, 1一级审批中, 2二级审批中, 3待付款, 6已付款) — 包含草稿和"已发生"的报销
     * - 通过 expense_item 关联费用明细，统计部门总金额
     * - 关联 dept_budget 拿预算（预算表字段：budget_month + total_amount）
     */
    public List<DeptRankItem> getDeptRanking(Long tenantId, String month) {
        YearMonth ym = parseMonth(month);
        LocalDateTime monthStart = ym.atDay(1).atStartOfDay();
        LocalDateTime monthEnd = ym.plusMonths(1).atDay(1).atStartOfDay();
        LocalDateTime yearStart = LocalDate.of(ym.getYear(), 1, 1).atStartOfDay();
        LocalDateTime yearEnd = LocalDate.of(ym.getYear() + 1, 1, 1).atStartOfDay();

        List<DeptRankItem> result = new ArrayList<>();
        String cacheKey = "stats:deptRank:" + tenantId + ":" + ym;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof List) return (List<DeptRankItem>) cached;

        try {
            log.debug("查询部门排行: tenantId={}, month={}", tenantId, ym);

            // 1. 查询本月各部门聚合金额（独立 SQL，避免 ? 在子查询中导致 JDBC 驱动参数计数错误）
            Map<Long, BigDecimal> monthMap = new HashMap<>();
            jdbcTemplate.query(
                    "SELECT b.dept_id, SUM(i.amount) AS month_amt " +
                            "FROM expense_bill b " +
                            "JOIN expense_item i ON i.bill_id = b.id AND i.tenant_id = b.tenant_id " +
                            "WHERE b.tenant_id = ? AND b.is_deleted = 0 AND i.is_deleted = 0 " +
                            "  AND b.status IN (0,1,2,3,6) " +
                            "  AND b.create_time >= ? AND b.create_time < ? " +
                            "GROUP BY b.dept_id",
                    rs -> {
                        Long deptId = rs.getLong("dept_id");
                        BigDecimal amt = rs.getBigDecimal("month_amt");
                        if (deptId != null && amt != null) monthMap.put(deptId, amt);
                    }, tenantId, monthStart, monthEnd);

            // 2. 查询本年各部门聚合金额
            Map<Long, BigDecimal> yearMap = new HashMap<>();
            jdbcTemplate.query(
                    "SELECT b.dept_id, SUM(i.amount) AS year_amt " +
                            "FROM expense_bill b " +
                            "JOIN expense_item i ON i.bill_id = b.id AND i.tenant_id = b.tenant_id " +
                            "WHERE b.tenant_id = ? AND b.is_deleted = 0 AND i.is_deleted = 0 " +
                            "  AND b.status IN (0,1,2,3,6) " +
                            "  AND b.create_time >= ? AND b.create_time < ? " +
                            "GROUP BY b.dept_id",
                    rs -> {
                        Long deptId = rs.getLong("dept_id");
                        BigDecimal amt = rs.getBigDecimal("year_amt");
                        if (deptId != null && amt != null) yearMap.put(deptId, amt);
                    }, tenantId, yearStart, yearEnd);

            // 3. 查询各部门当月预算（独立查询，避免 ? 在标量子查询中）
            Map<Long, BigDecimal> budgetMap = new HashMap<>();
            jdbcTemplate.query(
                    "SELECT dept_id, total_amount FROM dept_budget " +
                            "WHERE tenant_id = ? AND budget_month = ?",
                    rs -> {
                        Long deptId = rs.getLong("dept_id");
                        BigDecimal amt = rs.getBigDecimal("total_amount");
                        if (deptId != null && amt != null) budgetMap.put(deptId, amt);
                    }, tenantId, ym.toString());

            // 4. 查询部门列表
            List<Map<String, Object>> deptRows = jdbcTemplate.queryForList(
                    "SELECT d.id AS dept_id, d.dept_name " +
                            "FROM sys_department d " +
                            "WHERE d.tenant_id = ? AND d.is_deleted = 0",
                    tenantId);

            // 5. 组装结果
            for (Map<String, Object> row : deptRows) {
                Long deptId = toLong(row.get("dept_id"));
                BigDecimal monthAmt = monthMap.getOrDefault(deptId, BigDecimal.ZERO);
                BigDecimal yearAmt = yearMap.getOrDefault(deptId, BigDecimal.ZERO);

                // 过滤无数据部门
                if (monthAmt.compareTo(BigDecimal.ZERO) == 0 && yearAmt.compareTo(BigDecimal.ZERO) == 0) {
                    continue;
                }

                DeptRankItem item = new DeptRankItem();
                item.setDeptId(deptId);
                item.setDeptName(toStr(row.get("dept_name")));
                item.setMonthAmount(monthAmt);
                item.setYearAmount(yearAmt);

                BigDecimal budget = budgetMap.get(deptId);
                if (budget != null && budget.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal rate = monthAmt
                            .divide(budget, 4, RoundingMode.HALF_UP)
                            .multiply(new BigDecimal("100"));
                    item.setBudgetUsageRate(rate);
                    item.setWarning(rate.compareTo(BUDGET_WARNING_RATE) > 0);
                } else {
                    item.setBudgetUsageRate(null);
                    item.setWarning(false);
                }
                result.add(item);
            }

            // 6. 按本月金额降序排序
            result.sort((a, b) -> b.getMonthAmount().compareTo(a.getMonthAmount()));
            log.debug("查询部门排行结果: {} 条", result.size());
            redisUtil.set(cacheKey, result, 5, java.util.concurrent.TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("查询部门排行失败", e);
        }
        return result;
    }

    /** 钻取：某部门下员工报销排行 */
    public List<PersonRankItem> getDeptDrilldown(Long tenantId, Long deptId, String month) {
        return getPersonRankingInternal(tenantId, month,
                "AND b.dept_id = ? ", deptId);
    }

    // ===================================================================
    // 3. 费用类型分布
    // ===================================================================

    /**
     * 费用类型分布
     * <p>
     * 费用类型在 expense_item.cost_type 字段，含义：1交通 2住宿 3餐饮 4补贴 5招待
     * 不在 invoice_info 表里（invoice_info 只是发票图片信息）
     */
    public List<NameValuePair> getExpenseTypeDistribution(Long tenantId, String month) {
        YearMonth ym = parseMonth(month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();
        List<NameValuePair> result = new ArrayList<>();
        String cacheKey = "stats:expenseType:" + tenantId + ":" + ym;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof List) return (List<NameValuePair>) cached;

        try {
            log.debug("查询费用类型分布: tenantId={}, month={}", tenantId, ym);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT i.cost_type, COALESCE(SUM(i.amount), 0) AS amount " +
                            "FROM expense_item i " +
                            "JOIN expense_bill b ON i.bill_id = b.id AND i.tenant_id = b.tenant_id " +
                            "WHERE i.tenant_id = ? AND i.is_deleted = 0 AND b.is_deleted = 0 " +
                            "  AND b.status IN (0,1,2,3,6)" +
                            "  AND b.create_time >= ? AND b.create_time < ? " +
                            "GROUP BY i.cost_type " +
                            "ORDER BY amount DESC",
                    tenantId, start, end);
            for (Map<String, Object> row : rows) {
                NameValuePair p = new NameValuePair();
                p.setName(getExpenseTypeName(toInt(row.get("cost_type"))));
                p.setValue(toBigDecimal(row.get("amount")));
                result.add(p);
            }
            log.debug("查询费用类型分布结果: {} 条", result.size());
            redisUtil.set(cacheKey, result, 5, java.util.concurrent.TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("查询费用类型分布失败", e);
        }
        return result;
    }

    public List<NameValuePair> getExpenseTypeTop10(Long tenantId, int year) {
        LocalDateTime start = LocalDate.of(year, 1, 1).atStartOfDay();
        LocalDateTime end = LocalDate.of(year + 1, 1, 1).atStartOfDay();
        List<NameValuePair> result = new ArrayList<>();
        String cacheKey = "stats:top10:" + tenantId + ":" + year;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof List) return (List<NameValuePair>) cached;

        try {
            log.debug("查询TOP10: tenantId={}, year={}", tenantId, year);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT i.cost_type, COALESCE(SUM(i.amount), 0) AS amount " +
                            "FROM expense_item i " +
                            "JOIN expense_bill b ON i.bill_id = b.id AND i.tenant_id = b.tenant_id " +
                            "WHERE i.tenant_id = ? AND i.is_deleted = 0 AND b.is_deleted = 0 " +
                            "  AND b.status IN (0,1,2,3,6)" +
                            "  AND b.create_time >= ? AND b.create_time < ? " +
                            "GROUP BY i.cost_type " +
                            "ORDER BY amount DESC LIMIT 10",
                    tenantId, start, end);
            for (Map<String, Object> row : rows) {
                NameValuePair p = new NameValuePair();
                p.setName(getExpenseTypeName(toInt(row.get("cost_type"))));
                p.setValue(toBigDecimal(row.get("amount")));
                result.add(p);
            }
            log.debug("查询TOP10结果: {} 条", result.size());
            redisUtil.set(cacheKey, result, 5, java.util.concurrent.TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("查询TOP10失败", e);
        }
        return result;
    }

    // ===================================================================
    // 4. 人员报销排行（含钻取）
    // ===================================================================

    public List<PersonRankItem> getPersonRanking(Long tenantId, String month) {
        return getPersonRankingInternal(tenantId, month, "", null);
    }

    /** 钻取：某员工的单据明细 */
    public List<BillDetailItem> getPersonDrilldown(Long tenantId, Long empId, String month) {
        YearMonth ym = parseMonth(month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();
        List<BillDetailItem> result = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT b.id, b.bill_no, b.total_amount, b.create_time, b.status, e.emp_name " +
                            "FROM expense_bill b " +
                            "JOIN sys_employee e ON b.emp_id = e.id " +
                            "WHERE b.tenant_id = ? AND b.is_deleted = 0 AND b.emp_id = ? " +
                            "  AND b.create_time >= ? AND b.create_time < ? " +
                            "ORDER BY b.create_time DESC",
                    tenantId, empId, start, end);
            for (Map<String, Object> row : rows) {
                BillDetailItem item = new BillDetailItem();
                item.setBillId(toLong(row.get("id")));
                item.setBillNo(toStr(row.get("bill_no")));
                item.setEmpName(toStr(row.get("emp_name")));
                item.setTotalAmount(toBigDecimal(row.get("total_amount")));
                Object ts = row.get("create_time");
                String tsStr = ts != null ? ts.toString() : "";
                item.setSubmitTime(tsStr.length() >= 16 ? tsStr.substring(0, 16) : tsStr);
                item.setStatusName(getBillStatusName(toInt(row.get("status"))));
                result.add(item);
            }
        } catch (Exception e) {
            log.warn("查询员工单据明细失败", e);
        }
        return result;
    }

    // ===================================================================
    // 内部方法
    // ===================================================================

    /** 通用：员工报销排行（带可选 where 条件，支持钻取） */
    private List<PersonRankItem> getPersonRankingInternal(Long tenantId, String month,
                                                           String extraWhere, Object extraParam) {
        YearMonth ym = parseMonth(month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();
        List<PersonRankItem> result = new ArrayList<>();
        // 仅缓存标准人员排行（不含钻取），钻取结果变化快不缓存
        boolean shouldCache = (extraParam == null);
        String cacheKey = "stats:personRank:" + tenantId + ":" + ym;
        if (shouldCache) {
            Object cached = redisUtil.get(cacheKey);
            if (cached instanceof List) return (List<PersonRankItem>) cached;
        }

        try {
            log.debug("查询人员排行: tenantId={}, month={}", tenantId, ym);
            String sql =
                    "SELECT e.id AS emp_id, e.emp_name, d.dept_name, " +
                            "  COUNT(DISTINCT b.id) AS cnt, " +
                            "  COALESCE(SUM(item_agg.item_amount), 0) AS amount " +
                            "FROM expense_bill b " +
                            "JOIN sys_employee e ON b.emp_id = e.id " +
                            "LEFT JOIN sys_department d ON e.dept_id = d.id " +
                            "LEFT JOIN ( " +
                            "  SELECT bill_id, tenant_id, SUM(amount) AS item_amount " +
                            "  FROM expense_item WHERE is_deleted = 0 GROUP BY bill_id, tenant_id " +
                            ") item_agg ON item_agg.bill_id = b.id AND item_agg.tenant_id = b.tenant_id " +
                            "WHERE b.tenant_id = ? AND b.is_deleted = 0 " +
                            "  AND b.status IN (0,1,2,3,6)" +
                            "  AND b.create_time >= ? AND b.create_time < ? " +
                            "  " + extraWhere +
                            "GROUP BY e.id, e.emp_name, d.dept_name " +
                            "ORDER BY amount DESC LIMIT 50";
            List<Map<String, Object>> rows;
            if (extraParam != null) {
                rows = jdbcTemplate.queryForList(sql, tenantId, start, end, extraParam);
            } else {
                rows = jdbcTemplate.queryForList(sql, tenantId, start, end);
            }
            for (Map<String, Object> row : rows) {
                PersonRankItem item = new PersonRankItem();
                item.setEmpId(toLong(row.get("emp_id")));
                item.setEmpName(toStr(row.get("emp_name")));
                item.setDeptName(toStr(row.get("dept_name")));
                item.setMonthCount(toInt(row.get("cnt")));
                item.setMonthAmount(toBigDecimal(row.get("amount")));

                String flag = null;
                if (item.getMonthAmount() != null && item.getMonthAmount().compareTo(HIGH_AMOUNT_THRESHOLD) >= 0) {
                    flag = "HIGH_AMOUNT";
                } else if (item.getMonthCount() != null && item.getMonthCount() >= HIGH_FREQ_THRESHOLD) {
                    flag = "HIGH_FREQ";
                }
                item.setAlertFlag(flag);
                result.add(item);
            }
            log.debug("查询人员排行结果: {} 条", result.size());
            if (shouldCache) {
                redisUtil.set(cacheKey, result, 5, java.util.concurrent.TimeUnit.MINUTES);
            }
        } catch (Exception e) {
            log.warn("查询员工排行失败", e);
        }
        return result;
    }

    private YearMonth parseMonth(String month) {
        try {
            return (month != null && !month.isBlank()) ? YearMonth.parse(month) : YearMonth.now();
        } catch (Exception e) {
            return YearMonth.now();
        }
    }

    private static BigDecimal toBigDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal) return (BigDecimal) o;
        try { return new BigDecimal(o.toString()); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    private static Integer toInt(Object o) {
        if (o == null) return 0;
        if (o instanceof Number) return ((Number) o).intValue();
        try { return Integer.parseInt(o.toString()); } catch (Exception e) { return 0; }
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        try { return Long.parseLong(o.toString()); } catch (Exception e) { return null; }
    }

    private static String toStr(Object o) { return o == null ? "" : o.toString(); }

    private static String getExpenseTypeName(Integer code) {
        if (code == null) return "其他";
        return switch (code) {
            case 1 -> "交通费";
            case 2 -> "住宿费";
            case 3 -> "餐饮费";
            case 4 -> "出差补贴";
            case 5 -> "业务招待费";
            default -> "其他";
        };
    }

    private static String getBillStatusName(Integer status) {
        if (status == null) return "";
        return switch (status) {
            case 0 -> "待提交";
            case 1 -> "一级审批中";
            case 2 -> "二级审批中";
            case 3 -> "待付款";
            case 4 -> "已驳回";
            case 5 -> "已作废";
            case 6 -> "已付款";
            default -> "未知";
        };
    }
}