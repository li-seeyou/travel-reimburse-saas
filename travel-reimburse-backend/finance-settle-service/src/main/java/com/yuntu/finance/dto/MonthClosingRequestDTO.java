package com.yuntu.finance.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 关账/解账请求 DTO
 */
@Data
public class MonthClosingRequestDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 关账月份，格式：2026-07
     */
    private String closeMonth;

    /**
     * 关账/解账说明
     */
    private String remark;
}
