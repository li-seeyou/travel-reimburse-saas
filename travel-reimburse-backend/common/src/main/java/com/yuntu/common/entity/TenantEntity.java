package com.yuntu.common.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 租户基类
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(autoResultMap = true)
public abstract class TenantEntity extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableField("tenant_id")
    private Long tenantId;

    @TableField(exist = false)
    private String tenantName;
}
