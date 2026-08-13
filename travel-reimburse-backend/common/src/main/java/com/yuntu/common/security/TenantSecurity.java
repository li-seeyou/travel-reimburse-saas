package com.yuntu.common.security;

import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.utils.LoginUserContext;

/**
 * 租户数据隔离工具类
 * <p>
 * 防止 tenantId 参数注入攻击，确保用户只能访问自己所属租户的数据。
 * 所有 Service 层的列表查询和单条查询都必须经过此类进行安全解析。
 */
public class TenantSecurity {

    private TenantSecurity() {}

    /**
     * 安全解析租户ID：仅允许访问当前用户所属租户
     * <p>
     * 若请求参数中 tenantId 与上下文不符，直接拒绝，防止跨租户数据访问。
     */
    public static Long resolveTenantId(Long requestedTenantId) {
        Long ctx = LoginUserContext.getTenantId();
        if (requestedTenantId != null && requestedTenantId > 0) {
            if (!requestedTenantId.equals(ctx)) {
                throw new BusinessException(403, "无权访问该租户数据");
            }
            return requestedTenantId;
        }
        return ctx;
    }

    /**
     * 安全解析员工ID：普通员工强制只看自己
     * <p>
     * EMPLOYEE 角色无论传入什么 empId，都强制只看自己。
     * 其他角色可按传入值查询，但 null 时默认当前用户。
     */
    public static Long resolveEmpId(Long requestedEmpId) {
        String roleKey = LoginUserContext.getRoleKey();
        if ("EMPLOYEE".equals(roleKey)) {
            return LoginUserContext.getEmpId();
        }
        return requestedEmpId != null ? requestedEmpId : LoginUserContext.getEmpId();
    }

    /**
     * 校验单据归属：tenantId + 角色可见性
     * <p>
     * 用于 getById 等单条查询场景。先校验租户归属，再按角色校验个人数据可见性。
     */
    public static void validateRecordAccess(Long recordTenantId, Long recordEmpId) {
        Long ctxTenantId = LoginUserContext.getTenantId();
        if (!recordTenantId.equals(ctxTenantId)) {
            throw new BusinessException(403, "无权访问该租户数据");
        }
        String roleKey = LoginUserContext.getRoleKey();
        if ("EMPLOYEE".equals(roleKey) && recordEmpId != null && !recordEmpId.equals(LoginUserContext.getEmpId())) {
            throw new BusinessException(403, "无权访问他人单据");
        }
    }

    /**
     * 校验单据归属（重载版，recordEmpId 可能为 null）
     */
    public static void validateRecordAccess(Long recordTenantId) {
        validateRecordAccess(recordTenantId, null);
    }
}
