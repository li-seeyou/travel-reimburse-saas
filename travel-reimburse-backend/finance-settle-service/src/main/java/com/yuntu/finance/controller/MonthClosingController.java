package com.yuntu.finance.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.*;
import com.yuntu.finance.service.MonthClosingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/finance/month-closing")
@RequiredArgsConstructor
public class MonthClosingController {

    private final MonthClosingService monthClosingService;

    /**
     * 查询指定月份关账状态
     */
    @GetMapping("/status")
    public Result<MonthClosingStatusDTO> getStatus(@RequestParam String closeMonth) {
        RoleGuard.requireBusinessOrAdmin();
        Long tenantId = LoginUserContext.getTenantId();
        return Result.ok(monthClosingService.getClosingDetail(tenantId, closeMonth));
    }

    /**
     * 手动关账
     */
    @PostMapping("/close")
    public Result<Void> closeMonth(@RequestBody MonthClosingRequestDTO request) {
        RoleGuard.requireFinanceOrEnterpriseAdmin();
        monthClosingService.closeMonth(request);
        return Result.ok();
    }

    /**
     * 解账
     */
    @PostMapping("/reopen")
    public Result<Void> reopenMonth(@RequestBody MonthClosingRequestDTO request) {
        RoleGuard.requireFinanceOrEnterpriseAdmin();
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
        // 简单实现：获取全部后手动分页，正式可用 MyBatis Plus 分页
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
     * 待付款清单（关账前检查）
     */
    @GetMapping("/pending-payment")
    public Result<PendingPaymentDTO> getPendingPayment(@RequestParam String closeMonth) {
        RoleGuard.requireAdminOrFinance();
        Long tenantId = LoginUserContext.getTenantId();
        return Result.ok(monthClosingService.checkPendingPayments(tenantId, closeMonth));
    }

    // ======================== 内部接口（供其他微服务 Feign 调用） ========================

    /**
     * 内部接口：校验指定月份是否可以操作（提交/修改/撤回/审批）
     * 由 expense-core-service 和 audit-flow-service 调用
     */
    @PostMapping("/internal/check")
    public Result<Void> checkCanOperate(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth) {
        monthClosingService.checkCanOperate(tenantId, closeMonth);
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
}
