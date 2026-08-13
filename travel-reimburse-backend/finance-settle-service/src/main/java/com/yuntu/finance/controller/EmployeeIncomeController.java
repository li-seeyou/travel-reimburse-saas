package com.yuntu.finance.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.finance.dto.BankLedgerDTO;
import com.yuntu.finance.dto.MyIncomeSummaryDTO;
import com.yuntu.finance.service.ReconciliationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 员工自助收入接口
 *  - 仅 EMPLOYEE 角色可访问
 *  - 强制按当前登录 empId 过滤，员工只能看到自己的收入流水
 *  - GET /reconciliation/my-income           收入流水列表
 *  - GET /reconciliation/my-income/summary   收入汇总
 */
@RestController
@RequestMapping("/reconciliation/my-income")
@RequiredArgsConstructor
public class EmployeeIncomeController {

    private final ReconciliationService reconciliationService;

    /**
     * 当前员工的收入流水列表
     *
     * @param month  月份，格式 YYYY-MM（可选）
     * @param page   页码
     * @param size   每页条数
     */
    @GetMapping
    public Result<List<BankLedgerDTO>> list(
            @RequestParam(required = false) String month,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        RoleGuard.requireEmployee();
        return Result.ok(reconciliationService.listMyIncome(month, page, size));
    }

    /**
     * 当前员工的收入汇总（本月金额 / 累计金额 / 笔数 / 最近到账时间）
     */
    @GetMapping("/summary")
    public Result<MyIncomeSummaryDTO> summary() {
        RoleGuard.requireEmployee();
        return Result.ok(reconciliationService.getMyIncomeSummary());
    }
}
