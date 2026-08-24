package com.yuntu.expense.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.expense.dto.ExpenseBillDTO;
import com.yuntu.expense.entity.ExpenseBill;
import com.yuntu.expense.service.ExpenseBillService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.security.RoleGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/bill")
@RequiredArgsConstructor
public class ExpenseBillController {

    private final ExpenseBillService expenseBillService;

    @GetMapping("/list")
    public PageResult<ExpenseBill> getBillList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String closeMonth,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("查询报销单列表: contextTenantId={}, contextEmpId={}",
                LoginUserContext.getTenantId(), LoginUserContext.getEmpId());
        Page<ExpenseBill> pageResult = expenseBillService.getBillPage(tenantId, status, closeMonth, page, size);
        log.info("查询结果: total={}, records={}", pageResult.getTotal(), pageResult.getRecords().size());
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    /**
     * 财务报表预览专用：财务角色查全租户报销单（按月/状态可选）
     * 仅财务可访问。区别于 /list（业务侧只查自己）
     */
    @GetMapping("/finance-view/list")
    public PageResult<ExpenseBillDTO> getBillListForFinance(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String closeMonth,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "100") Integer size) {
        RoleGuard.requireFinance();
        log.info("财务报表-查询报销单列表: tenantId={}, status={}, closeMonth={}", tenantId, status, closeMonth);
        Page<ExpenseBillDTO> pageResult = expenseBillService.getBillPageForFinance(tenantId, status, closeMonth, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/{id}")
    public Result<ExpenseBillDTO> getBillById(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("查询报销单详情: id={}", id);
        return Result.ok(expenseBillService.getBillById(id));
    }

    @PostMapping
    public Result<Long> addBill(@RequestBody ExpenseBillDTO dto) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("新增报销单: {}", dto);
        return Result.ok(expenseBillService.addBill(dto));
    }

    @PostMapping("/submit")
    public Result<Long> addAndSubmitBill(@RequestBody ExpenseBillDTO dto) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("新增并提交报销单: {}", dto);
        return Result.ok(expenseBillService.addAndSubmitBill(dto));
    }

    @PutMapping
    public Result<Void> updateBill(@RequestBody ExpenseBillDTO dto) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("修改报销单: {}", dto);
        expenseBillService.updateBill(dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteBill(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("删除报销单: id={}", id);
        expenseBillService.deleteBill(id);
        return Result.ok();
    }

    @PutMapping("/{id}/submit")
    public Result<Void> submitBill(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("提交报销单: id={}", id);
        expenseBillService.submitBill(id);
        return Result.ok();
    }

    @PutMapping("/{id}/withdraw")
    public Result<Void> withdrawBill(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("撤回报销单: id={}", id);
        expenseBillService.withdrawBill(id);
        return Result.ok();
    }

    @PutMapping("/{id}/cancel")
    public Result<Void> cancelBill(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("作废报销单: id={}", id);
        expenseBillService.cancelBill(id);
        return Result.ok();
    }
}
