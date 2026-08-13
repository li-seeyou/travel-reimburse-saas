package com.yuntu.tenant.user.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 用户信息DTO
 */
@Data
public class UserInfoDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long empId;
    private Long tenantId;
    private String tenantName;
    private String empName;
    private String phone;
    private String avatar;
    private String roleKey;
    private String roleName;
    private String bankCardNo;
    private String bankName;
    private List<MenuDTO> menus;
}
