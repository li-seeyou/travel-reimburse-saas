package com.yuntu.tenant.user.controller;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yuntu.common.entity.SysNotification;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.tenant.user.dto.DashboardDTO;
import com.yuntu.tenant.user.mapper.SysNotificationMapper;
import com.yuntu.tenant.user.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;
    private final SysNotificationMapper sysNotificationMapper;
    private final RedisUtil redisUtil;

    @GetMapping("/enterpriseAdmin")
    public Result<DashboardDTO> getEnterpriseAdminDashboard() {
        RoleGuard.requireEnterpriseOrPlatformAdmin();
        return Result.ok(dashboardService.getEnterpriseAdminDashboard());
    }

    @GetMapping("/platformAdmin")
    public Result<DashboardDTO> getPlatformAdminDashboard() {
        RoleGuard.requirePlatformAdmin();
        return Result.ok(dashboardService.getPlatformAdminDashboard());
    }

    /** 标记单条通知已读 */
    @PutMapping("/notification/{id}/read")
    public Result<Void> markNotifRead(@PathVariable Long id) {
        Long tenantId = LoginUserContext.getTenantId();
        Long empId = LoginUserContext.getEmpId();
        LambdaUpdateWrapper<SysNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysNotification::getId, id)
               .eq(SysNotification::getTenantId, tenantId)
               .eq(SysNotification::getTargetEmpId, empId)
               .set(SysNotification::getIsRead, 1);
        sysNotificationMapper.update(null, wrapper);
        evictDashboardCache(tenantId, empId);
        return Result.ok();
    }

    /** 标记所有通知已读 */
    @PutMapping("/notification/read-all")
    public Result<Void> markAllNotifRead() {
        Long tenantId = LoginUserContext.getTenantId();
        Long empId = LoginUserContext.getEmpId();
        LambdaUpdateWrapper<SysNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysNotification::getTenantId, tenantId)
               .eq(SysNotification::getTargetEmpId, empId)
               .eq(SysNotification::getIsRead, 0)
               .set(SysNotification::getIsRead, 1);
        sysNotificationMapper.update(null, wrapper);
        evictDashboardCache(tenantId, empId);
        return Result.ok();
    }

    /** 清除仪表盘缓存，确保已读状态即时生效 */
    private void evictDashboardCache(Long tenantId, Long empId) {
        redisUtil.delete("dashboard:employee:" + tenantId + ":" + empId);
        redisUtil.delete("dashboard:deptMgr:" + tenantId + ":" + empId);
        redisUtil.delete("dashboard:finance:" + tenantId + ":" + empId);
        redisUtil.delete("dashboard:entAdmin:" + tenantId);
        redisUtil.delete("dashboard:platAdmin");
    }
}
