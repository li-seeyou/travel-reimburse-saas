package com.yuntu.finance.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.FinanceConfigDTO;
import com.yuntu.finance.service.FinanceConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/finance-config")
@RequiredArgsConstructor
public class FinanceConfigController {

    private final FinanceConfigService financeConfigService;

    /**
     * 根据 tenantId 获取配置（兼容旧路径）
     */
    @GetMapping("/{tenantId}")
    public Result<FinanceConfigDTO> getConfig(@PathVariable Long tenantId) {
        RoleGuard.requireAdminOrFinance();
        return Result.ok(financeConfigService.getConfig(tenantId));
    }

    /**
     * 获取当前登录租户的关账配置（前端推荐使用此接口）
     */
    @GetMapping("/current")
    public Result<FinanceConfigDTO> getCurrentConfig() {
        RoleGuard.requireAdminOrFinance();
        Long tenantId = LoginUserContext.getTenantId();
        return Result.ok(financeConfigService.getConfig(tenantId));
    }

    /**
     * 保存关账配置（仅企业管理员，平台管理员不参与租户级配置）
     */
    @PostMapping
    public Result<Void> saveConfig(@RequestBody FinanceConfigDTO dto) {
        RoleGuard.requireEnterpriseAdmin();
        financeConfigService.saveConfig(dto);
        return Result.ok();
    }
}
