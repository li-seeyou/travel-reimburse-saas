package com.yuntu.common.utils;

import cn.hutool.crypto.SecureUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 密码加密工具类
 * <p>
 * 支持两种加密格式：
 * 1. BCrypt 格式（生产推荐）：$2a$10$... 开头
 * 2. MD5 格式（兼容旧数据）：32位十六进制
 */
public class PasswordUtil {

    private static final BCryptPasswordEncoder BCRYPT_ENCODER = new BCryptPasswordEncoder();

    private PasswordUtil() {
    }

    /**
     * 加密密码（使用 BCrypt）
     */
    public static String encrypt(String rawPassword) {
        return BCRYPT_ENCODER.encode(rawPassword);
    }

    /**
     * 验证密码
     * @param rawPassword 明文密码
     * @param encodedPassword 加密后的密码（支持 BCrypt 和 MD5）
     */
    public static boolean verify(String rawPassword, String encodedPassword) {
        if (encodedPassword == null || encodedPassword.isEmpty()) {
            return false;
        }

        // BCrypt 格式（$2a$ 或 $2b$ 开头）
        if (encodedPassword.startsWith("$2")) {
            return BCRYPT_ENCODER.matches(rawPassword, encodedPassword);
        }

        // MD5 格式
        String md5 = SecureUtil.md5(rawPassword);
        return md5.equals(encodedPassword);
    }
}
