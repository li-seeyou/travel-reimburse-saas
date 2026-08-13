package com.yuntu.expense.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 出差申请DTO
 */
@Data
public class TravelApplyDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long empId;
    private String empName;
    private Long deptId;
    private String deptName;
    private Long tenantId;
    private String tenantName;
    private LocalDate travelStart;
    private LocalDate travelEnd;
    private String travelAddr;
    private String travelReason;
    private BigDecimal estimateAmount;
    private Integer status;
    private String statusName;
    /** 创建时间（父类 BaseEntity 字段，Spring BeanUtils 不会自动复制父类字段，故手动 set） */
    private LocalDateTime createTime;
}
