package com.yuntu.tenant.user.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 菜单DTO
 */
@Data
public class MenuDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long parentId;
    private String name;
    private String path;
    private String icon;
    private Integer type;
    private Integer sort;
    private List<MenuDTO> children;
}
