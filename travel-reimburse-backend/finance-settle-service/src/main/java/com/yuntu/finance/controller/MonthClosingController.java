package com.yuntu.finance.controller;

import com.yuntu.common.enums.OperationType;
import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.*;
import com.yuntu.finance.service.MonthClosingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 月度关账 Controller
 * <p>
 * 2026-08-17 业务侧确认的规则：
 * - 仅财务人员 (RoleGuard.requireFinance) 可手动关账/解账
 * - 企业管理员只负责配置 close_day / allow_reopen / allow_post_submit，不参与关账
 * - 内部接口（/internal/check）按 operationType 差异化拦截
 */
@Slf4j
@RestController
@RequestMapping("/finance/month-closing")
@RequiredArgsConstructor
public class MonthClosingController {

    private final MonthClosingService monthClosingService;

    /**
     * 查询指定月份关账状态（含待办统计）
     */
    @GetMapping("/status")
    public Result<MonthClosingStatusDTO> getStatus(@RequestParam String closeMonth) {
        RoleGuard.requireBusinessOrAdmin();
        Long tenantId = LoginUserContext.getTenantId();
        return Result.ok(monthClosingService.getClosingDetail(tenantId, closeMonth));
    }

    /**
     * 手动关账（仅财务人员）
     * <p>
     * 硬约束：必须在 call 前由前端保证 closeable=true，或者期望后端返回明细报错
     */
    @PostMapping("/close")
    public Result<Void> closeMonth(@RequestBody MonthClosingRequestDTO request) {
        RoleGuard.requireFinance(); // 2026-08-17：仅财务可关账
        monthClosingService.closeMonth(request);
        return Result.ok();
    }

    /**
     * 解账（仅财务人员）
     */
    @PostMapping("/reopen")
    public Result<Void> reopenMonth(@RequestBody MonthClosingRequestDTO request) {
        RoleGuard.requireFinance();
        monthClosingService.reopenMonth(request);
        return Result.ok();
    }

    /**
     * 月度关账状态列表
     */
    @GetMapping("/list")
    public PageResult<MonthClosingStatusDTO> getClosingList(
            @RequestParam(required = false) String startMonth,
            @RequestParam(required = false) String endMonth,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        RoleGuard.requireAdminOrFinance();
        Long tenantId = LoginUserContext.getTenantId();
        java.util.List<MonthClosingStatusDTO> all = monthClosingService.getClosingList(tenantId, startMonth, endMonth);
        int total = all.size();
        int from = Math.min((page - 1) * size, total);
        int to = Math.min(from + size, total);
        java.util.List<MonthClosingStatusDTO> pageData = from >= total
                ? java.util.Collections.emptyList()
                : all.subList(from, to);
        return PageResult.ok(pageData, (long) total, (long) page, (long) size);
    }

    /**
     * 关账前：单独查"待办统计"，给前端关账按钮禁用状态用
     * <p>
     * 返回示例：
     * {
     *   "closeMonth":"2026-08",
     *   "pendingSubmit":0, "pendingAudit":2, "pendingPayment":5, "failed":0,
     *   "totalPending":7, "closeable":false
     * }
     */
    @GetMapping("/pending-statistics")
    public Result<MonthClosingService.PendingStatisticsBO> getPendingStatistics(@RequestParam String closeMonth) {
        RoleGuard.requireAdminOrFinance();
        Long tenantId = LoginUserContext.getTenantId();
        return Result.ok(monthClosingService.queryPendingStatisticsBO(tenantId, closeMonth));
    }

    /**
     * 待付款清单（关账前明细，保留旧版接口）
     */
    @GetMapping("/pending-payment")
    public Result<PendingPaymentDTO> getPendingPayment(@RequestParam String closeMonth) {
        RoleGuard.requireAdminOrFinance();
        Long tenantId = LoginUserContext.getTenantId();
        return Result.ok(monthClosingService.checkPendingPayments(tenantId, closeMonth));
    }

    // ======================== 内部接口（供其他微服务 Feign 调用） ========================

    /**
     * 内部接口：校验指定月份是否可以执行指定类型操作
     * <p>
     * 2026-08-17 增加 operationType 参数：
     * <ul>
     *   <li>SUBMIT：提交报销单/出差申请。新增单据关账后默认拒绝</li>
     *   <li>APPROVE：审批操作（同意/驳回）。关账后允许继续</li>
     *   <li>PAY：付款操作（提交银行/重试）。关账后允许继续</li>
     * </ul>
     */
    @PostMapping("/internal/check")
    public Result<Void> checkCanOperate(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth,
            @RequestParam(name = "operationType", required = false, defaultValue = "SUBMIT") String operationType) {
        OperationType opType = parseOperationType(operationType);
        monthClosingService.checkCanOperate(tenantId, closeMonth, opType);
        return Result.ok();
    }

    /**
     * 内部接口：查询指定月份是否已关账
     */
    @PostMapping("/internal/is-closed")
    public Result<Boolean> isMonthClosed(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth) {
        return Result.ok(monthClosingService.isMonthClosed(tenantId, closeMonth));
    }

    /**
     * 字符串 → OperationType 枚举解析（容错：传错默认按 SUBMIT 拦截）
     */
    private OperationType parseOperationType(String operationType) {
        if (operationType == null || operationType.isBlank()) {
            return OperationType.SUBMIT;
        }
        try {
            return OperationType.valueOf(operationType.trim().toUpperCase());
        } catch (Exception e) {
            log.warn("未知的 operationType={}, 默认按 SUBMIT 处理", operationType);
            return OperationType.SUBMIT;
        }
    }
}
