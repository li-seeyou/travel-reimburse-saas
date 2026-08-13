package com.yuntu.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yuntu.common.enums.BillStatusEnum;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.PendingPaymentDTO;
import com.yuntu.finance.dto.MonthClosingRequestDTO;
import com.yuntu.finance.dto.MonthClosingStatusDTO;
import com.yuntu.finance.dto.FinanceConfigDTO;
import com.yuntu.finance.entity.MonthClosing;
import com.yuntu.finance.mapper.MonthClosingMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 月度关账核心服务
 * <p>
 * 职责：
 * - Cache-Aside 模式管理关账状态（Redis 缓存 + DB 持久化）
 * - 业务校验：检查月份是否已关账
 * - 关账/解账操作
 * - 待付款单据检查
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonthClosingService {

    // 关账状态缓存 TTL
    private static final Duration CLOSING_CACHE_TTL = Duration.ofHours(24);

    // 关账状态 Redis Key 前缀
    private static final String CLOSING_STATUS_KEY_PREFIX = "finance:closing:status:";

    // 待付款单据查询 SQL（关账前检查用）
    private static final String PENDING_PAYMENT_SQL =
            "SELECT b.id AS bill_id, b.bill_no, e.emp_name, d.dept_name, " +
            "       b.total_amount, b.status, b.create_time " +
            "FROM expense_bill b " +
            "LEFT JOIN sys_employee e ON e.tenant_id = b.tenant_id AND e.id = b.emp_id AND e.is_deleted = 0 " +
            "LEFT JOIN sys_department d ON d.tenant_id = b.tenant_id AND d.id = b.dept_id " +
            "WHERE b.tenant_id = ? AND b.close_month = ? " +
            "  AND b.status = 3 AND b.is_deleted = 0 " + // PENDING_PAYMENT = 3
            "ORDER BY b.create_time DESC";

    // 关账后状态查询 SQL（用于返回关账信息）
    private static final String CLOSED_INFO_SQL =
            "SELECT b.emp_name AS closed_by_name, b.closed_at, b.closed_remark, " +
            "       r.emp_name AS reopened_by_name, r.reopened_at, r.reopen_remark " +
            "FROM month_closing b " +
            "LEFT JOIN sys_employee r ON r.tenant_id = b.tenant_id AND r.id = b.reopen_by AND r.is_deleted = 0 " +
            "WHERE b.tenant_id = ? AND b.close_month = ? AND b.is_deleted = 0";

    private final MonthClosingMapper monthClosingMapper;
    private final FinanceConfigService financeConfigService;
    private final JdbcTemplate jdbcTemplate;
    private final RedisTemplate<String, Object> redisTemplate;
    private final com.yuntu.common.utils.DistributedLock distributedLock;

    // ======================== 核心校验 ========================

    /**
     * 检查指定月份是否可以操作（提交/修改/撤回/审批）
     *
     * @throws BusinessException 已关账且不允许后续操作时抛出异常
     */
    public void checkCanOperate(Long tenantId, String closeMonth) {
        MonthClosing closing = getClosingStatus(tenantId, closeMonth);
        if (closing == null || !closing.isClosed()) {
            return; // 未关账，允许操作
        }

        // 已关账
        FinanceConfigDTO config = financeConfigService.getConfig(tenantId);
        if (config.getAllowPostSubmit() != null && config.getAllowPostSubmit() == 1) {
            return; // 配置允许关账后提交
        }

        throw new BusinessException(
                "该月份（" + closeMonth + "）已关账，不允许操作，如需操作请联系财务解账");
    }

    /**
     * 检查指定月份是否已关账（只返回布尔值，不抛异常）
     */
    public boolean isMonthClosed(Long tenantId, String closeMonth) {
        MonthClosing closing = getClosingStatus(tenantId, closeMonth);
        return closing != null && closing.isClosed();
    }

    // ======================== 状态查询（Cache-Aside） ========================

    /**
     * 获取关账状态（Cache-Aside 模式）
     */
    public MonthClosing getClosingStatus(Long tenantId, String closeMonth) {
        String cacheKey = buildCacheKey(tenantId, closeMonth);

        // 1. 先读 Redis
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached instanceof MonthClosing closing) {
                return closing;
            }
        } catch (Exception e) {
            log.warn("读取关账状态缓存失败: tenantId={}, month={}, {}", tenantId, closeMonth, e.getMessage());
        }

        // 2. Redis miss，读 DB
        MonthClosing closing = selectByTenantAndMonth(tenantId, closeMonth);
        if (closing != null) {
            cacheClosingStatus(closing);
        } else {
            // 未关账也缓存一个空状态，避免频繁查 DB
            MonthClosing empty = new MonthClosing();
            empty.setTenantId(tenantId);
            empty.setCloseMonth(closeMonth);
            empty.setIsClosed(0);
            cacheClosingStatus(empty);
        }
        return closing;
    }

    // ======================== 关账操作 ========================

    /**
     * 手动关账（企业管理员/财务可操作）
     */
    @Transactional
    public void closeMonth(MonthClosingRequestDTO request) {
        Long tenantId = LoginUserContext.getTenantId();
        String closeMonth = request.getCloseMonth();
        // 分布式锁：防止两个管理员同时关账同一月份
        distributedLock.execute(
                com.yuntu.common.utils.DistributedLock.buildKey("closing", String.valueOf(tenantId), closeMonth),
                () -> doCloseMonth(tenantId, request.getCloseMonth(), request.getRemark())
        );
    }

    private void doCloseMonth(Long tenantId, String closeMonth, String remark) {

        validateCloseMonth(closeMonth);
        checkPendingPayments(tenantId, closeMonth);

        MonthClosing closing = monthClosingMapper.selectOne(
                new LambdaQueryWrapper<MonthClosing>()
                        .eq(MonthClosing::getTenantId, tenantId)
                        .eq(MonthClosing::getCloseMonth, closeMonth)
                        .eq(MonthClosing::getIsDeleted, 0)
        );

        int currentVersion = (closing != null && closing.getVersion() != null) ? closing.getVersion() : 0;

        // 乐观锁 + 幂等：仅当 is_closed = 0 时才更新
        LambdaUpdateWrapper<MonthClosing> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonthClosing::getTenantId, tenantId)
                .eq(MonthClosing::getCloseMonth, closeMonth)
                .eq(MonthClosing::getIsClosed, 0)
                .set(MonthClosing::getIsClosed, 1)
                .set(MonthClosing::getClosedBy, LoginUserContext.getEmpId())
                .set(MonthClosing::getClosedAt, LocalDateTime.now())
                .set(MonthClosing::getClosedRemark, remark)
                .set(MonthClosing::getVersion, currentVersion + 1)
                .set(MonthClosing::getUpdateTime, LocalDateTime.now());

        int rows;
        if (closing == null) {
            // 首次关账：插入新记录
            MonthClosing newClosing = new MonthClosing();
            newClosing.setTenantId(tenantId);
            newClosing.setCloseMonth(closeMonth);
            newClosing.setIsClosed(1);
            newClosing.setClosedBy(LoginUserContext.getEmpId());
            newClosing.setClosedAt(LocalDateTime.now());
            newClosing.setClosedRemark(remark);
            newClosing.setVersion(1);
            newClosing.setIsDeleted(0);
            rows = monthClosingMapper.insert(newClosing);
        } else {
            rows = monthClosingMapper.update(null, wrapper);
        }

        if (rows == 0) {
            throw new BusinessException("关账失败，该月份可能已关账，请刷新后重试");
        }

        // 更新 Redis 缓存
        MonthClosing updated = new MonthClosing();
        updated.setTenantId(tenantId);
        updated.setCloseMonth(closeMonth);
        updated.setIsClosed(1);
        updated.setClosedBy(LoginUserContext.getEmpId());
        updated.setClosedAt(LocalDateTime.now());
        updated.setClosedRemark(remark);
        cacheClosingStatus(updated);

        log.info("租户[{}]月份[{}]关账成功, operator={}", tenantId, closeMonth, LoginUserContext.getEmpId());
    }

    // ======================== 解账操作 ========================

    /**
     * 解账（需要填原因，且有解账宽限期限制）
     */
    @Transactional
    public void reopenMonth(MonthClosingRequestDTO request) {
        Long tenantId = LoginUserContext.getTenantId();
        String closeMonth = request.getCloseMonth();
        // 分布式锁：防止并发解账导致状态混乱
        distributedLock.execute(
                com.yuntu.common.utils.DistributedLock.buildKey("closing", String.valueOf(tenantId), closeMonth),
                () -> doReopenMonth(tenantId, request.getCloseMonth(), request.getRemark())
        );
    }

    private void doReopenMonth(Long tenantId, String closeMonth, String remark) {

        validateCloseMonth(closeMonth);

        MonthClosing closing = selectByTenantAndMonth(tenantId, closeMonth);
        if (closing == null) {
            throw new BusinessException("该月份未关账，无需解账");
        }
        if (!closing.isClosed()) {
            throw new BusinessException("该月份未关账，无需解账");
        }

        // 检查是否在解账宽限期内
        FinanceConfigDTO config = financeConfigService.getConfig(tenantId);
        if (config.getAllowReopen() != null && config.getAllowReopen() == 1) {
            // 配置允许解账，但检查宽限期
            if (config.getAllowReopenDays() != null && config.getAllowReopenDays() > 0) {
                LocalDateTime reopenDeadline = closing.getClosedAt()
                        .plusDays(config.getAllowReopenDays());
                if (LocalDateTime.now().isAfter(reopenDeadline)) {
                    throw new BusinessException(
                            "解账宽限期已过（关账时间：" + closing.getClosedAt() + "，" +
                            "宽限期：" + config.getAllowReopenDays() + "天）");
                }
            }
        } else {
            throw new BusinessException("该租户未配置允许解账，如需解账请联系平台管理员");
        }

        // 执行解账
        LambdaUpdateWrapper<MonthClosing> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(MonthClosing::getTenantId, tenantId)
                .eq(MonthClosing::getCloseMonth, closeMonth)
                .eq(MonthClosing::getIsClosed, 1)
                .set(MonthClosing::getIsClosed, 0)
                .set(MonthClosing::getReopenBy, LoginUserContext.getEmpId())
                .set(MonthClosing::getReopenedAt, LocalDateTime.now())
                .set(MonthClosing::getReopenRemark, remark)
                .set(MonthClosing::getUpdateTime, LocalDateTime.now());

        int rows = monthClosingMapper.update(null, wrapper);
        if (rows == 0) {
            throw new BusinessException("解账失败，请重试");
        }

        // 清除 Redis 缓存（下次读取会重新查询 DB）
        String cacheKey = buildCacheKey(tenantId, closeMonth);
        try {
            redisTemplate.delete(cacheKey);
        } catch (Exception e) {
            log.warn("删除关账状态缓存失败: {}", cacheKey, e);
        }

        log.info("租户[{}]月份[{}]解账成功, operator={}, reason={}",
                tenantId, closeMonth, LoginUserContext.getEmpId(), remark);
    }

    // ======================== 关账列表查询 ========================

    /**
     * 获取月度关账状态列表
     */
    public List<MonthClosingStatusDTO> getClosingList(Long tenantId, String startMonth, String endMonth) {
        List<MonthClosing> closings;
        if (startMonth != null && endMonth != null) {
            closings = monthClosingMapper.selectList(
                    new LambdaQueryWrapper<MonthClosing>()
                            .eq(MonthClosing::getTenantId, tenantId)
                            .eq(MonthClosing::getIsDeleted, 0)
                            .ge(MonthClosing::getCloseMonth, startMonth)
                            .le(MonthClosing::getCloseMonth, endMonth)
                            .orderByDesc(MonthClosing::getCloseMonth)
            );
        } else {
            closings = monthClosingMapper.selectList(
                    new LambdaQueryWrapper<MonthClosing>()
                            .eq(MonthClosing::getTenantId, tenantId)
                            .eq(MonthClosing::getIsDeleted, 0)
                            .orderByDesc(MonthClosing::getCloseMonth)
            );
        }

        return closings.stream().map(this::toStatusDTO).collect(Collectors.toList());
    }

    /**
     * 获取指定月份的关账状态详情
     */
    public MonthClosingStatusDTO getClosingDetail(Long tenantId, String closeMonth) {
        MonthClosing closing = getClosingStatus(tenantId, closeMonth);
        if (closing == null) {
            MonthClosingStatusDTO dto = new MonthClosingStatusDTO();
            dto.setTenantId(tenantId);
            dto.setCloseMonth(closeMonth);
            dto.setIsClosed(false);
            return dto;
        }
        return toStatusDTO(closing);
    }

    // ======================== 关账前检查 ========================

    /**
     * 关账前检查是否有待付款单据
     *
     * @return 待付款单据信息 DTO
     * @throws BusinessException 有待付款单据时抛出异常
     */
    public PendingPaymentDTO checkPendingPayments(Long tenantId, String closeMonth) {
        List<PendingPaymentDTO.PendingBillDTO> bills;
        try {
            List<java.util.Map<String, Object>> rows = jdbcTemplate.queryForList(PENDING_PAYMENT_SQL, tenantId, closeMonth);
            bills = rows.stream().map(row -> {
                PendingPaymentDTO.PendingBillDTO bill = new PendingPaymentDTO.PendingBillDTO();
                bill.setBillId((Long) row.get("bill_id"));
                bill.setBillNo((String) row.get("bill_no"));
                bill.setEmpName((String) row.get("emp_name"));
                bill.setDeptName((String) row.get("dept_name"));
                BigDecimal amount = (BigDecimal) row.get("total_amount");
                bill.setTotalAmount(amount != null ? amount : BigDecimal.ZERO);
                bill.setStatusName(BillStatusEnum.PENDING_PAYMENT.getDesc());
                bill.setCreateTime(String.valueOf(row.get("create_time")));
                return bill;
            }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("查询待付款单据失败: tenantId={}, month={}, {}", tenantId, closeMonth, e.getMessage());
            bills = Collections.emptyList();
        }

        PendingPaymentDTO dto = new PendingPaymentDTO();
        dto.setCloseMonth(closeMonth);
        dto.setTotalCount(bills.size());
        dto.setTotalAmount(bills.stream().map(PendingPaymentDTO.PendingBillDTO::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        dto.setBills(bills);

        if (bills.size() > 0) {
            throw new BusinessException("该月份存在 " + bills.size() + " 条待付款单据，请处理后再关账");
        }

        return dto;
    }

    // ======================== 定时任务用方法 ========================

    /**
     * 执行自动关账（定时任务调用）
     */
    @Transactional
    public void autoCloseMonth(Long tenantId, String closeMonth) {
        MonthClosing existing = selectByTenantAndMonth(tenantId, closeMonth);
        if (existing != null && existing.isClosed()) {
            log.info("租户[{}]月份[{}]已关账，跳过", tenantId, closeMonth);
            return; // 幂等：已关账直接跳过
        }

        checkPendingPayments(tenantId, closeMonth);

        MonthClosing newClosing = new MonthClosing();
        newClosing.setTenantId(tenantId);
        newClosing.setCloseMonth(closeMonth);
        newClosing.setIsClosed(1);
        newClosing.setClosedBy(0L); // 系统自动关账，无操作人
        newClosing.setClosedAt(LocalDateTime.now());
        newClosing.setClosedRemark("系统自动关账");
        newClosing.setVersion(1);
        newClosing.setIsDeleted(0);

        int rows = existing == null
                ? monthClosingMapper.insert(newClosing)
                : monthClosingMapper.updateById(newClosing);

        log.info("租户[{}]月份[{}]自动关账{}, rows={}", tenantId, closeMonth, rows > 0 ? "成功" : "失败", rows);

        // 更新 Redis 缓存
        MonthClosing updated = new MonthClosing();
        updated.setTenantId(tenantId);
        updated.setCloseMonth(closeMonth);
        updated.setIsClosed(1);
        cacheClosingStatus(updated);
    }

    // ======================== 私有方法 ========================

    private MonthClosing selectByTenantAndMonth(Long tenantId, String closeMonth) {
        return monthClosingMapper.selectOne(
                new LambdaQueryWrapper<MonthClosing>()
                        .eq(MonthClosing::getTenantId, tenantId)
                        .eq(MonthClosing::getCloseMonth, closeMonth)
                        .eq(MonthClosing::getIsDeleted, 0)
        );
    }

    private void cacheClosingStatus(MonthClosing closing) {
        try {
            String key = buildCacheKey(closing.getTenantId(), closing.getCloseMonth());
            redisTemplate.opsForValue().set(key, closing, CLOSING_CACHE_TTL);
        } catch (Exception e) {
            log.warn("写入关账状态缓存失败: tenantId={}, month={}, {}",
                    closing.getTenantId(), closing.getCloseMonth(), e.getMessage());
        }
    }

    private String buildCacheKey(Long tenantId, String closeMonth) {
        return CLOSING_STATUS_KEY_PREFIX + tenantId + ":" + closeMonth;
    }

    private void validateCloseMonth(String closeMonth) {
        if (closeMonth == null || !closeMonth.matches("^\\d{4}-(0[1-9]|1[0-2])$")) {
            throw new BusinessException("关账月份格式不正确，应为 yyyy-MM");
        }
    }

    private MonthClosingStatusDTO toStatusDTO(MonthClosing closing) {
        MonthClosingStatusDTO dto = new MonthClosingStatusDTO();
        dto.setTenantId(closing.getTenantId());
        dto.setCloseMonth(closing.getCloseMonth());
        dto.setIsClosed(closing.isClosed());
        dto.setClosedAt(closing.getClosedAt() != null ? closing.getClosedAt().toString() : null);
        dto.setClosedRemark(closing.getClosedRemark());

        // 查询关账人/解账人姓名
        try {
            String sql = "SELECT e.emp_name FROM sys_employee e " +
                    "WHERE e.tenant_id = ? AND e.id = ? AND e.is_deleted = 0 LIMIT 1";
            if (closing.getClosedBy() != null) {
                String closedName = jdbcTemplate.queryForObject(sql, String.class, closing.getTenantId(), closing.getClosedBy());
                dto.setClosedByName(closedName);
            }
            if (closing.getReopenBy() != null) {
                String reopenedName = jdbcTemplate.queryForObject(sql, String.class, closing.getTenantId(), closing.getReopenBy());
                dto.setReopenedByName(reopenedName);
            }
        } catch (Exception e) {
            log.debug("查询操作人姓名失败: {}", e.getMessage());
        }

        dto.setReopenedAt(closing.getReopenedAt() != null ? closing.getReopenedAt().toString() : null);
        dto.setReopenRemark(closing.getReopenRemark());

        // 查询当月待付款数量
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM expense_bill " +
                            "WHERE tenant_id = ? AND close_month = ? AND status = 3 AND is_deleted = 0",
                    Integer.class, closing.getTenantId(), closing.getCloseMonth());
            dto.setPendingPaymentCount(count != null ? count : 0);
        } catch (Exception e) {
            dto.setPendingPaymentCount(0);
        }

        return dto;
    }
}
