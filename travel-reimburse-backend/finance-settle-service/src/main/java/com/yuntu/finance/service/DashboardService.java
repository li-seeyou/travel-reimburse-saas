package com.yuntu.finance.service;

import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.finance.dto.DashboardDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final RedisUtil redisUtil;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final DateTimeFormatter DT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // finance_payment 表的核心列（与 FinancePayment entity 字段对齐，MyBatis Plus 反射生成 SQL）
    private static final String FP_COLUMNS =
            "id, bill_id, payment_no, pay_amount, pay_status, pay_time, " +
            "fail_reason, finance_emp_id, tenant_id, create_time, update_time, is_deleted";

    /**
     * 获取财务首页数据
     */
    public DashboardDTO getFinanceDashboard() {
        Long tenantId = LoginUserContext.getTenantId();
        Long empId = LoginUserContext.getEmpId();

        String cacheKey = "dashboard:finance:" + tenantId + ":" + empId;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof DashboardDTO) return (DashboardDTO) cached;

        DashboardDTO dto = new DashboardDTO();

        // 1. 待付款数量（payStatus = 0）
        long pendingCount = 0L;
        try {
            Long cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM finance_payment WHERE tenant_id = ? AND pay_status = 0 AND is_deleted = 0",
                    Long.class, tenantId);
            pendingCount = cnt != null ? cnt : 0L;
        } catch (Exception e) {
            log.warn("查询待付款数量失败: {}", e.getMessage());
        }
        dto.setPendingPayments((int) pendingCount);

        // 2. 本月付款金额（pay_status = 1，本月已付款）
        YearMonth currentMonth = YearMonth.now();
        LocalDateTime monthStart = currentMonth.atDay(1).atStartOfDay();
        List<Map<String, Object>> monthPaymentRows = new ArrayList<>();
        try {
            monthPaymentRows = jdbcTemplate.queryForList(
                    "SELECT " + FP_COLUMNS + " FROM finance_payment " +
                    "WHERE tenant_id = ? AND pay_status = 1 AND create_time >= ? AND is_deleted = 0",
                    tenantId, monthStart);
        } catch (Exception e) {
            log.warn("查询本月付款金额失败: {}", e.getMessage());
        }
        BigDecimal monthPayAmount = BigDecimal.ZERO;
        for (Map<String, Object> row : monthPaymentRows) {
            Object amt = row.get("pay_amount");
            if (amt != null) {
                monthPayAmount = monthPayAmount.add(new BigDecimal(amt.toString()));
            }
        }
        dto.setMonthPayAmount(monthPayAmount);

        // 2.1 待付款金额合计（pay_status = 0 的 pay_amount 总和）
        try {
            BigDecimal pendingPayAmount = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(pay_amount), 0) FROM finance_payment " +
                    "WHERE tenant_id = ? AND pay_status = 0 AND is_deleted = 0",
                    BigDecimal.class, tenantId);
            dto.setPendingPayAmount(pendingPayAmount != null ? pendingPayAmount : BigDecimal.ZERO);
        } catch (Exception e) {
            log.warn("查询待付款金额合计失败: {}", e.getMessage());
            dto.setPendingPayAmount(BigDecimal.ZERO);
        }

        // 3. 本月单据数量（本月已付款的单据数）
        dto.setMonthBills(monthPaymentRows.size());

        // 4. 发票完整率（待实现，可按需接入发票数据）
        dto.setInvoiceRate(100);

        // 5. 待付款列表（pay_status = 0，最近 5 条）
        List<Map<String, Object>> pendingListRows = new ArrayList<>();
        try {
            pendingListRows = jdbcTemplate.queryForList(
                    "SELECT " + FP_COLUMNS + " FROM finance_payment " +
                    "WHERE tenant_id = ? AND pay_status = 0 AND is_deleted = 0 " +
                    "ORDER BY create_time DESC LIMIT 5",
                    tenantId);
        } catch (Exception e) {
            log.warn("查询待付款列表失败: {}", e.getMessage());
        }
        List<DashboardDTO.PendingPayment> payments = new ArrayList<>();
        for (Map<String, Object> row : pendingListRows) {
            DashboardDTO.PendingPayment pp = new DashboardDTO.PendingPayment();
            pp.setId(toLong(row.get("id")));
            pp.setBillId(toLong(row.get("bill_id")));
            pp.setBillNo(row.get("payment_no") != null ? row.get("payment_no").toString()
                    : ("PAY-" + row.get("id")));
            // 查询报销单对应的员工姓名
            String empName = "未知";
            try {
                String sql = "SELECT e.emp_name FROM expense_bill b JOIN sys_employee e ON b.emp_id = e.id WHERE b.id = ? AND b.is_deleted = 0";
                var rs = jdbcTemplate.queryForRowSet(sql, pp.getBillId());
                if (rs.next()) {
                    empName = rs.getString("emp_name");
                }
            } catch (Exception ignored) {}
            pp.setEmpName(empName);
            pp.setTotalAmount(row.get("pay_amount") != null ? new BigDecimal(row.get("pay_amount").toString()) : null);
            Object createTime = row.get("create_time");
            pp.setAuditTime(createTime != null ? formatTimestamp(createTime) : "");
            payments.add(pp);
        }
        dto.setPendingPaymentList(payments);

        // 6. 财务待办（待审批 + 待付款）
        List<DashboardDTO.TodoItem> todos = new ArrayList<>();

        // 6.1 待审批（audit_level = 2 财务审批层，audit_result IS NULL 表示未审批）
        long pendingApprovalCount = 0L;
        try {
            Long cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM audit_record WHERE tenant_id = ? AND audit_level = 2 AND audit_result IS NULL AND is_deleted = 0",
                    Long.class, tenantId);
            pendingApprovalCount = cnt != null ? cnt : 0L;
        } catch (Exception e) {
            log.warn("查询待审批数量失败: {}", e.getMessage());
        }
        if (pendingApprovalCount > 0) {
            DashboardDTO.TodoItem approvalTodo = new DashboardDTO.TodoItem();
            approvalTodo.setId(1L);
            approvalTodo.setTitle("待审批报销");
            approvalTodo.setDescription("您有 " + pendingApprovalCount + " 份报销单待审批");
            approvalTodo.setType("warning");
            approvalTodo.setLink("/audit/expense");
            todos.add(approvalTodo);
        }

        // 6.2 待付款（pay_status = 0）
        if (pendingCount > 0) {
            DashboardDTO.TodoItem paymentTodo = new DashboardDTO.TodoItem();
            paymentTodo.setId(2L);
            paymentTodo.setTitle("待付款");
            paymentTodo.setDescription("您有 " + pendingCount + " 笔付款待处理");
            paymentTodo.setType("warning");
            paymentTodo.setLink("/finance/payment");
            todos.add(paymentTodo);
        }
        dto.setFinanceTodos(todos);

        // 7. 系统通知/公告（按当前员工 empId 隔离）
        List<DashboardDTO.NotificationItem> notifications = queryNotifications(tenantId, empId);
        dto.setNotifications(notifications);
        int unreadCount = 0;
        for (DashboardDTO.NotificationItem n : notifications) {
            if (n != null && n.getIsRead() != null && n.getIsRead() == 0) {
                unreadCount++;
            }
        }
        dto.setUnreadCount(unreadCount);

        // 8. 最近 6 个月付款趋势（折线 + 柱状图）—— 已付款记录按月聚合
        dto.setMonthlyPayStats(queryMonthlyPayStats(tenantId, 6));

        redisUtil.set(cacheKey, dto, 2, java.util.concurrent.TimeUnit.MINUTES);
        return dto;
    }

    /** Long 安全转换 */
    private static Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        return Long.parseLong(o.toString());
    }

    /** 时间戳安全格式化为字符串 */
    private static String formatTimestamp(Object ts) {
        if (ts == null) return "";
        if (ts instanceof LocalDateTime) {
            return ((LocalDateTime) ts).format(DT_FORMATTER);
        }
        if (ts instanceof java.sql.Timestamp) {
            return ((java.sql.Timestamp) ts).toLocalDateTime().format(DT_FORMATTER);
        }
        return ts.toString();
    }

    /**
     * 查询最近 N 个月付款趋势
     * 返回数据按月份升序排列（最旧 → 最新）
     * 没有数据的月份也会以 0 填充，便于前端图表保持 X 轴连续
     */
    private List<DashboardDTO.MonthlyPayStat> queryMonthlyPayStats(Long tenantId, int months) {
        if (months <= 0) months = 6;
        DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyy-MM");
        Map<String, BigDecimal> amountMap = new LinkedHashMap<>();
        Map<String, Integer> countMap = new LinkedHashMap<>();

        // 1) 预先生成最近 N 个月的占位（保证 X 轴连续）
        YearMonth now = YearMonth.now();
        for (int i = months - 1; i >= 0; i--) {
            String ym = now.minusMonths(i).format(YM);
            amountMap.put(ym, BigDecimal.ZERO);
            countMap.put(ym, 0);
        }

        // 2) 从 DB 拉最近 N 个月的数据
        YearMonth startMonth = now.minusMonths(months - 1L);
        LocalDateTime startTime = startMonth.atDay(1).atStartOfDay();
        try {
            String sql = "SELECT DATE_FORMAT(pay_time, '%Y-%m') AS ym, " +
                    "  COUNT(*) AS cnt, " +
                    "  COALESCE(SUM(pay_amount), 0) AS amount " +
                    "FROM finance_payment " +
                    "WHERE tenant_id = ? AND pay_status = 1 AND is_deleted = 0 " +
                    "  AND pay_time >= ? " +
                    "GROUP BY DATE_FORMAT(pay_time, '%Y-%m')";
            jdbcTemplate.query(sql, rs -> {
                String ym = rs.getString("ym");
                if (ym != null && amountMap.containsKey(ym)) {
                    amountMap.put(ym, rs.getBigDecimal("amount"));
                    countMap.put(ym, rs.getInt("cnt"));
                }
            }, tenantId, startTime);
        } catch (Exception e) {
            log.warn("查询月度付款趋势失败: {}", e.getMessage());
        }

        // 3) 按月份升序组装结果
        List<DashboardDTO.MonthlyPayStat> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : amountMap.entrySet()) {
            DashboardDTO.MonthlyPayStat stat = new DashboardDTO.MonthlyPayStat();
            stat.setMonth(entry.getKey());
            stat.setBillCount(countMap.get(entry.getKey()));
            stat.setPayAmount(entry.getValue());
            result.add(stat);
        }
        return result;
    }

    private List<DashboardDTO.NotificationItem> queryNotifications(Long tenantId, Long empId) {
        if (empId == null) return new ArrayList<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        try {
            rows = jdbcTemplate.queryForList(
                    "SELECT id, type, title, content, biz_type, biz_id, is_read, create_time " +
                    "FROM sys_notification " +
                    "WHERE tenant_id = ? AND target_emp_id = ? AND is_deleted = 0 " +
                    "ORDER BY create_time DESC LIMIT 10",
                    tenantId, empId);
        } catch (Exception e) {
            log.warn("查询系统通知失败: {}", e.getMessage());
        }

        List<DashboardDTO.NotificationItem> notifications = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            DashboardDTO.NotificationItem item = new DashboardDTO.NotificationItem();
            item.setId(toLong(row.get("id")));
            item.setType(toStr(row.get("type")));
            item.setTypeName(getNotificationTypeName(toStr(row.get("type"))));
            item.setTitle(toStr(row.get("title")));
            item.setContent(toStr(row.get("content")));
            Object bizType = row.get("biz_type");
            item.setBizType(bizType == null ? null : String.valueOf(bizType));
            item.setBizId(toLong(row.get("biz_id")));
            Object isRead = row.get("is_read");
            item.setIsRead(isRead == null ? 0 : (isRead instanceof Number ? ((Number) isRead).intValue() : Integer.parseInt(isRead.toString())));
            Object ts = row.get("create_time");
            item.setCreateTime(ts != null ? formatTimestamp(ts) : "");
            notifications.add(item);
        }
        return notifications;
    }

    private static String toStr(Object o) {
        return o == null ? null : o.toString();
    }

    private String getNotificationTypeName(String type) {
        if (type == null) return "";
        return switch (type) {
            case "NOTICE" -> "公告";
            case "REMIND" -> "提醒";
            case "NOTIFY" -> "通知";
            default -> "通知";
        };
    }
}
