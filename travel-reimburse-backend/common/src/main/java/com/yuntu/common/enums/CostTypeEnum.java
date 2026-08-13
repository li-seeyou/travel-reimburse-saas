package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 费用类型枚举
 */
@Getter
@AllArgsConstructor
public enum CostTypeEnum {

    TRANSPORT(1, "交通费"),
    ACCOMMODATION(2, "住宿费"),
    MEAL(3, "餐饮费"),
    SUBSIDY(4, "出差补贴"),
    ENTERTAINMENT(5, "业务招待费");

    private final int code;
    private final String desc;
}
