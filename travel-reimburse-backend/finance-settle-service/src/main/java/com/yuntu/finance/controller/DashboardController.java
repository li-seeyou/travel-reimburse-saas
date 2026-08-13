package com.yuntu.finance.controller;

import com.yuntu.finance.dto.DashboardDTO;
import com.yuntu.finance.service.DashboardService;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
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
     * 获取财务首页仪表盘数据
     */
    @GetMapping("/finance")
    public Result<DashboardDTO> getFinanceDashboard() {
        RoleGuard.requireFinance();
        return Result.ok(dashboardService.getFinanceDashboard());
    }
}
