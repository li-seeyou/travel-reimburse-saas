package com.yuntu.tenant.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 平台租户实体
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName(value = "platform_tenant", autoResultMap = true)
public class PlatformTenant implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String companyName;

    private String creditCode;

    private String contactName;

    private String contactPhone;

    private String adminUsername;

    private String adminPassword;

    private Integer closeDay;

    private Integer auditDay;

    private Integer limitQps;

    private Integer status;

    @TableLogic
    private Integer isDeleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
