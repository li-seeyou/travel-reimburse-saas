package com.yuntu.tenant.user.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.tenant.user.entity.Role;
import com.yuntu.tenant.user.service.RoleService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/role")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    @GetMapping("/list")
    public PageResult<Role> getRoleList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        Page<Role> pageResult = roleService.getRolePage(tenantId, keyword, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/all")
    public Result<List<Role>> getAllRoles(@RequestParam(required = false) Long tenantId) {
        // 业务角色（部门主管等）也允许查看可选角色列表，但后端在 addEmployee
        // 时会强制过滤（DEPT_MANAGER 只能建 EMPLOYEE），避免越权创建管理员
        RoleGuard.requireBusinessOrAdmin();
        return Result.ok(roleService.getAllRoles(tenantId));
    }

    @PostMapping
    public Result<Void> addRole(@RequestBody Role role) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        roleService.addRole(role);
        return Result.ok();
    }

    @PutMapping
    public Result<Void> updateRole(@RequestBody Role role) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        roleService.updateRole(role);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteRole(@PathVariable Long id) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        roleService.deleteRole(id);
        return Result.ok();
    }

    @PostMapping("/assign")
    public Result<Void> assignPermissions(@RequestParam Long roleId, @RequestBody List<Long> permIds) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        return Result.ok();
    }
}
