package com.yuntu.expense.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 企业管理员视角的出差申请列表 VO
 *
 * <p>在 {@code travel_apply} 实体字段基础上，连表补齐：申请人姓名 / 部门名称 / 状态文案 / 租户名称。
 * <p>不修改 TravelApply 实体，避免影响其他模块序列化。
 */
@Data
public class EnterpriseTravelListVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String tenantName;

    private Long empId;
    /** 从 sys_employee.emp_name 联表补齐 */
    private String empName;

    private Long deptId;
    /** 从 sys_department.dept_name 联表补齐 */
    private String deptName;

    private LocalDate travelStart;
    private LocalDate travelEnd;
    private String travelAddr;
    private String travelReason;
    private BigDecimal estimateAmount;

    private Integer status;
    /** 状态枚举对应的中文文案 */
    private String statusName;

    /** 出差天数（travelEnd - travelStart + 1） */
    private Integer travelDays;

    private LocalDateTime createTime;
}
