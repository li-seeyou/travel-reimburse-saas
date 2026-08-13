package com.yuntu.tenant.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 员工实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_employee")
public class Employee extends TenantEntity {

    private Long deptId;
    private String empName;
    private String phone;
    private String password;
    private Long roleId;
    private String roleKey;
    private String avatar;
    private String bankCardNo;
    private String bankName;
    private Integer status;
}
