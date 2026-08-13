package com.yuntu.audit.feign;

import com.yuntu.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 月度关账服务 Feign 客户端（供 audit-flow-service 调用）
 *
 * 审批操作前校验目标月份是否已关账。
 */
@FeignClient(
        name = "finance-settle-service",
        contextId = "audit-month-closing-client",
        path = "/finance/month-closing")
public interface MonthClosingClient {

    /**
     * 校验指定月份是否可以操作（审批/撤回等）
     */
    @PostMapping("/internal/check")
    Result<Void> checkCanOperate(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth);
}
