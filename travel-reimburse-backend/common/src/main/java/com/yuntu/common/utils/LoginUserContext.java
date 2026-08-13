package com.yuntu.common.utils;

import lombok.Data;

/**
 * 登录用户上下文
 */
@Data
public class LoginUserContext {

    private static final ThreadLocal<LoginUser> USER_THREAD_LOCAL = new ThreadLocal<>();

    public static void setUser(LoginUser user) {
        USER_THREAD_LOCAL.set(user);
    }

    public static LoginUser getUser() {
        return USER_THREAD_LOCAL.get();
    }

    public static Long getTenantId() {
        LoginUser user = getUser();
        return user != null ? user.getTenantId() : 1L; // 默认为 1
    }

    public static Long getEmpId() {
        LoginUser user = getUser();
        return user != null ? user.getEmpId() : null;
    }

    public static String getRoleKey() {
        LoginUser user = getUser();
        return user != null ? user.getRoleKey() : null;
    }

    public static Long getDeptId() {
        LoginUser user = getUser();
        return user != null ? user.getDeptId() : null;
    }

    public static void clear() {
        USER_THREAD_LOCAL.remove();
    }

    @Data
    public static class LoginUser {
        private Long tenantId;
        private Long empId;
        private String empName;
        private String phone;
        private String roleKey;
        private String roleName;
        private String token;
        private String tenantName;
        private Long deptId;
    }
}
