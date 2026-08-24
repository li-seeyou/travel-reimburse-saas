package com.yuntu.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yuntu.common.enums.BillStatusEnum;
import com.yuntu.common.enums.OperationType;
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
 * - 业务校验：检查月份是否已关账（按操作类型差异化：SUBMIT 拦截 / APPROVE&PAY 允许）
 * - 关账/解账操作
 * - 关账前硬约束：必须所有单据完成审批/付款才能关账
 * - 待付款单据检查（保留旧接口兼容）
 *
 * <p>2026-08-17 业务侧确认的语义：
 * <ul>
 *   <li>关账 = 冻结入口（不允许再新增提交），而不是"冻结所有操作"</li>
 *   <li>关账动作由财务人员手动点击，xxl-job 仅发提醒通知，不再自动关账</li>
 *   <li>关账硬约束：所有报销单的提交/审批/付款必须完成才能关账</li>
 *   <li>关账后：
 *     <ul>
 *       <li>SUBMIT（提交新单）默认拒绝，受 allow_post_submit=1 放行</li>
 *       <li>APPROVE（审批/转审）允许继续，避免存量单卡死</li>
 *       <li>PAY（付款/重试）允许继续，避免存量单卡死</li>
 *       <li>解账走 allow_reopen + allow_reopen_days 双重控制</li>
 *     </ul>
 *   </li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonthClosingService {

    private static final Duration CLOSING_CACHE_TTL = Duration.ofHours(24);
    private static final String CLOSING_STATUS_KEY_PREFIX = "finance:closing:status:";

    /**
     * 关账前统计 SQL：一次性返回当前月份所有"未完成"状态的分类数量
     * <p>
     * 状态枚举（expense_bill.status）：
     *   0 = 待提交 DRAFT
     *   1 = 一级审批中 LEVEL1_APPROVAL
     *   2 = 二级审批中 LEVEL2_APPROVAL（小额免审不会进入此状态）
     *   3 = 待付款 PENDING_PAYMENT
     *   4 = 付款失败 PAY_FAILED（待重试）
     *   5 = 付款中 PROCESSING
     *   6 = 已付款 PAID（终态）
     *   7 = 已驳回 REJECTED（终态）
     */
    private static final String PENDING_STATISTICS_SQL =
            "SELECT " +
            "  SUM(CASE WHEN status = 0 THEN 1 ELSE 0 END) AS pending_submit, " +
            "  SUM(CASE WHEN status = 1 OR status = 2 THEN 1 ELSE 0 END) AS pending_audit, " +
            "  SUM(CASE WHEN status = 3 THEN 1 ELSE 0 END) AS pending_payment, " +
            "  SUM(CASE WHEN status = 4 THEN 1 ELSE 0 END) AS failed " +
            "FROM expense_bill " +
            "WHERE tenant_id = ? AND close_month = ? AND is_deleted = 0";

    /**
     * 关账前检查 SQL：保留旧逻辑，给 pending-payment 接口继续返回明细列表
     */
    private static final String PENDING_PAYMENT_SQL =
            "SELECT b.id AS bill_id, b.bill_no, e.emp_name, d.dept_name, " +
            "       b.total_amount, b.status, b.create_time " +
            "FROM expense_bill b " +
            "LEFT JOIN sys_employee e ON e.tenant_id = b.tenant_id AND e.id = b.emp_id AND e.is_deleted = 0 " +
            "LEFT JOIN sys_department d ON d.tenant_id = b.tenant_id AND d.id = b.dept_id " +
            "WHERE b.tenant_id = ? AND b.close_month = ? " +
            "  AND b.status = 3 AND b.is_deleted = 0 " +
            "ORDER BY b.create_time DESC";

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
     * 检查指定月份是否可以执行指定类型的操作（2026-08-17 新增：操作类型化）
     * <p>
     * 调用方传入业务操作类型（SUBMIT/APPROVE/PAY），本方法：
     * <ol>
     *   <li>未关账 → 一律允许</li>
     *   <li>已关账 + SUBMIT → 检查 allow_post_submit 配置：
     *       <ul><li>1：允许（兼容历史数据）</li><li>0：拒绝（推荐默认值）</li></ul>
     *   </li>
     *   <li>已关账 + APPROVE 或 PAY → 一律允许（继续处理存量单，避免卡死）</li>
     * </ol>
     *
     * @throws BusinessException 关账后不允许此操作时抛出
     */
    public void checkCanOperate(Long tenantId, String closeMonth, OperationType operationType) {
        MonthClosing closing = getClosingStatus(tenantId, closeMonth);
        if (closing == null || !closing.isClosed()) {
            return; // 未关账，允许操作
        }

        // 已关账：按 operationType 差异化判断
        if (operationType == null) {
            operationType = OperationType.SUBMIT; // 默认按严格拦截处理
        }

        switch (operationType) {
            case SUBMIT:
                // 新增提交：按财务配置 allow_post_submit 控制
                FinanceConfigDTO config = financeConfigService.getConfig(tenantId);
                if (config.getAllowPostSubmit() != null && config.getAllowPostSubmit() == 1) {
                    log.debug("租户[{}]允许关账后提交, month={}", tenantId, closeMonth);
                    return;
                }
                throw new BusinessException(
                        "该月份（" + closeMonth + "）已关账，不允许提交新单据。如需操作请联系财务解账。");

            case APPROVE:
            case PAY:
                // 审批/付款：即使已关账也允许，保证存量单能走完流程
                log.debug("租户[{}]月份[{}]已关账, 但放行操作类型: {}", tenantId, closeMonth, operationType);
                return;

            default:
                throw new BusinessException("不支持的操作类型: " + operationType);
        }
    }

    /**
     * 兼容旧调用方的方法（不带 operationType，默认按 SUBMIT 拦截）
     * <p>已被 {@link #checkCanOperate(Long, String, OperationType)} 替代，
     * 保留此重载避免破坏已有 Feign 调用，等待业务侧平滑迁移后下线。
     */
    @Deprecated
    public void checkCanOperate(Long tenantId, String closeMonth) {
        checkCanOperate(tenantId, closeMonth, OperationType.SUBMIT);
    }

    /**
     * 检查指定月份是否已关账（只返回布尔值，不抛异常）
     */
    public boolean isMonthClosed(Long tenantId, String closeMonth) {
        MonthClosing closing = getClosingStatus(tenantId, closeMonth);
        return closing != null && closing.isClosed();
    }

    // ======================== 状态查询（Cache-Aside） ========================

    public MonthClosing getClosingStatus(Long tenantId, String closeMonth) {
        String cacheKey = buildCacheKey(tenantId, closeMonth);

        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached instanceof MonthClosing closing) {
                return closing;
            }
        } catch (Exception e) {
            log.warn("读取关账状态缓存失败: tenantId={}, month={}, {}", tenantId, closeMonth, e.getMessage());
        }

        MonthClosing closing = selectByTenantAndMonth(tenantId, closeMonth);
        if (closing != null) {
            cacheClosingStatus(closing);
        } else {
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
     * 手动关账（仅财务人员可操作）
     * <p>
     * 校验流程：
     * <ol>
     *   <li>分布式锁防并发</li>
     *   <li>关账硬约束：当月所有报销单必须不在 SUBMIT/AUDIT/PAY_FAILED 状态</li>
     *   <li>PENDING_PAYMENT 状态：允许有未付款单，但必须计入统计并提示；按业务侧要求，硬约束：不允许！</li>
     *   <li>幂等更新或首次插入</li>
     * </ol>
     */
    @Transactional
    public void closeMonth(MonthClosingRequestDTO request) {
        Long tenantId = LoginUserContext.getTenantId();
        String closeMonth = request.getCloseMonth();
        distributedLock.execute(
                com.yuntu.common.utils.DistributedLock.buildKey("closing", String.valueOf(tenantId), closeMonth),
                () -> doCloseMonth(tenantId, closeMonth, request.getRemark())
        );
    }

    private void doCloseMonth(Long tenantId, String closeMonth, String remark) {

        validateCloseMonth(closeMonth);

        // 硬约束：先统计所有未完成状态的报销单
        PendingStatisticsBO stats = queryPendingStatistics(tenantId, closeMonth);

        if (stats.totalPending > 0) {
            StringBuilder detail = new StringBuilder("该月份仍有 ");
            detail.append(stats.totalPending).append(" 张单据未处理完毕，无法关账：");
            if (stats.pendingSubmit > 0) {
                detail.append("待提交 ").append(stats.pendingSubmit).append(" 张；");
            }
            if (stats.pendingAudit > 0) {
                detail.append("待审批 ").append(stats.pendingAudit).append(" 张；");
            }
            if (stats.pendingPayment > 0) {
                detail.append("待付款 ").append(stats.pendingPayment).append(" 张；");
            }
            if (stats.failed > 0) {
                detail.append("付款失败待重试 ").append(stats.failed).append(" 张；");
            }
            detail.append("请处理完后再关账。");
            throw new BusinessException(detail.toString());
        }

        MonthClosing closing = monthClosingMapper.selectOne(
                new LambdaQueryWrapper<MonthClosing>()
                        .eq(MonthClosing::getTenantId, tenantId)
                        .eq(MonthClosing::getCloseMonth, closeMonth)
                        .eq(MonthClosing::getIsDeleted, 0)
        );

        int currentVersion = (closing != null && closing.getVersion() != null) ? closing.getVersion() : 0;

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

    @Transactional
    public void reopenMonth(MonthClosingRequestDTO request) {
        Long tenantId = LoginUserContext.getTenantId();
        String closeMonth = request.getCloseMonth();
        distributedLock.execute(
                com.yuntu.common.utils.DistributedLock.buildKey("closing", String.valueOf(tenantId), closeMonth),
                () -> doReopenMonth(tenantId, closeMonth, request.getRemark())
        );
    }

    private void doReopenMonth(Long tenantId, String closeMonth, String remark) {

        validateCloseMonth(closeMonth);

        MonthClosing closing = selectByTenantAndMonth(tenantId, closeMonth);
        if (closing == null || !closing.isClosed()) {
            throw new BusinessException("该月份未关账，无需解账");
        }

        FinanceConfigDTO config = financeConfigService.getConfig(tenantId);
        if (config.getAllowReopen() != null && config.getAllowReopen() == 1) {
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

    public MonthClosingStatusDTO getClosingDetail(Long tenantId, String closeMonth) {
        MonthClosing closing = getClosingStatus(tenantId, closeMonth);
        if (closing == null) {
            MonthClosingStatusDTO dto = new MonthClosingStatusDTO();
            dto.setTenantId(tenantId);
            dto.setCloseMonth(closeMonth);
            dto.setIsClosed(false);
            fillPendingStatistics(dto, tenantId, closeMonth);
            return dto;
        }
        return toStatusDTO(closing);
    }

    /**
     * 财务人员发起关账前的"实况查询"接口
     * <p>
     * 单独拆出来方便前端轮询或主动调用。
     * 用于在点"立即关账"按钮之前再确认一次，避免硬约束弹出错误提示体验差。
     */
    public PendingStatisticsBO queryPendingStatisticsBO(Long tenantId, String closeMonth) {
        return queryPendingStatistics(tenantId, closeMonth);
    }

    // ======================== 关账前检查（保留旧接口） ========================

    /**
     * 保留旧版 pending-payment 接口，仍返回 PENDING_PAYMENT 单据明细
     * <p>
     * 业务侧 / 关账前统计接口仍然可能使用，新版建议改用 queryPendingStatisticsBO()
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

    // ======================== 私有方法 ========================

    /**
     * 查询关账前统计：返回各类未完成状态的数量
     */
    private PendingStatisticsBO queryPendingStatistics(Long tenantId, String closeMonth) {
        PendingStatisticsBO bo = new PendingStatisticsBO();
        bo.pendingSubmit = 0;
        bo.pendingAudit = 0;
        bo.pendingPayment = 0;
        bo.failed = 0;

        try {
            java.util.Map<String, Object> row = jdbcTemplate.queryForMap(PENDING_STATISTICS_SQL, tenantId, closeMonth);
            Object ps = row.get("pending_submit");
            Object pa = row.get("pending_audit");
            Object pp = row.get("pending_payment");
            Object fc = row.get("failed");
            bo.pendingSubmit = ps == null ? 0 : ((Number) ps).intValue();
            bo.pendingAudit = pa == null ? 0 : ((Number) pa).intValue();
            bo.pendingPayment = pp == null ? 0 : ((Number) pp).intValue();
            bo.failed = fc == null ? 0 : ((Number) fc).intValue();
            bo.totalPending = bo.pendingSubmit + bo.pendingAudit + bo.pendingPayment + bo.failed;
        } catch (Exception e) {
            log.warn("查询关账前统计失败: tenantId={}, month={}, {}", tenantId, closeMonth, e.getMessage());
        }
        return bo;
    }

    /**
     * 把关账前统计填入 DTO（用于前端展示"是否可关账"）
     */
    private void fillPendingStatistics(MonthClosingStatusDTO dto, Long tenantId, String closeMonth) {
        PendingStatisticsBO bo = queryPendingStatistics(tenantId, closeMonth);
        dto.setPendingSubmitCount(bo.pendingSubmit);
        dto.setPendingAuditCount(bo.pendingAudit);
        dto.setPendingPaymentCount2(bo.pendingPayment);
        dto.setFailedCount(bo.failed);
        dto.setTotalPending(bo.totalPending);
        dto.setCloseable(bo.totalPending == 0);
    }

    /**
     * 关账前统计 BO（不可序列化，仅服务内部使用）
     */
    public static class PendingStatisticsBO {
        public int pendingSubmit;
        public int pendingAudit;
        public int pendingPayment;
        public int failed;
        public int totalPending;
    }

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

        // 关账后/未关账都填充待办统计
        fillPendingStatistics(dto, closing.getTenantId(), closing.getCloseMonth());

        return dto;
    }
}
