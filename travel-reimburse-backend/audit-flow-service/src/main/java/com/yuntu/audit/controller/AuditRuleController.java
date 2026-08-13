package com.yuntu.audit.controller;

import com.yuntu.audit.dto.AuditRuleDTO;
import com.yuntu.audit.entity.AuditRule;
import com.yuntu.audit.service.AuditRuleService;
import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/rule")
@RequiredArgsConstructor
public class AuditRuleController {

    private final AuditRuleService auditRuleService;

    @GetMapping("/list")
    public PageResult<AuditRule> getRuleList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        Page<AuditRule> pageResult = auditRuleService.getRulePage(tenantId, keyword, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @PostMapping
    public Result<Void> saveRule(@RequestBody AuditRuleDTO dto) {
        auditRuleService.saveRule(dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteRule(@PathVariable Long id) {
        auditRuleService.deleteRule(id);
        return Result.ok();
    }
}
