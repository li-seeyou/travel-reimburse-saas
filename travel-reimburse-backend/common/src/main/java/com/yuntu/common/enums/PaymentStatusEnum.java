package com.yuntu.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 付款状态枚举
 * 设计思路（模拟银企直连异步流程）：
 *   PENDING(0)   → PROCESSING(3) → SUCCESS(1)
 *   PROCESSING(3) → SUCCESS(1) 或 FAILED(2)
 *   FAILED(2)    → 可以重试回到 PROCESSING
 */
@Getter
@AllArgsConstructor
public enum PaymentStatusEnum {

    PENDING(0, "待提交"),
    PROCESSING(3, "银行处理中"),
    SUCCESS(1, "付款成功"),
    FAILED(2, "付款失败");

    private final int code;
    private final String desc;
}
