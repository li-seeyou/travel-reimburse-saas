package com.yuntu.audit.controller;

import com.yuntu.audit.dto.DashboardDTO;
import com.yuntu.audit.service.DashboardService;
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
     * 获取部门主管首页仪表盘数据
     */
    @GetMapping("/deptManager")
    public Result<DashboardDTO> getDeptManagerDashboard() {
        RoleGuard.requireDeptManager();
        return Result.ok(dashboardService.getDeptManagerDashboard());
    }
}
