package com.yuntu.expense.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 企业管理员视角的报销单列表 VO
 *
 * <p>在 {@code expense_bill} 实体字段基础上，连表补齐：单号 / 申请人姓名 / 部门名称 / 状态文案 / 租户名称 / 提交时间。
 */
@Data
public class EnterpriseBillListVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String billNo;
    private Long travelId;
    private Long tenantId;
    private String tenantName;

    private Long empId;
    /** 从 sys_employee.emp_name 联表补齐 */
    private String empName;

    private Long deptId;
    /** 从 sys_department.dept_name 联表补齐 */
    private String deptName;

    private BigDecimal totalAmount;
    /** 关联出差申请的出差地点（travel_apply.travel_addr） */
    private String travelAddr;

    private Integer status;
    /** 状态枚举对应的中文文案 */
    private String statusName;

    private String closeMonth;
    private String remark;

    /** 提交时间 = createTime，前端列表展示用 */
    private LocalDateTime submitTime;
    private LocalDateTime createTime;
}
