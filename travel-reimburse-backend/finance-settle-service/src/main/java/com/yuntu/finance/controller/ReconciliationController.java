package com.yuntu.finance.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.finance.dto.BankLedgerDTO;
import com.yuntu.finance.dto.ReconciliationDTO;
import com.yuntu.finance.service.ReconciliationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 对账管理控制器
 *  - GET /reconciliation/dashboard          聚合：企业卡 + 员工收支
 *  - GET /reconciliation/ledger             流水列表
 */
@RestController
@RequestMapping("/reconciliation")
@RequiredArgsConstructor
public class ReconciliationController {

    private final ReconciliationService service;

    @GetMapping("/dashboard")
    public Result<ReconciliationDTO> dashboard() {
        RoleGuard.requireFinance();
        return Result.ok(service.getDashboard());
    }

    @GetMapping("/ledger")
    public Result<List<BankLedgerDTO>> ledger(
            @RequestParam(required = false) Long cardId,
            @RequestParam(required = false) Long empId,
            @RequestParam(required = false) String month,
            @RequestParam(required = false) Integer direction,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        RoleGuard.requireFinance();
        return Result.ok(service.listLedger(cardId, empId, month, direction, page, size));
    }
}
