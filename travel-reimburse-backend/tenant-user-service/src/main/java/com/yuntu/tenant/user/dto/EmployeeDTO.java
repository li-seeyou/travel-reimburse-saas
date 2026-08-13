package com.yuntu.tenant.user.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 员工DTO
 */
@Data
public class EmployeeDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long deptId;
    private String deptName;
    private String empName;
    private String phone;
    private Long roleId;
    private String roleKey;
    private String roleName;
    private String bankCardNo;
    private String bankName;
    private Integer status;
}
