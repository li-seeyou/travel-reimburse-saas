package com.yuntu.tenant.user.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.tenant.user.dto.TenantDTO;
import com.yuntu.tenant.user.entity.PlatformTenant;
import com.yuntu.tenant.user.service.TenantService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 租户管理控制器（平台管理员专用）
 */
@RestController
@RequestMapping("/tenant")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    @GetMapping("/list")
    public PageResult<PlatformTenant> getTenantList(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requirePlatformAdmin();
        Page<PlatformTenant> pageResult = tenantService.getTenantPage(keyword, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(),
                pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/all")
    public Result<List<PlatformTenant>> getAllTenants() {
        List<PlatformTenant> tenants = tenantService.getAllTenants();
        return Result.ok(tenants);
    }

    @GetMapping("/{tenantId}")
    public Result<PlatformTenant> getTenant(@PathVariable Long tenantId) {
        return Result.ok(tenantService.getByTenantId(tenantId));
    }

    @PostMapping
    public Result<Void> addTenant(@RequestBody TenantDTO dto) {
        RoleGuard.requirePlatformAdmin();
        tenantService.addTenant(dto);
        return Result.ok();
    }

    @PutMapping
    public Result<Void> updateTenant(@RequestBody TenantDTO dto) {
        RoleGuard.requirePlatformAdmin();
        tenantService.updateTenant(dto);
        return Result.ok();
    }

    @PutMapping("/{tenantId}/enable")
    public Result<Void> enableTenant(@PathVariable Long tenantId) {
        RoleGuard.requirePlatformAdmin();
        tenantService.enableTenant(tenantId);
        return Result.ok();
    }

    @PutMapping("/{tenantId}/freeze")
    public Result<Void> freezeTenant(@PathVariable Long tenantId) {
        RoleGuard.requirePlatformAdmin();
        tenantService.freezeTenant(tenantId);
        return Result.ok();
    }

    @DeleteMapping("/{tenantId}")
    public Result<Void> deleteTenant(@PathVariable Long tenantId) {
        RoleGuard.requirePlatformAdmin();
        tenantService.deleteTenant(tenantId);
        return Result.ok();
    }

    /**
     * 全局参数配置（平台管理员操作）
     */
    @GetMapping("/config/global")
    public Result<Object> getGlobalConfig() {
        RoleGuard.requirePlatformAdmin();
        return Result.ok(tenantService.getGlobalConfig());
    }

    @PutMapping("/config/global")
    public Result<Void> updateGlobalConfig(
            @RequestParam String closeDay,
            @RequestParam String auditDay,
            @RequestParam String limitQps) {
        RoleGuard.requirePlatformAdmin();
        tenantService.updateGlobalConfig(closeDay, auditDay, limitQps);
        return Result.ok();
    }
}
