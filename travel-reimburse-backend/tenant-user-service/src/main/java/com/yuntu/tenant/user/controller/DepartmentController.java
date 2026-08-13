package com.yuntu.tenant.user.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.tenant.user.dto.DepartmentDTO;
import com.yuntu.tenant.user.entity.Department;
import com.yuntu.tenant.user.service.DepartmentService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/department")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @GetMapping("/list")
    public PageResult<Department> getDepartmentList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireBusinessOrAdmin();
        Page<Department> pageResult = departmentService.getDepartmentPage(tenantId, keyword, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/tree")
    public Result<List<DepartmentDTO>> getDepartmentTree(@RequestParam(required = false) Long tenantId) {
        RoleGuard.requireBusinessOrAdmin();
        return Result.ok(departmentService.getDepartmentTree(tenantId));
    }

    @PostMapping
    public Result<Void> addDepartment(@RequestBody DepartmentDTO dto) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        departmentService.addDepartment(dto);
        return Result.ok();
    }

    @PutMapping
    public Result<Void> updateDepartment(@RequestBody DepartmentDTO dto) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        departmentService.updateDepartment(dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteDepartment(@PathVariable Long id) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        departmentService.deleteDepartment(id);
        return Result.ok();
    }
}
