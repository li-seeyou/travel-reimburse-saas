package com.yuntu.finance.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.finance.dto.CompanyBankCardDTO;
import com.yuntu.finance.service.CompanyBankCardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 企业账户管理（仅财务/管理员）
 */
@RestController
@RequestMapping("/bank-card")
@RequiredArgsConstructor
public class CompanyBankCardController {

    private final CompanyBankCardService service;

    @GetMapping("/page")
    public PageResult<CompanyBankCardDTO> page(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        RoleGuard.requireFinance();
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<CompanyBankCardDTO> p = service.list(tenantId, status, page, size);
        return PageResult.ok(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize());
    }

    @GetMapping("/list")
    public Result<Object> listEnabled() {
        RoleGuard.requireFinance();
        // 仅查启用的卡片
        return Result.ok(service.list(null, 1, 1, 100).getRecords());
    }

    @GetMapping("/{id}")
    public Result<CompanyBankCardDTO> detail(@PathVariable Long id) {
        RoleGuard.requireFinance();
        return Result.ok(service.detail(id));
    }

    @PostMapping
    public Result<Long> create(@RequestBody CompanyBankCardDTO dto) {
        RoleGuard.requireFinance();
        return Result.ok(service.create(dto));
    }

    @PutMapping
    public Result<Void> update(@RequestBody CompanyBankCardDTO dto) {
        RoleGuard.requireFinance();
        service.update(dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        RoleGuard.requireFinance();
        service.delete(id);
        return Result.ok();
    }
}
