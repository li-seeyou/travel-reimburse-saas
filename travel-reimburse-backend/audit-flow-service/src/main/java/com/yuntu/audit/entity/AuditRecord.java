package com.yuntu.audit.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 审批记录实体
 * <p>
 * 同时承载出差申请和报销单的审批，通过 bizType 区分：
 * 1=报销单, 2=出差申请
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("audit_record")
public class AuditRecord extends TenantEntity {

    /** 报销单ID（bizType=1时使用） */
    private Long billId;
    /** 出差申请ID（bizType=2时使用） */
    private Long travelId;
    /** 业务类型：1=报销单, 2=出差申请 */
    private Integer bizType;
    /** 单据编号 / 申请编号 */
    private String billNo;
    /** 申请人ID（通过关联查询填充，不映射数据库字段） */
    @TableField(exist = false)
    private Long empId;
    /** 申请人姓名 */
    private String empName;
    /** 所属部门 */
    private String deptName;
    /** 部门ID */
    private Long deptId;
    /** 金额（报销金额 / 预估费用） */
    private BigDecimal totalAmount;
    /** 出差地点（bizType=2时使用） */
    private String travelAddr;

    /** 审批人ID */
    private Long auditEmpId;
    /** 审批人姓名 */
    private String auditEmpName;
    /** 审批层级：1=部门主管, 2=财务, 3=总经理 */
    private Integer auditLevel;
    /** 审批结果：1=同意, 2=驳回 */
    private Integer auditResult;
    /** 审批意见 */
    private String auditOpinion;
    /** 审批时间 */
    private LocalDateTime auditTime;
}
