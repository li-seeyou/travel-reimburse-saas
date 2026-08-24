package com.yuntu.expense.feign;

import com.yuntu.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.SpringQueryMap;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 月度关账服务 Feign 客户端
 * <p>
 * 2026-08-17 增加 operationType 参数：
 * - SUBMIT：提交报销单/出差申请。关账后默认拒绝
 * - APPROVE：审批操作。关账后允许继续
 * - PAY：付款操作。关账后允许继续
 *
 * 调用方说明：
 * - expense-core-service 的"新增/提交报销"→ SUBMIT
 * - expense-core-service 的"删除"→ SUBMIT（删除会改状态属于改操作）
 * - audit-flow-service 的"审批"→ APPROVE
 */
@FeignClient(
        name = "finance-settle-service",
        contextId = "expense-month-closing-client",
        path = "/finance/month-closing")
public interface MonthClosingClient {

    /**
     * 校验指定月份是否可以执行指定类型操作（新版）
     *
     * @param tenantId      租户ID
     * @param closeMonth    关账月份，格式：2026-07
     * @param operationType 操作类型：SUBMIT/APPROVE/PAY（不传默认 SUBMIT）
     */
    @PostMapping("/internal/check")
    Result<Void> checkCanOperate(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth,
            @RequestParam(value = "operationType", required = false, defaultValue = "SUBMIT") String operationType);

    /**
     * 兼容旧调用（不带 operationType），已废弃，业务侧请切换至上面的 3 参数版本。
     */
    @Deprecated
    default Result<Void> checkCanOperate(Long tenantId, String closeMonth) {
        return checkCanOperate(tenantId, closeMonth, "SUBMIT");
    }

    /**
     * 查询指定月份是否已关账
     */
    @PostMapping("/internal/is-closed")
    Result<Boolean> isMonthClosed(
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("closeMonth") String closeMonth);
}
