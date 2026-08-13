package com.yuntu.common.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 系统通知实体
 * 支持三种类型：NOTICE(公告)、REMIND(提醒)、NOTIFY(通知)
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_notification")
public class SysNotification extends TenantEntity {

    /**
     * 接收人员工ID
     */
    private Long targetEmpId;

    /**
     * 通知类型：NOTICE-公告 REMIND-提醒 NOTIFY-通知
     */
    private String type;

    /**
     * 通知标题
     */
    private String title;

    /**
     * 通知内容
     */
    private String content;

    /**
     * 关联业务类型
     */
    private String bizType;

    /**
     * 关联业务ID
     */
    private Long bizId;

    /**
     * 是否已读：0未读 1已读
     */
    private Integer isRead;

    /**
     * 数据库表中无此字段，覆盖父类定义
     */
    @TableField(exist = false)
    private LocalDateTime updateTime;

    /**
     * 通知类型常量
     */
    public static final String TYPE_NOTICE = "NOTICE";
    public static final String TYPE_REMIND = "REMIND";
    public static final String TYPE_NOTIFY = "NOTIFY";

    /**
     * 业务类型常量
     */
    public static final String BIZ_TYPE_EXPENSE = "EXPENSE";
    public static final String BIZ_TYPE_TRAVEL = "TRAVEL";
    public static final String BIZ_TYPE_MONTH_CLOSE = "MONTH_CLOSE";
}
