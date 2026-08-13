package com.yuntu.tenant.user.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 权限菜单 DTO（用于增删改查）
 */
@Data
public class PermissionDTO implements Serializable {

    private Long id;

    private Long parentId;

    private String permName;

    private String permKey;

    private String path;

    private String icon;

    /** 类型：1菜单，2按钮 */
    private Integer type;

    private Integer sort;
}
