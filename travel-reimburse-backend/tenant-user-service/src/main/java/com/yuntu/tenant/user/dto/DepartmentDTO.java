package com.yuntu.tenant.user.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 部门DTO
 */
@Data
public class DepartmentDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long parentId;
    private String deptName;
    private Integer sort;
    private Integer status;
    private String deptManagerName;
    private LocalDateTime createTime;
    private List<DepartmentDTO> children;
}
