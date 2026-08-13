package com.yuntu.tenant.user.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.tenant.user.dto.MenuDTO;
import com.yuntu.tenant.user.dto.PermissionDTO;
import com.yuntu.tenant.user.service.EmployeeService;
import com.yuntu.tenant.user.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 菜单权限控制器
 */
@RestController
@RequestMapping("/menu")
@RequiredArgsConstructor
public class MenuController {

    private final EmployeeService employeeService;
    private final PermissionService permissionService;

    /**
     * 获取当前用户的菜单树
     */
    @GetMapping("/list")
    public Result<List<MenuDTO>> getMenuList() {
        try {
            var userInfo = employeeService.getUserInfo();
            return Result.ok(userInfo != null ? userInfo.getMenus() : List.of());
        } catch (Exception e) {
            return Result.ok(List.of());
        }
    }

    /**
     * 获取权限菜单树（用于权限配置页面）
     */
    @GetMapping("/tree")
    public Result<List<MenuDTO>> getPermissionTree() {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        return Result.ok(employeeService.getPermissionTree());
    }

    // ========== 权限 CRUD（供前端 /permission/* 调用）==========

    /**
     * 获取权限菜单树（别名，供前端 /permission/tree 调用）
     */
    @GetMapping("/permission/tree")
    public Result<List<MenuDTO>> getPermissionTreeAlias() {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        return Result.ok(permissionService.getPermissionTree());
    }

    /**
     * 新增权限
     */
    @PostMapping("/permission")
    public Result<Void> addPermission(@RequestBody PermissionDTO dto) {
        RoleGuard.requirePlatformAdmin();
        permissionService.addPermission(dto);
        return Result.ok();
    }

    /**
     * 修改权限
     */
    @PutMapping("/permission")
    public Result<Void> updatePermission(@RequestBody PermissionDTO dto) {
        RoleGuard.requirePlatformAdmin();
        permissionService.updatePermission(dto);
        return Result.ok();
    }

    /**
     * 删除权限
     */
    @DeleteMapping("/permission/{id}")
    public Result<Void> deletePermission(@PathVariable Long id) {
        RoleGuard.requirePlatformAdmin();
        permissionService.deletePermission(id);
        return Result.ok();
    }
}
