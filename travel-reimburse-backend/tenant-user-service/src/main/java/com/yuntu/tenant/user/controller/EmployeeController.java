package com.yuntu.tenant.user.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.tenant.user.dto.EmployeeDTO;
import com.yuntu.tenant.user.entity.Employee;
import com.yuntu.tenant.user.vo.EmployeeVO;
import com.yuntu.tenant.user.service.EmployeeService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/employee")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping("/list")
    public PageResult<EmployeeVO> getEmployeeList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.require("ENTERPRISE_ADMIN", "PLATFORM_ADMIN", "DEPT_MANAGER", "FINANCE");
        Page<EmployeeVO> pageResult = employeeService.getEmployeePage(tenantId, keyword, deptId, status, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @PostMapping
    public Result<Void> addEmployee(@RequestBody EmployeeDTO dto) {
        RoleGuard.require("ENTERPRISE_ADMIN", "PLATFORM_ADMIN", "DEPT_MANAGER");
        employeeService.addEmployee(dto);
        return Result.ok();
    }

    @PutMapping
    public Result<Void> updateEmployee(@RequestBody EmployeeDTO dto) {
        RoleGuard.require("ENTERPRISE_ADMIN", "PLATFORM_ADMIN", "DEPT_MANAGER");
        employeeService.updateEmployee(dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteEmployee(@PathVariable Long id) {
        RoleGuard.require("ENTERPRISE_ADMIN", "PLATFORM_ADMIN", "DEPT_MANAGER");
        employeeService.deleteEmployee(id);
        return Result.ok();
    }

    @PutMapping("/{id}/resetPassword")
    public Result<Void> resetPassword(@PathVariable Long id) {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        employeeService.resetPassword(id);
        return Result.ok();
    }

    @PutMapping("/{id}/status")
    public Result<Void> toggleStatus(@PathVariable Long id, @RequestParam Integer status) {
        RoleGuard.require("ENTERPRISE_ADMIN", "PLATFORM_ADMIN", "DEPT_MANAGER");
        employeeService.toggleStatus(id, status);
        return Result.ok();
    }

    @GetMapping("/count")
    public Result<Long> countByDept(@RequestParam Long deptId) {
        RoleGuard.require("ENTERPRISE_ADMIN", "PLATFORM_ADMIN", "DEPT_MANAGER");
        return Result.ok(employeeService.countByDeptId(deptId));
    }

    @GetMapping("/empId/{empId}")
    public Result<Employee> getByEmpId(@PathVariable Long empId) {
        RoleGuard.require("ENTERPRISE_ADMIN", "PLATFORM_ADMIN", "DEPT_MANAGER");
        return Result.ok(employeeService.getByEmpId(empId));
    }
}
