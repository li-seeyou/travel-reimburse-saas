package com.yuntu.tenant.user.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 登录响应VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String token;
    private UserInfoVO userInfo;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfoVO implements Serializable {
        private Long empId;
        private Long tenantId;
        private String tenantName;
        private String empName;
        private String phone;
        private String avatar;
        private String roleKey;
        private String roleName;
        private Long deptId;
        private List<?> menus;
    }
}
