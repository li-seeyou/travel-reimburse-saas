package com.yuntu.finance.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.finance.dto.PaymentDTO;
import com.yuntu.finance.entity.FinancePayment;
import com.yuntu.finance.service.FinancePaymentService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 付款管理控制器（仅财务人员可访问）
 */
@RestController
@RequestMapping("/payment")
@RequiredArgsConstructor
public class FinancePaymentController {

    private final FinancePaymentService financePaymentService;

    @GetMapping("/list")
    public PageResult<FinancePayment> getPaymentList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Integer payStatus,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireFinance();
        Page<FinancePayment> pageResult = financePaymentService.getPaymentPage(tenantId, payStatus, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/{id}")
    public Result<PaymentDTO> getPaymentById(@PathVariable Long id) {
        RoleGuard.requireFinance();
        return Result.ok(financePaymentService.getPaymentById(id));
    }

    @PostMapping
    public Result<Void> createPayment(@RequestParam Long billId, @RequestParam String payAmountStr) {
        RoleGuard.requireFinance();
        try {
            java.math.BigDecimal payAmount = new java.math.BigDecimal(payAmountStr);
            financePaymentService.createPayment(billId, payAmount);
            return Result.ok();
        } catch (NumberFormatException e) {
            return Result.fail(400, "金额格式错误");
        }
    }

    /**
     * 内部接口：为免审通过的报销单预创建"待付款"台账记录
     *
     * 不走 RoleGuard，由 expense-core-service 在小额免审时通过 Feign 调用。
     * tenantId/empId 由调用方传入，避免跨服务 ThreadLocal 透传问题。
     * 注意：financeEmpId 此时为空（=null），财务实际付款时再绑定操作人。
     */
    @PostMapping("/internal/create-pending")
    public Result<Void> createPendingForFreeAudit(
            @RequestParam Long billId,
            @RequestParam String payAmountStr,
            @RequestParam Long tenantId,
            @RequestParam Long empId) {
        try {
            java.math.BigDecimal payAmount = new java.math.BigDecimal(payAmountStr);
            financePaymentService.createPaymentInternal(billId, payAmount, tenantId, empId);
            return Result.ok();
        } catch (NumberFormatException e) {
            return Result.fail(400, "金额格式错误");
        }
    }

    @PostMapping("/batch")
    public Result<Void> batchPayment(@RequestBody List<Long> ids) {
        RoleGuard.requireFinance();
        financePaymentService.batchPayment(ids);
        return Result.ok();
    }

    /**
     * 提交付款请求到银行（第一阶段）
     * 返回银行流水号，告知财务已提交银行处理
     */
    @PutMapping("/{id}/submit")
    public Result<String> submitToBank(@PathVariable Long id,
                                       @RequestParam Long cardId) {
        RoleGuard.requireFinance();
        String bankSerialNo = financePaymentService.submitToBank(id, cardId);
        return Result.ok(bankSerialNo);
    }

    /**
     * 重试失败付款（重新提交银行）。
     * <p>
     * 修复：原接口仅把状态置回 PROCESSING，没有发转账消息，导致付款永远卡 PROCESSING。
     * 这里要求财务传入 cardId，并复用 MQ 通道重新提交银行。
     */
    @PutMapping("/{id}/retry")
    public Result<String> retryPayment(@PathVariable Long id,
                                       @RequestParam Long cardId) {
        RoleGuard.requireFinance();
        String bankSerialNo = financePaymentService.resubmitToBankForRetry(id, cardId);
        return Result.ok(bankSerialNo);
    }

    @PutMapping("/{id}/cancel")
    public Result<Void> cancelPayment(@PathVariable Long id) {
        RoleGuard.requireFinance();
        financePaymentService.cancelPayment(id);
        return Result.ok();
    }
}
