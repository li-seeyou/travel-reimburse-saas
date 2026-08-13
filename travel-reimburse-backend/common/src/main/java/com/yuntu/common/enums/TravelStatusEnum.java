package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 出差申请状态枚举
 */
@Getter
@AllArgsConstructor
public enum TravelStatusEnum {

    DRAFT(0, "草稿"),
    APPROVAL(1, "审批中"),
    APPROVED(2, "已通过"),
    REJECTED(3, "驳回");

    private final int code;
    private final String desc;
}
