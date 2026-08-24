package com.yuntu.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 银行流水台账（企业侧）
 * ----------------------------------------
 * 设计口径：本表只记录"企业银行卡"维度的流水。
 *   - direction = 2  支出（企业付款给员工 / 其他支出）
 *   - direction = 1  收入（企业卡进账 / 充值等）
 *
 * ⚠️ 员工收到的报销款 不再写入此表（避免「同一次付款」出现收入 + 支出两行）。
 *    员工侧"我的收入"通过独立查询 employee-income 接口汇总，不走本表。
 *
 * 一笔 EXPENSE_PAYMENT 只会产生 1 条 direction=2 的记录。
 *
 * <p>注意：本实体不继承 BaseEntity，原因有二：
 * <ol>
 *   <li>流水天然不可修改，不应有 update_time 列（库里也没有，加了会写库失败）</li>
 *   <li>流水不存在"逻辑删除"语义，不应挂 @TableLogic，否则 SELECT 会被过滤导致数据"消失"</li>
 * </ol>
 */
@Data
@TableName("finance_bank_ledger")
public class BankLedger {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户ID（finance_bank_ledger 没有 tenant_id 父类字段，需独立声明） */
    private Long tenantId;

    /** 企业银行卡ID */
    private Long cardId;
    /** 卡号快照（脱敏后） */
    private String cardNoSnapshot;
    /** 方向：1=收入 2=支出 */
    private Integer direction;
    /** 金额 */
    private BigDecimal amount;
    /** 业务类型：EXPENSE_PAYMENT=报销付款 / INCOME_OTHER=其他收入 */
    private String bizType;
    /** 关联业务ID（如 finance_payment.id） */
    private Long bizId;
    /** 关联业务单号 */
    private String bizNo;

    /** 员工ID（员工收支方向） */
    private Long empId;
    /** 员工银行卡号（脱敏后） */
    private String empCardNoSnapshot;
    /** 备注 */
    private String remark;
    /** 业务实际发生时间 */
    private LocalDateTime happenedTime;

    /** 创建时间（不带自动填充，避免误回填 update_time 列） */
    @TableField(value = "create_time", fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 逻辑删除（库里确实有这列；但流水不挂 @TableLogic，避免 SELECT 误过滤） */
    private Integer isDeleted;
}

