package com.yuntu.tenant.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yuntu.common.entity.SysNotification;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.tenant.user.dto.DashboardDTO;
import com.yuntu.tenant.user.entity.Department;
import com.yuntu.tenant.user.entity.Employee;
import com.yuntu.tenant.user.entity.PlatformTenant;
import com.yuntu.tenant.user.mapper.DepartmentMapper;
import com.yuntu.tenant.user.mapper.EmployeeMapper;
import com.yuntu.tenant.user.mapper.PlatformTenantMapper;
import com.yuntu.tenant.user.mapper.SysNotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final RedisUtil redisUtil;
    private final EmployeeMapper employeeMapper;
    private final DepartmentMapper departmentMapper;
    private final PlatformTenantMapper platformTenantMapper;
    private final SysNotificationMapper sysNotificationMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final DateTimeFormatter DT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter NOTIF_DT_FORMATTER = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    /**
     * 获取企业管理员首页数据
     */
    public DashboardDTO getEnterpriseAdminDashboard() {
        Long tenantId = LoginUserContext.getTenantId();

        String cacheKey = "dashboard:entAdmin:" + tenantId;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof DashboardDTO) return (DashboardDTO) cached;

        DashboardDTO dto = new DashboardDTO();

        // 1. 员工总数（不含管理员和平台管理员）
        LambdaQueryWrapper<Employee> empWrapper = new LambdaQueryWrapper<>();
        empWrapper.eq(Employee::getTenantId, tenantId)
                  .eq(Employee::getStatus, 1)
                  .notIn(Employee::getRoleKey, "ENTERPRISE_ADMIN", "PLATFORM_ADMIN");
        long empCount = employeeMapper.selectCount(empWrapper);
        dto.setEmployees((int) empCount);

        String currentMonth = YearMonth.now().format(MONTH_FORMATTER);

        // 2. 总预算（汇总当月所有部门的预算金额）
        BigDecimal totalBudget = BigDecimal.ZERO;
        try {
            totalBudget = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(total_amount), 0) FROM dept_budget " +
                    "WHERE tenant_id = ? AND budget_month = ? AND is_deleted = 0",
                    BigDecimal.class, tenantId, currentMonth);
        } catch (Exception e) {
            log.warn("查询预算总额失败: {}", e.getMessage());
        }
        dto.setTotalBudget(totalBudget != null ? totalBudget : BigDecimal.ZERO);

        // 3. 本月单据数量（本月 close_month 为当前月、且未逻辑删除的报销单）
        long monthBills = 0;
        BigDecimal monthExpense = BigDecimal.ZERO;
        try {
            Long billCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM expense_bill " +
                    "WHERE tenant_id = ? AND close_month = ? AND is_deleted = 0",
                    Long.class, tenantId, currentMonth);
            monthBills = billCount != null ? billCount : 0;

            BigDecimal expenseSum = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                    "WHERE tenant_id = ? AND close_month = ? AND is_deleted = 0",
                    BigDecimal.class, tenantId, currentMonth);
            monthExpense = expenseSum != null ? expenseSum : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("查询本月单据数失败: {}", e.getMessage());
        }
        dto.setMonthBills((int) monthBills);

        // 4. 人均报销 = 本月报销总额 / 员工数（员工为0时为0）
        BigDecimal avgExpense = BigDecimal.ZERO;
        if (empCount > 0 && monthExpense.compareTo(BigDecimal.ZERO) > 0) {
            avgExpense = monthExpense.divide(BigDecimal.valueOf(empCount), 2, RoundingMode.HALF_UP);
        }
        dto.setAvgExpense(avgExpense);

        // 5. 部门报销概览
        LambdaQueryWrapper<Department> deptWrapper = new LambdaQueryWrapper<>();
        deptWrapper.eq(Department::getTenantId, tenantId)
                    .eq(Department::getStatus, 1);
        List<Department> departments = departmentMapper.selectList(deptWrapper);
        List<DashboardDTO.DeptExpense> deptExpenses = departments.stream().map(dept -> {
            DashboardDTO.DeptExpense de = new DashboardDTO.DeptExpense();
            de.setDeptId(dept.getId());
            de.setDeptName(dept.getDeptName());

            // 查询当月预算
            BigDecimal deptBudgetAmount = BigDecimal.ZERO;
            try {
                deptBudgetAmount = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(total_amount, 0) FROM dept_budget " +
                        "WHERE tenant_id = ? AND dept_id = ? AND budget_month = ? AND is_deleted = 0",
                        BigDecimal.class, tenantId, dept.getId(), currentMonth);
            } catch (Exception e) {
                log.warn("查询部门预算失败: deptId={}, {}", dept.getId(), e.getMessage());
            }

            // 查询当月该部门已付款(status=6)的报销单数和金额（作为已使用预算）
            long deptBills = 0;
            BigDecimal deptUsedAmount = BigDecimal.ZERO;
            try {
                Long count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM expense_bill " +
                        "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                        Long.class, tenantId, dept.getId(), currentMonth);
                deptBills = count != null ? count : 0;

                BigDecimal sum = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                        "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                        BigDecimal.class, tenantId, dept.getId(), currentMonth);
                deptUsedAmount = sum != null ? sum : BigDecimal.ZERO;
            } catch (Exception e) {
                log.warn("查询部门已付款报销汇总失败: deptId={}, {}", dept.getId(), e.getMessage());
            }

            // 使用率 = 已付款金额 / 当月预算（如果预算>0）
            int usageRate = 0;
            if (deptBudgetAmount != null && deptBudgetAmount.compareTo(BigDecimal.ZERO) > 0) {
                usageRate = deptUsedAmount.multiply(BigDecimal.valueOf(100))
                        .divide(deptBudgetAmount, 0, RoundingMode.HALF_UP)
                        .intValue();
            }

            de.setBills((int) deptBills);
            de.setTotalAmount(deptUsedAmount);   // 团队报销金额 = 已付款金额
            de.setBudgetAmount(deptBudgetAmount);
            de.setUsageRate(usageRate);
            return de;
        }).toList();
        dto.setDeptExpenseList(deptExpenses);

        // 6. 管理提醒
        List<DashboardDTO.TodoItem> todos = new ArrayList<>();

        // 6.1 本月报销异常（本月已驳回的报销单）
        long monthRejectedBills = 0;
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM expense_bill " +
                    "WHERE tenant_id = ? AND close_month = ? AND status = 4 AND is_deleted = 0",
                    Long.class, tenantId, currentMonth);
            monthRejectedBills = count != null ? count : 0;
        } catch (Exception e) {
            log.warn("查询本月已驳回报销单失败: {}", e.getMessage());
        }
        if (monthRejectedBills > 0) {
            DashboardDTO.TodoItem rejectedTodo = new DashboardDTO.TodoItem();
            rejectedTodo.setId(1L);
            rejectedTodo.setTitle("本月报销异常");
            rejectedTodo.setDescription("本月有 " + monthRejectedBills + " 份报销单被驳回，请关注");
            rejectedTodo.setType("warning");
            rejectedTodo.setLink("/expense/bill?status=rejected");
            todos.add(rejectedTodo);
        }

        // 6.2 预算预警（使用率 >= 80% 的部门）
        long highUsageDeptCount = deptExpenses.stream()
                .filter(d -> d.getUsageRate() != null && d.getUsageRate() >= 80)
                .count();
        if (highUsageDeptCount > 0) {
            DashboardDTO.TodoItem budgetTodo = new DashboardDTO.TodoItem();
            budgetTodo.setId(2L);
            budgetTodo.setTitle("预算预警");
            budgetTodo.setDescription("本月有 " + highUsageDeptCount + " 个部门预算使用率超过 80%");
            budgetTodo.setType("warning");
            budgetTodo.setLink("/enterprise/budget");
            todos.add(budgetTodo);
        }

        // 6.3 待激活员工（status=0）
        long inactiveEmpCount = 0;
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sys_employee " +
                    "WHERE tenant_id = ? AND status = 0 AND is_deleted = 0",
                    Long.class, tenantId);
            inactiveEmpCount = count != null ? count : 0;
        } catch (Exception e) {
            log.warn("查询待激活员工数失败: {}", e.getMessage());
        }
        if (inactiveEmpCount > 0) {
            DashboardDTO.TodoItem inactiveTodo = new DashboardDTO.TodoItem();
            inactiveTodo.setId(3L);
            inactiveTodo.setTitle("待激活员工");
            inactiveTodo.setDescription("您有 " + inactiveEmpCount + " 名员工待激活");
            inactiveTodo.setType("info");
            inactiveTodo.setLink("/system/employee");
            todos.add(inactiveTodo);
        }

        dto.setAdminTodos(todos);

        // 7. 系统通知/公告（按当前员工 empId 隔离）
        dto.setNotifications(queryNotifications(tenantId, LoginUserContext.getEmpId()));

        redisUtil.set(cacheKey, dto, 2, java.util.concurrent.TimeUnit.MINUTES);
        return dto;
    }

    /**
     * 获取平台管理员首页数据
     */
    public DashboardDTO getPlatformAdminDashboard() {
        String cacheKey = "dashboard:platAdmin";
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof DashboardDTO) return (DashboardDTO) cached;

        DashboardDTO dto = new DashboardDTO();

        // 1. 企业总数
        LambdaQueryWrapper<PlatformTenant> tenantWrapper = new LambdaQueryWrapper<>();
        tenantWrapper.eq(PlatformTenant::getStatus, 1);
        long tenantCount = platformTenantMapper.selectCount(tenantWrapper);
        dto.setTenants((int) tenantCount);

        // 2. 用户总数（所有租户的员工）
        long userCount = employeeMapper.selectCount(null);
        dto.setUsers(userCount);

        // 3. 单据总数
        long totalBills = 0;
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM expense_bill WHERE is_deleted = 0",
                    Long.class);
            totalBills = count != null ? count : 0;
        } catch (Exception e) {
            log.warn("查询单据总数失败: {}", e.getMessage());
        }
        dto.setTotalBills(totalBills);

        // 4. 总交易额（所有报销单的金额总和）
        BigDecimal totalAmount = BigDecimal.ZERO;
        try {
            BigDecimal sum = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill WHERE is_deleted = 0",
                    BigDecimal.class);
            totalAmount = sum != null ? sum : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("查询总交易额失败: {}", e.getMessage());
        }
        dto.setTotalAmount(totalAmount);

        // 5. 最近注册企业（最近5个）
        LambdaQueryWrapper<PlatformTenant> recentWrapper = new LambdaQueryWrapper<>();
        recentWrapper.orderByDesc(PlatformTenant::getCreateTime)
                     .last("LIMIT 5");
        List<PlatformTenant> recentTenants = platformTenantMapper.selectList(recentWrapper);
        List<DashboardDTO.TenantItem> tenantItems = recentTenants.stream().map(t -> {
            DashboardDTO.TenantItem item = new DashboardDTO.TenantItem();
            item.setTenantId(t.getTenantId());
            item.setCompanyName(t.getCompanyName());
            item.setContactName(t.getContactName());
            item.setContactPhone(t.getContactPhone());
            item.setStatus(t.getStatus());
            item.setCreateTime(t.getCreateTime() != null ? t.getCreateTime().format(DT_FORMATTER) : "");
            return item;
        }).toList();
        dto.setRecentTenants(tenantItems);

        // 6. 平台通知/公告（按当前员工 empId 隔离）
        dto.setNotifications(queryNotifications(LoginUserContext.getTenantId(), LoginUserContext.getEmpId()));

        // 7. 平台提醒
        List<DashboardDTO.TodoItem> todos = new ArrayList<>();

        // 7.1 新注册企业（本月内创建的）
        LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        long newTenantCount = 0;
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM platform_tenant " +
                    "WHERE status = 1 AND is_deleted = 0 AND create_time >= ?",
                    Long.class, monthStart);
            newTenantCount = count != null ? count : 0;
        } catch (Exception e) {
            log.warn("查询新注册企业失败: {}", e.getMessage());
        }
        if (newTenantCount > 0) {
            DashboardDTO.TodoItem newTenantTodo = new DashboardDTO.TodoItem();
            newTenantTodo.setId(1L);
            newTenantTodo.setTitle("新注册企业");
            newTenantTodo.setDescription("本月新增 " + newTenantCount + " 家企业");
            newTenantTodo.setType("info");
            newTenantTodo.setLink("/system/tenant");
            todos.add(newTenantTodo);
        }

        // 7.2 异常企业（status=0 停用/冻结）
        long abnormalTenantCount = 0;
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM platform_tenant " +
                    "WHERE status = 0 AND is_deleted = 0",
                    Long.class);
            abnormalTenantCount = count != null ? count : 0;
        } catch (Exception e) {
            log.warn("查询异常企业数失败: {}", e.getMessage());
        }
        if (abnormalTenantCount > 0) {
            DashboardDTO.TodoItem abnormalTodo = new DashboardDTO.TodoItem();
            abnormalTodo.setId(2L);
            abnormalTodo.setTitle("异常企业");
            abnormalTodo.setDescription("有 " + abnormalTenantCount + " 家企业被冻结，请关注");
            abnormalTodo.setType("warning");
            abnormalTodo.setLink("/system/tenant?status=frozen");
            todos.add(abnormalTodo);
        }

        dto.setPlatformTodos(todos);

        redisUtil.set(cacheKey, dto, 5, java.util.concurrent.TimeUnit.MINUTES);
        return dto;
    }

    private List<DashboardDTO.NotificationItem> queryNotifications(Long tenantId, Long empId) {
        if (empId == null) return new ArrayList<>();
        LambdaQueryWrapper<SysNotification> notifWrapper = new LambdaQueryWrapper<>();
        notifWrapper.eq(SysNotification::getTenantId, tenantId)
                   .eq(SysNotification::getTargetEmpId, empId)
                   .eq(SysNotification::getIsDeleted, 0)
                   .orderByDesc(SysNotification::getCreateTime)
                   .last("LIMIT 10");
        List<SysNotification> notificationList = sysNotificationMapper.selectList(notifWrapper);

        List<DashboardDTO.NotificationItem> notifications = new ArrayList<>();
        for (SysNotification n : notificationList) {
            DashboardDTO.NotificationItem item = new DashboardDTO.NotificationItem();
            item.setId(n.getId());
            item.setType(n.getType());
            item.setTypeName(getNotificationTypeName(n.getType()));
            item.setTitle(n.getTitle());
            item.setContent(n.getContent());
            item.setBizType(n.getBizType());
            item.setBizId(n.getBizId());
            item.setIsRead(n.getIsRead());
            item.setCreateTime(n.getCreateTime() != null ? n.getCreateTime().format(NOTIF_DT_FORMATTER) : "");
            notifications.add(item);
        }
        return notifications;
    }

    private String getNotificationTypeName(String type) {
        if (type == null) return "";
        return switch (type) {
            case SysNotification.TYPE_NOTICE -> "公告";
            case SysNotification.TYPE_REMIND -> "提醒";
            case SysNotification.TYPE_NOTIFY -> "通知";
            default -> "通知";
        };
    }
}
