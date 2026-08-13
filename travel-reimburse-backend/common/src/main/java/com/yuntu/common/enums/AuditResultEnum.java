package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 审批结果枚举
 */
@Getter
@AllArgsConstructor
public enum AuditResultEnum {

    AGREE(1, "同意"),
    REJECT(2, "驳回");

    private final int code;
    private final String desc;
}
