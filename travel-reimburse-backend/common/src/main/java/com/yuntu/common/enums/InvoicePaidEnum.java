package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 发票归档状态枚举
 */
@Getter
@AllArgsConstructor
public enum InvoicePaidEnum {

    UNPAID(0, "未归档"),
    PAID(1, "已归档");

    private final int code;
    private final String desc;
}
