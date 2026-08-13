package com.yuntu.audit.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 审批DTO
 */
@Data
public class AuditDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long billId;
    private Long travelId;
    private Long auditEmpId;
    private Integer result;
    private String comment;
}
