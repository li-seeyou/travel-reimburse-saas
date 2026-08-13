package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 租户财务关账配置 DTO
 */
@Data
public class FinanceConfigDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer closeDay = 28;
    private Integer allowReopen = 0;
    private Integer allowReopenDays = 5;
    private Integer allowPostSubmit = 0;
}
