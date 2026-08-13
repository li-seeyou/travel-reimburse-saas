package com.yuntu.finance.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.BudgetDTO;
import com.yuntu.finance.entity.DeptBudget;
import com.yuntu.finance.service.BudgetService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.security.RoleGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/budget")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping("/list")
    public PageResult<DeptBudget> getBudgetList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long deptId,
            @RequestParam(name = "budgetMonth", required = false) String month,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireAdminOrFinance();
        Page<DeptBudget> pageResult = budgetService.getBudgetPage(tenantId, deptId, month, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/usage")
    public Result<BudgetDTO> getBudgetUsage(@RequestParam Long deptId, @RequestParam String month) {
        RoleGuard.requireBusinessOrAdmin();
        return Result.ok(budgetService.getBudgetUsage(deptId, month));
    }

    @GetMapping("/my-dept")
    public Result<DeptBudget> getMyDeptBudget(@RequestParam String month) {
        Long deptId = LoginUserContext.getDeptId();
        return Result.ok(budgetService.getDeptBudgetByDeptId(deptId, month));
    }

    @PostMapping
    public Result<Void> saveBudget(@RequestBody BudgetDTO dto) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        budgetService.saveBudget(dto);
        return Result.ok();
    }
}
