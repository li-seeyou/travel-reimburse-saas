package com.yuntu.expense.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.expense.dto.DashboardDTO;
import com.yuntu.expense.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /**
     * 获取员工首页仪表盘数据
     */
    @GetMapping("/employee")
    public Result<DashboardDTO> getEmployeeDashboard() {
        RoleGuard.requireBusinessOrAdmin();
        return Result.ok(dashboardService.getEmployeeDashboard());
    }
}
