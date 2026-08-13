package com.yuntu.finance.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 租户月度关账状态
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("month_closing")
public class MonthClosing extends TenantEntity {

    /**
     * 租户ID
     */
    @TableField("tenant_id")
    private Long tenantId;

    /**
     * 关账月份，格式：2026-07
     */
    @TableField("close_month")
    private String closeMonth;

    /**
     * 关账状态：0-未关账 1-已关账
     */
    @TableField("is_closed")
    private Integer isClosed = 0;

    /**
     * 关账人ID
     */
    @TableField("closed_by")
    private Long closedBy;

    /**
     * 关账时间
     */
    @TableField("closed_at")
    private LocalDateTime closedAt;

    /**
     * 关账说明
     */
    @TableField("closed_remark")
    private String closedRemark;

    /**
     * 解账人ID
     */
    @TableField("reopen_by")
    private Long reopenBy;

    /**
     * 解账时间
     */
    @TableField("reopened_at")
    private LocalDateTime reopenedAt;

    /**
     * 解账原因
     */
    @TableField("reopen_remark")
    private String reopenRemark;

    /**
     * 乐观锁版本号
     */
    @TableField("version")
    private Integer version = 0;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 判断当前是否已关账
     */
    public boolean isClosed() {
        return isClosed != null && isClosed == 1;
    }
}
