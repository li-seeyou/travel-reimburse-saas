package com.yuntu.audit.feign;

import com.yuntu.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 月度关账服务 Feign 客户端（供 audit-flow-service 调用）
 * <p>
 * 2026-08-17 增加 operationType 参数。
 * audit 侧统一传 APPROVE（审批操作），关账后允许继续，保证存量单能走完流程。
 */
@FeignClient(
        name = "finance-settle-service",
        contextId = "audit-month-closing-client",
        path = "/finance/month-closing")
public interface MonthClosingClient {

    /**
     * 校验指定月份是否可以执行审批操作
     * <p>
     * @param operationType 固定传 APPROVE，因为 audit 侧都是审批/驳回/转审类操作
     */
    @PostMapping("/internal/check")
    Result<Void> checkCanOperate(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth,
            @RequestParam(value = "operationType", required = false, defaultValue = "APPROVE") String operationType);

    /**
     * 兼容旧调用（不带 operationType）
     */
    @Deprecated
    default Result<Void> checkCanOperate(Long tenantId, String closeMonth) {
        return checkCanOperate(tenantId, closeMonth, "APPROVE");
    }
}
