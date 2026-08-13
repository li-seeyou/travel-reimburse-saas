package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 员工状态枚举
 */
@Getter
@AllArgsConstructor
public enum EmployeeStatusEnum {

    RESIGNED(0, "离职"),
    ON_JOB(1, "在职");

    private final int code;
    private final String desc;
}
