package com.yuntu.expense.feign;

import com.yuntu.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 月度关账服务 Feign 客户端
 *
 * 用于 expense-core-service 和 audit-flow-service 调用关账校验接口。
 * name 必须与 finance-settle-service 在 Nacos 上的服务名一致。
 */
@FeignClient(
        name = "finance-settle-service",
        contextId = "expense-month-closing-client",
        path = "/finance/month-closing")
public interface MonthClosingClient {

    /**
     * 校验指定月份是否可以操作（提交/修改/撤回/审批）
     *
     * @param tenantId   租户ID
     * @param closeMonth 关账月份，格式：2026-07
     */
    @PostMapping("/internal/check")
    Result<Void> checkCanOperate(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth);

    /**
     * 查询指定月份是否已关账
     *
     * @param tenantId   租户ID
     * @param closeMonth 关账月份
     */
    @PostMapping("/internal/is-closed")
    Result<Boolean> isMonthClosed(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth);
}
