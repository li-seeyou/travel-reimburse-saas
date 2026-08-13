package com.yuntu.tenant.user.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 员工视图对象（包含部门名称）
 */
@Data
public class EmployeeVO {

    private Long id;
    private Long tenantId;
    private Long deptId;
    private String deptName;
    /** 部门主管姓名 */
    private String deptManagerName;
    private String empName;
    private String phone;
    private String roleKey;
    private String avatar;
    private String bankCardNo;
    private String bankName;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
