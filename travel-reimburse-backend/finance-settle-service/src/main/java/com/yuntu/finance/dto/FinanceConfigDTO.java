package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 租户财务关账配置 DTO
 * <p>
 * 2026-08-17 业务侧确认：
 * - closeDay = 28：xxl-job 在 25/27/28 日分别发"3/1/0 天后关账"提醒给财务人员
 * - allowReopen = 1：关账后允许解账
 * - allowReopenDays = 5：解账宽限期 5 天
 * - allowPostSubmit = 0（默认）：关账后禁止新增提交；置 1 可放宽
 */
@Data
public class FinanceConfigDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer closeDay = 28;
    private Integer allowReopen = 1;
    private Integer allowReopenDays = 5;
    /** 关账后是否允许提交新单：0-禁止（推荐） 1-允许（放宽场景） */
    private Integer allowPostSubmit = 0;
}