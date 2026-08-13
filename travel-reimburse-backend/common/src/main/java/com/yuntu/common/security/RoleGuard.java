package com.yuntu.common.security;

import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.utils.LoginUserContext;

/**
 * 统一角色校验工具类
 * <p>
 * 从 LoginUserContext 中获取当前用户的 roleKey 进行校验。
 * LoginUserContext 中的 roleKey 来源于 Gateway 解析 JWT 后通过 Header 传递，
 * Gateway 已完成 JWT 签名验证和过期校验，下游服务只需信任该值即可。
 */
public class RoleGuard {

    private RoleGuard() {}

    /**
     * 校验是否为指定角色之一
     *
     * @param allowedRoles 允许的角色列表
     */
    public static void require(String... allowedRoles) {
        String roleKey = LoginUserContext.getRoleKey();
        if (roleKey == null) {
            throw new BusinessException(401, "未获取到用户角色信息，请重新登录");
        }
        for (String allowed : allowedRoles) {
            if (allowed.equals(roleKey)) {
                return;
            }
        }
        throw new BusinessException(403, "无权限操作，当前角色[" + roleKey + "]不允许执行此操作");
    }

    /**
     * 校验是否为平台管理员
     */
    public static void requirePlatformAdmin() {
        require("PLATFORM_ADMIN");
    }

    /**
     * 校验是否为财务
     */
    public static void requireFinance() {
        require("FINANCE");
    }

    /**
     * 校验是否为企业管理员
     */
    public static void requireEnterpriseAdmin() {
        require("ENTERPRISE_ADMIN");
    }

    /**
     * 校验是否为部门主管
     */
    public static void requireDeptManager() {
        require("DEPT_MANAGER");
    }

    /**
     * 校验是否为普通员工
     */
    public static void requireEmployee() {
        require("EMPLOYEE");
    }

    /**
     * 校验是否为业务侧角色（员工/主管/财务），可发起出差/报销
     */
    public static void requireBusinessRole() {
        require("EMPLOYEE", "DEPT_MANAGER", "FINANCE");
    }

    /**
     * 校验是否可发起或管理出差/报销业务（业务角色 + 企业管理员/平台管理员）
     */
    public static void requireBusinessOrAdmin() {
        require("EMPLOYEE", "DEPT_MANAGER", "FINANCE", "ENTERPRISE_ADMIN", "PLATFORM_ADMIN");
    }

    /**
     * 校验是否为审批角色（部门主管审批 + 财务审批 + 管理员）
     */
    public static void requireAuditRole() {
        require("DEPT_MANAGER", "FINANCE", "ENTERPRISE_ADMIN", "PLATFORM_ADMIN");
    }

    /**
     * 校验是否为财务或企业管理员
     */
    public static void requireFinanceOrEnterpriseAdmin() {
        String roleKey = LoginUserContext.getRoleKey();
        if (roleKey == null) {
            throw new BusinessException(401, "未获取到用户角色信息，请重新登录");
        }
        if (!"FINANCE".equals(roleKey) && !"ENTERPRISE_ADMIN".equals(roleKey)) {
            throw new BusinessException(403, "无权限操作，仅财务或企业管理员可执行此操作");
        }
    }

    /**
     * 校验是否为企业管理员或平台管理员
     */
    public static void requireEnterpriseOrPlatformAdmin() {
        String roleKey = LoginUserContext.getRoleKey();
        if (roleKey == null) {
            throw new BusinessException(401, "未获取到用户角色信息，请重新登录");
        }
        if (!"ENTERPRISE_ADMIN".equals(roleKey) && !"PLATFORM_ADMIN".equals(roleKey)) {
            throw new BusinessException(403, "无权限操作，仅企业管理员或平台管理员可执行此操作");
        }
    }

    /**
     * 校验是否为企业管理员、平台管理员或财务（可查看企业全量业务数据）
     */
    public static void requireAdminOrFinance() {
        String roleKey = LoginUserContext.getRoleKey();
        if (roleKey == null) {
            throw new BusinessException(401, "未获取到用户角色信息，请重新登录");
        }
        if (!"ENTERPRISE_ADMIN".equals(roleKey)
                && !"PLATFORM_ADMIN".equals(roleKey)
                && !"FINANCE".equals(roleKey)) {
            throw new BusinessException(403, "无权限操作");
        }
    }

    /**
     * 判断当前用户是否为指定角色
     *
     * @param roleKey 角色标识
     * @return true 如果当前用户属于该角色
     */
    public static boolean is(String roleKey) {
        String currentRole = LoginUserContext.getRoleKey();
        return roleKey != null && roleKey.equals(currentRole);
    }

    /**
     * 判断当前用户是否为管理员角色（企业管理员或平台管理员）
     */
    public static boolean isAdmin() {
        String roleKey = LoginUserContext.getRoleKey();
        return "ENTERPRISE_ADMIN".equals(roleKey) || "PLATFORM_ADMIN".equals(roleKey);
    }

    /**
     * 判断当前用户是否为平台管理员
     */
    public static boolean isPlatformAdmin() {
        return is("PLATFORM_ADMIN");
    }

    /**
     * 判断当前用户是否为财务
     */
    public static boolean isFinance() {
        return is("FINANCE");
    }
}
