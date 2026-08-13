package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 租户状态枚举
 */
@Getter
@AllArgsConstructor
public enum TenantStatusEnum {

    FROZEN(0, "冻结"),
    NORMAL(1, "正常");

    private final int code;
    private final String desc;
}
