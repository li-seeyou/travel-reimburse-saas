package com.yuntu.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.BudgetDTO;
import com.yuntu.finance.entity.DeptBudget;
import com.yuntu.finance.mapper.DeptBudgetMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collections;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetService {

    private final DeptBudgetMapper deptBudgetMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private DefaultRedisScript<String> budgetDeductScript;

    /** 预算剩余 Redis key 前缀（与 common.RedisUtil 一致） */
    private static final String BUDGET_SURPLUS_KEY = "budget:surplus:";
    /** 预算剩余缓存 TTL：1 小时（同 RedisUtil.cacheBudgetSurplus） */
    private static final long BUDGET_TTL_SECONDS = 3600L;

    public Page<DeptBudget> getBudgetPage(Long tenantId, Long deptId, String month, Integer page, Integer size) {
        LambdaQueryWrapper<DeptBudget> wrapper = new LambdaQueryWrapper<>();
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(DeptBudget::getTenantId, safeTenantId);
        if (deptId != null) {
            wrapper.eq(DeptBudget::getDeptId, deptId);
        }
        // 默认查询当月预算
        if (month != null && !month.isBlank()) {
            wrapper.eq(DeptBudget::getBudgetMonth, month);
        } else {
            wrapper.eq(DeptBudget::getBudgetMonth, java.time.YearMonth.now().toString());
        }
        wrapper.orderByDesc(DeptBudget::getCreateTime);
        // 排除已逻辑删除部门的孤儿预算记录（部门删除后预算不再展示）
        wrapper.apply("EXISTS (SELECT 1 FROM sys_department d WHERE d.id = dept_budget.dept_id AND d.is_deleted = 0)");

        Page<DeptBudget> pageResult = new Page<>(page, size);
        Page<DeptBudget> result = deptBudgetMapper.selectPage(pageResult, wrapper);

        if (result.getRecords().isEmpty()) {
            return result;
        }

        // 批量补部门名称：一次性查 sys_department（与 tenant-user-service 同库）
        java.util.Set<Long> deptIds = new java.util.HashSet<>();
        for (DeptBudget budget : result.getRecords()) {
            if (budget.getDeptId() != null) {
                deptIds.add(budget.getDeptId());
            }
        }
        java.util.Map<Long, String> deptNameMap = new java.util.HashMap<>();
        if (!deptIds.isEmpty()) {
            try {
                String placeholders = String.join(",", Collections.nCopies(deptIds.size(), "?"));
                String sql = "SELECT id, dept_name FROM sys_department " +
                        "WHERE tenant_id = ? AND is_deleted = 0 AND id IN (" + placeholders + ")";
                Object[] params = new Object[deptIds.size() + 1];
                params[0] = safeTenantId;
                int i = 1;
                for (Long id : deptIds) params[i++] = id;
                jdbcTemplate.query(sql, rs -> {
                    deptNameMap.put(rs.getLong("id"), rs.getString("dept_name"));
                }, params);
            } catch (Exception e) {
                log.warn("批量查询部门名称失败: {}", e.getMessage());
            }
        }

        // 动态计算每条记录的已使用预算（当月已付款报销单金额之和）+ 补部门名
        for (DeptBudget budget : result.getRecords()) {
            budget.setDeptName(deptNameMap.getOrDefault(budget.getDeptId(), "部门" + budget.getDeptId()));
            try {
                BigDecimal usedAmount = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                        "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                        BigDecimal.class, safeTenantId, budget.getDeptId(), budget.getBudgetMonth());
                budget.setUsedAmount(usedAmount != null ? usedAmount : BigDecimal.ZERO);
                budget.setSurplusAmount(budget.getTotalAmount().subtract(budget.getUsedAmount()));
            } catch (Exception e) {
                log.warn("计算预算已使用金额失败: budgetId={}, {}", budget.getId(), e.getMessage());
                budget.setUsedAmount(BigDecimal.ZERO);
                budget.setSurplusAmount(budget.getTotalAmount());
            }
        }

        // 一次性批量查询各部门的当月已付款报销单数（避免 N+1）
        try {
            if (!deptIds.isEmpty()) {
                String placeholders = String.join(",", Collections.nCopies(deptIds.size(), "?"));
                String billCountSql = "SELECT dept_id, COUNT(*) AS cnt FROM expense_bill " +
                        "WHERE tenant_id = ? AND is_deleted = 0 AND status = 6 " +
                        "AND close_month = ? AND dept_id IN (" + placeholders + ") " +
                        "GROUP BY dept_id";
                java.util.List<Object> p = new java.util.ArrayList<>();
                p.add(safeTenantId);
                // 取第一条预算的月份作为查询月份（同一租户同月预算统计）
                String queryMonth = result.getRecords().get(0).getBudgetMonth();
                p.add(queryMonth);
                for (Long id : deptIds) p.add(id);
                java.util.Map<Long, Integer> billCountMap = new java.util.HashMap<>();
                jdbcTemplate.query(billCountSql, rs -> {
                    billCountMap.put(rs.getLong("dept_id"), rs.getInt("cnt"));
                }, p.toArray());
                for (DeptBudget budget : result.getRecords()) {
                    budget.setBillCount(billCountMap.getOrDefault(budget.getDeptId(), 0));
                }
            }
        } catch (Exception e) {
            log.warn("批量查询报销单数失败: {}", e.getMessage());
            for (DeptBudget budget : result.getRecords()) {
                budget.setBillCount(0);
            }
        }
        return result;
    }

    public BudgetDTO getBudgetUsage(Long deptId, String month) {
        LambdaQueryWrapper<DeptBudget> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeptBudget::getTenantId, LoginUserContext.getTenantId());
        wrapper.eq(DeptBudget::getDeptId, deptId);
        wrapper.eq(DeptBudget::getBudgetMonth, month);
        DeptBudget budget = deptBudgetMapper.selectOne(wrapper);
        if (budget == null) {
            throw new BusinessException("预算数据不存在");
        }
        BudgetDTO dto = new BudgetDTO();
        dto.setId(budget.getId());
        dto.setDeptId(budget.getDeptId());
        dto.setBudgetMonth(budget.getBudgetMonth());

        // 已使用预算 = 当前部门当月所有已付款(status=6)报销单的金额之和
        BigDecimal usedAmount = BigDecimal.ZERO;
        try {
            BigDecimal sum = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                    "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                    BigDecimal.class, LoginUserContext.getTenantId(), deptId, month);
            usedAmount = sum != null ? sum : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("查询已使用预算失败: deptId={}, month={}, {}", deptId, month, e.getMessage());
        }

        dto.setTotalAmount(budget.getTotalAmount());
        dto.setUsedAmount(usedAmount);
        dto.setSurplusAmount(budget.getTotalAmount().subtract(usedAmount));
        if (budget.getTotalAmount().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal useRate = usedAmount.divide(budget.getTotalAmount(), 4, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"));
            dto.setUseRate(useRate);
        }
        return dto;
    }

    public DeptBudget getDeptBudgetByDeptId(Long deptId, String month) {
        if (deptId == null) {
            throw new BusinessException("部门ID不能为空");
        }
        LambdaQueryWrapper<DeptBudget> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeptBudget::getTenantId, LoginUserContext.getTenantId());
        wrapper.eq(DeptBudget::getDeptId, deptId);
        wrapper.eq(DeptBudget::getBudgetMonth, month);
        DeptBudget budget = deptBudgetMapper.selectOne(wrapper);
        if (budget == null) {
            throw new BusinessException("当前部门尚未设置月度预算");
        }
        // 动态计算已使用预算（当月已付款报销单金额之和）
        try {
            BigDecimal usedAmount = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                    "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                    BigDecimal.class, LoginUserContext.getTenantId(), deptId, month);
            budget.setUsedAmount(usedAmount != null ? usedAmount : BigDecimal.ZERO);
            budget.setSurplusAmount(budget.getTotalAmount().subtract(budget.getUsedAmount()));
        } catch (Exception e) {
            log.warn("计算已使用预算失败: {}", e.getMessage());
        }
        return budget;
    }

    public void saveBudget(BudgetDTO dto) {
        // 禁止平台管理员和普通员工操作预算
        String roleKey = LoginUserContext.getRoleKey();
        if ("PLATFORM_ADMIN".equals(roleKey) || "EMPLOYEE".equals(roleKey)) {
            throw new BusinessException(403, "无权限操作预算");
        }
        Long safeTenantId = TenantSecurity.resolveTenantId(null);
        LambdaQueryWrapper<DeptBudget> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeptBudget::getTenantId, safeTenantId);
        wrapper.eq(DeptBudget::getDeptId, dto.getDeptId());
        wrapper.eq(DeptBudget::getBudgetMonth, dto.getBudgetMonth());
        DeptBudget budget = deptBudgetMapper.selectOne(wrapper);

        if (budget == null) {
            budget = new DeptBudget();
            BeanUtils.copyProperties(dto, budget);
            budget.setId(null);
            budget.setTenantId(safeTenantId);
            budget.setIsDeleted(0);
            budget.setUsedAmount(BigDecimal.ZERO);
            budget.setSurplusAmount(dto.getTotalAmount());
            deptBudgetMapper.insert(budget);
        } else {
            throw new BusinessException("该部门" + dto.getBudgetMonth() + "月已分配预算，请使用编辑功能修改");
        }
    }

    // ==================== P1-2 Lua 原子预算扣减 ====================

    /**
     * 原子扣减部门预算余额（基于 Redis Lua 脚本）。
     * <p>
     * 用于付款成功回调时同步扣减预算，确保并发付款不会超扣预算：
     * <pre>
     *   Lua 原子操作：GET surplus → 校验 surplus >= amount → SET surplus-amount
     *   一旦 Lua 成功，Redis 中的剩余预算即被原子扣减；DB 侧依赖后续 bill status=6 兜底
     * </pre>
     * <p>
     * 失败场景：
     * <ul>
     *   <li>余额不足（Lua 返回 -1）：返回 null，调用方记录告警但不阻断付款（已扣银行卡）</li>
     *   <li>Redis 异常：返回 null，业务降级（DB 动态计算仍能反映真实剩余）</li>
     * </ul>
     *
     * @param tenantId 租户 ID
     * @param deptId   部门 ID
     * @param month    预算月份（如 "2026-08"）
     * @param amount   扣减金额（必须 > 0）
     * @return 扣减后剩余余额；失败返回 null
     */
    public BigDecimal tryDeductBudget(Long tenantId, Long deptId, String month, BigDecimal amount) {
        if (tenantId == null || deptId == null || month == null || month.isBlank()
                || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("[预算扣减] 参数非法 | tenantId={} | deptId={} | month={} | amount={}",
                    tenantId, deptId, month, amount);
            return null;
        }

        String key = BUDGET_SURPLUS_KEY + tenantId + ":" + deptId + ":" + month;
        BigDecimal initSurplus = loadInitSurplusFromDB(tenantId, deptId, month);

        try {
            String result = stringRedisTemplate.execute(
                    budgetDeductScript,
                    Collections.singletonList(key),
                    amount.toPlainString(),
                    initSurplus.toPlainString(),
                    String.valueOf(BUDGET_TTL_SECONDS));
            if (result == null || "-1".equals(result) || "-2".equals(result)) {
                log.warn("[预算扣减] Lua 拒绝 | tenantId={} | deptId={} | month={} | amount={} | result={} | initSurplus={}",
                        tenantId, deptId, month, amount, result, initSurplus);
                return null;
            }
            log.info("[预算扣减] 成功 | tenantId={} | deptId={} | month={} | amount={} | remaining={}",
                    tenantId, deptId, month, amount, result);
            return new BigDecimal(result);
        } catch (Exception e) {
            log.warn("[预算扣减] Redis 异常，降级跳过 | key={} | error={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 回补预算余额（退款/取消场景）。
     * <p>
     * Lua 脚本只负责扣减；回补走简单的 Redis 增量操作，配合 DB 兜底。
     * 调用场景：付款失败回滚、报销单取消等。
     *
     * @return 回补后剩余余额；Redis 异常返回 null
     */
    public BigDecimal restoreBudget(Long tenantId, Long deptId, String month, BigDecimal amount) {
        if (tenantId == null || deptId == null || month == null || month.isBlank()
                || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        String key = BUDGET_SURPLUS_KEY + tenantId + ":" + deptId + ":" + month;
        try {
            String after = stringRedisTemplate.opsForValue().increment(key, amount.doubleValue()).toString();
            stringRedisTemplate.expire(key, BUDGET_TTL_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            log.info("[预算回补] 成功 | key={} | amount={} | after={}", key, amount, after);
            return new BigDecimal(after);
        } catch (Exception e) {
            log.warn("[预算回补] Redis 异常，跳过 | key={} | error={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 从 DB 计算预算初始剩余（Redis 缓存缺失时冷启动用）。
     * <p>
     * 口径与 {@link #getBudgetUsage} 一致：
     * <pre>剩余 = dept_budget.total_amount - SUM(expense_bill.total_amount WHERE status=6)</pre>
     */
    private BigDecimal loadInitSurplusFromDB(Long tenantId, Long deptId, String month) {
        DeptBudget budget = loadDeptBudget(tenantId, deptId, month);
        if (budget == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal usedAmount = sumPaidBills(tenantId, deptId, month);
        BigDecimal surplus = budget.getTotalAmount().subtract(usedAmount);
        return surplus.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : surplus;
    }

    private DeptBudget loadDeptBudget(Long tenantId, Long deptId, String month) {
        LambdaQueryWrapper<DeptBudget> w = new LambdaQueryWrapper<>();
        w.eq(DeptBudget::getTenantId, tenantId);
        w.eq(DeptBudget::getDeptId, deptId);
        w.eq(DeptBudget::getBudgetMonth, month);
        return deptBudgetMapper.selectOne(w);
    }

    private BigDecimal sumPaidBills(Long tenantId, Long deptId, String month) {
        try {
            BigDecimal sum = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(total_amount), 0) FROM expense_bill " +
                            "WHERE tenant_id = ? AND dept_id = ? AND close_month = ? AND status = 6 AND is_deleted = 0",
                    BigDecimal.class, tenantId, deptId, month);
            return sum != null ? sum : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("[预算扣减] 查询已使用预算失败 | tenantId={} | deptId={} | month={} | error={}",
                    tenantId, deptId, month, e.getMessage());
            return BigDecimal.ZERO;
        }
    }
}
