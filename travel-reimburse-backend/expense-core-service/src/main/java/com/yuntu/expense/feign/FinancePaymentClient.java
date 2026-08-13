package com.yuntu.expense.feign;

import com.yuntu.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 财务付款服务 Feign 客户端
 *
 * 用于员工提交免审报销单时，让财务服务预创建"待付款"台账记录。
 * name 必须与 finance-settle-service 在 Nacos 上的服务名一致。
 */
@FeignClient(
        name = "finance-settle-service",
        contextId = "expense-finance-payment-client",
        path = "/payment")
public interface FinancePaymentClient {

    /**
     * 内部接口：免审报销单预创建待付款台账
     *
     * @param billId 报销单 ID
     * @param payAmountStr 付款金额（字符串避免精度丢失）
     * @param tenantId 租户 ID（跨服务 ThreadLocal 透传不可靠，由调用方传入）
     * @param empId 报销员工 ID（用于通知/展示）
     */
    @PostMapping("/internal/create-pending")
    Result<Void> createPendingForFreeAudit(
            @RequestParam("billId") Long billId,
            @RequestParam("payAmountStr") String payAmountStr,
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("empId") Long empId);
}