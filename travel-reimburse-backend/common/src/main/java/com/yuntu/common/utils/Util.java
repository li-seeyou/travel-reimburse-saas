package com.yuntu.common.utils;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;

import java.util.UUID;

/**
 * 工具类
 */
public class Util {

    private Util() {
    }

    public static String generateBillNo() {
        return "EXP" + cn.hutool.core.date.DateUtil.format(cn.hutool.core.date.DateUtil.date(), "yyyyMMddHHmmss")
                + IdUtil.getSnowflakeNextIdStr().substring(16);
    }

    public static String generatePaymentNo() {
        return "PAY" + cn.hutool.core.date.DateUtil.format(cn.hutool.core.date.DateUtil.date(), "yyyyMMddHHmmss")
                + IdUtil.getSnowflakeNextIdStr().substring(16);
    }

    public static String md5(String str) {
        return SecureUtil.md5(str);
    }

    public static String generateUUID() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
