package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 报销单状态枚举
 */
@Getter
@AllArgsConstructor
public enum BillStatusEnum {

    DRAFT(0, "待提交"),
    LEVEL1_APPROVAL(1, "一级审批中"),
    LEVEL2_APPROVAL(2, "二级审批中"),
    PENDING_PAYMENT(3, "待付款"),
    REJECTED(4, "已驳回"),
    CANCELLED(5, "已作废"),
    PAID(6, "已付款");

    private final int code;
    private final String desc;
}
