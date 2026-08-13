package com.yuntu.finance.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 租户财务关账规则配置
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_config")
public class FinanceConfig extends TenantEntity {

    /**
     * 每月关账日（1-31），默认28号
     * 2月份自动取28日
     */
    @TableField("close_day")
    private Integer closeDay = 28;

    /**
     * 是否允许解账：0-否 1-是
     */
    @TableField("allow_reopen")
    private Integer allowReopen = 0;

    /**
     * 关账后允许解账的天数
     */
    @TableField("allow_reopen_days")
    private Integer allowReopenDays = 5;

    /**
     * 关账后是否允许提交新单据：0-否 1-是
     * 默认否，关账后不能再提交新报销单
     */
    @TableField("allow_post_submit")
    private Integer allowPostSubmit = 0;

    /**
     * 最后修改人
     */
    @TableField("updated_by")
    private Long updatedBy;

    /**
     * 最后修改时间
     */
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;
}
