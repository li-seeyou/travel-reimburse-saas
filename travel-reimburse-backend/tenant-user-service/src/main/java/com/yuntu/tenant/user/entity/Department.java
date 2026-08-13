package com.yuntu.tenant.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 部门实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_department")
public class Department extends TenantEntity {

    private Long parentId;
    private String deptName;
    private Integer sort;
    private Integer status;
}
