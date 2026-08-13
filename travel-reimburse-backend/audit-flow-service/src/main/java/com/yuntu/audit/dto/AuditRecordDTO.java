package com.yuntu.audit.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批记录DTO
 */
@Data
public class AuditRecordDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long billId;
    private Long travelId;
    private Long auditEmpId;
    private String auditEmpName;
    private Integer auditLevel;
    private String auditLevelName;
    private Integer auditResult;
    private String auditResultName;
    private String auditOpinion;
    private LocalDateTime auditTime;
}
