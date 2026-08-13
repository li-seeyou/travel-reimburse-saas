package com.yuntu.audit.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yuntu.audit.dto.DashboardDTO;
import com.yuntu.audit.entity.AuditRecord;
import com.yuntu.audit.mapper.AuditRecordMapper;
import com.yuntu.audit.mapper.SysNotificationMapper;
import com.yuntu.common.entity.SysNotification;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final RedisUtil redisUtil;
    private final AuditRecordMapper auditRecordMapper;
    private final SysNotificationMapper sysNotificationMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final DateTimeFormatter DT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter NOTIF_DT_FORMATTER = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    /**
     * 获取部门主管首页数据
     */
    public DashboardDTO getDeptManagerDashboard() {
        Long tenantId = LoginUserContext.getTenantId();
        Long auditEmpId = LoginUserContext.getEmpId();
        Long deptId = LoginUserContext.getDeptId();

        String cacheKey = "dashboard:deptMgr:" + tenantId + ":" + auditEmpId;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof DashboardDTO) return (DashboardDTO) cached;

        DashboardDTO dto = new DashboardDTO();

        // 1. 待我审批数量
        // 统计该审批人所有未完成审批的数量（auditResult 为 null 表示未处理）
        LambdaQueryWrapper<AuditRecord> unprocessedWrapper = new LambdaQueryWrapper<>();
        unprocessedWrapper.eq(AuditRecord::getTenantId, tenantId)
                          .eq(AuditRecord::getAuditEmpId, auditEmpId)
                          .isNull(AuditRecord::getAuditResult);
        long unprocessedCount = auditRecordMapper.selectCount(unprocessedWrapper);
        dto.setPendingApprovals((int) unprocessedCount);

        // 2. 团队成员数（该部门主管所在部门的在职员工人数）
        if (deptId != null) {
            try {
                Long count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_employee WHERE tenant_id = ? AND dept_id = ? AND status = 1 AND is_deleted = 0",
                        Long.class, tenantId, deptId);
                dto.setTeamMembers(count != null ? count.intValue() : 0);
            } catch (Exception e) {
                log.warn("查询团队成员数失败: {}", e.getMessage());
            }
        }

        // 3. 团队报销金额（当前部门当月所有已付款报销单的金额之和）
        if (deptId != null) {
            String currentMonth = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
            try {
                BigDecimal teamExpense = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                        "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                        BigDecimal.class, tenantId, deptId, currentMonth);
                dto.setTeamExpense(teamExpense != null ? teamExpense : BigDecimal.ZERO);
            } catch (Exception e) {
                log.warn("查询团队报销金额失败: {}", e.getMessage());
                dto.setTeamExpense(BigDecimal.ZERO);
            }
        } else {
            dto.setTeamExpense(BigDecimal.ZERO);
        }

        // 4. 预算使用率（当前部门的当月预算使用情况，已使用=所有已付款报销单金额）
        if (deptId != null) {
            String currentMonth = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
            try {
                BigDecimal deptBudgetAmount = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(total_amount, 0) FROM dept_budget WHERE tenant_id = ? AND dept_id = ? AND budget_month = ? AND is_deleted = 0",
                        BigDecimal.class, tenantId, deptId, currentMonth);
                // 已使用预算 = 当前部门当月所有已付款报销单的金额之和
                BigDecimal usedAmount = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                        "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                        BigDecimal.class, tenantId, deptId, currentMonth);
                dto.setBudgetTotal(deptBudgetAmount != null ? deptBudgetAmount : BigDecimal.ZERO);
                dto.setBudgetUsed(usedAmount != null ? usedAmount : BigDecimal.ZERO);
                if (deptBudgetAmount != null && deptBudgetAmount.compareTo(BigDecimal.ZERO) > 0 && usedAmount != null) {
                    BigDecimal usageRate = usedAmount.divide(deptBudgetAmount, 4, RoundingMode.HALF_UP)
                            .multiply(new BigDecimal("100"))
                            .setScale(2, RoundingMode.HALF_UP);
                    dto.setBudgetUsage(usageRate.intValue());
                } else {
                    dto.setBudgetUsage(0);
                }
            } catch (Exception e) {
                log.warn("查询部门预算使用率失败: {}", e.getMessage());
                dto.setBudgetTotal(BigDecimal.ZERO);
                dto.setBudgetUsed(BigDecimal.ZERO);
                dto.setBudgetUsage(0);
            }
        } else {
            dto.setBudgetTotal(BigDecimal.ZERO);
            dto.setBudgetUsed(BigDecimal.ZERO);
            dto.setBudgetUsage(0);
        }

        // 5. 待我审批列表 — 按类型分开
        dto.setTravelPendingList(queryPending(tenantId, auditEmpId, 2));
        dto.setExpensePendingList(queryPending(tenantId, auditEmpId, 1));

        // 6. 审批提醒 — 分开出差审批和报销审批
        List<DashboardDTO.TodoItem> todos = new ArrayList<>();
        // 出差审批待处理数
        LambdaQueryWrapper<AuditRecord> travelCountWrapper = new LambdaQueryWrapper<>();
        travelCountWrapper.eq(AuditRecord::getTenantId, tenantId)
                          .eq(AuditRecord::getAuditEmpId, auditEmpId)
                          .eq(AuditRecord::getBizType, 2)
                          .isNull(AuditRecord::getAuditResult);
        long travelCount = auditRecordMapper.selectCount(travelCountWrapper);
        if (travelCount > 0) {
            DashboardDTO.TodoItem todo = new DashboardDTO.TodoItem();
            todo.setId(1L);
            todo.setTitle("待审批出差申请");
            todo.setDescription("您有 " + travelCount + " 份出差申请待审批");
            todo.setType("warning");
            todo.setLink("/audit/travel?bizType=2");
            todos.add(todo);
        }
        // 报销审批待处理数
        LambdaQueryWrapper<AuditRecord> expenseCountWrapper = new LambdaQueryWrapper<>();
        expenseCountWrapper.eq(AuditRecord::getTenantId, tenantId)
                          .eq(AuditRecord::getAuditEmpId, auditEmpId)
                          .eq(AuditRecord::getBizType, 1)
                          .isNull(AuditRecord::getAuditResult);
        long expenseCount = auditRecordMapper.selectCount(expenseCountWrapper);
        if (expenseCount > 0) {
            DashboardDTO.TodoItem todo = new DashboardDTO.TodoItem();
            todo.setId(2L);
            todo.setTitle("待审批报销单");
            todo.setDescription("您有 " + expenseCount + " 份报销单待审批");
            todo.setType("warning");
            todo.setLink("/audit/expense?bizType=1");
            todos.add(todo);
        }
        dto.setApprovalTodos(todos);

        // 7. 系统通知/公告（按当前员工 empId 隔离）
        dto.setNotifications(queryNotifications(tenantId, auditEmpId));

        redisUtil.set(cacheKey, dto, 2, java.util.concurrent.TimeUnit.MINUTES);
        return dto;
    }

    private List<DashboardDTO.NotificationItem> queryNotifications(Long tenantId, Long empId) {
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

    private List<DashboardDTO.PendingApproval> queryPending(Long tenantId, Long auditEmpId, Integer bizType) {
        LambdaQueryWrapper<AuditRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AuditRecord::getTenantId, tenantId)
                .eq(AuditRecord::getAuditEmpId, auditEmpId)
                .eq(AuditRecord::getBizType, bizType)
                .isNull(AuditRecord::getAuditResult)
                .orderByDesc(AuditRecord::getCreateTime)
                .last("LIMIT 5");
        return auditRecordMapper.selectList(wrapper).stream().map(r -> {
            DashboardDTO.PendingApproval pa = new DashboardDTO.PendingApproval();
            pa.setId(r.getId());
            pa.setBillId(r.getBillId());
            pa.setBillNo(r.getBillNo());
            pa.setEmpName(r.getEmpName());
            pa.setTotalAmount(r.getTotalAmount() != null ? r.getTotalAmount() : BigDecimal.ZERO);
            pa.setSubmitTime(r.getCreateTime() != null ? r.getCreateTime().format(DT_FORMATTER) : "");
            return pa;
        }).toList();
    }
}
