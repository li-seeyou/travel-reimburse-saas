package com.yuntu.common.utils;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类
 * <p>
 * Token 包含以下 Claims：
 * - sub:   员工ID
 * - tid:   租户ID
 * - tname: 租户名称
 * - emp:   员工姓名
 * - phone: 手机号
 * - role:  角色标识
 * - rname: 角色名称
 * <p>
 * 密钥来源（按优先级）：
 * 1) Spring 配置类注入（yml 的 jwt.secret）—— 由 JwtSecretInjector 在启动时调用 setSecret 覆盖
 * 2) 环境变量 JWT_SECRET
 * 3) JVM 系统属性 -Djwt.secret=xxx
 * 4) 开发兜底密钥（启动时打印显著警告，仅限本地调试使用）
 */
@Slf4j
public class JwtUtil {

    /** 开发兜底密钥（仅本地调试，生产环境必须通过环境变量 JWT_SECRET 注入） */
    private static final String DEV_FALLBACK_SECRET =
            "dev-only-secret-DO-NOT-USE-IN-PRODUCTION-need-32-chars";

    /** JWT 签名密钥：默认从环境变量/系统属性读取，可由 Spring 配置类通过 setSecret 注入覆盖 */
    private static String secret = resolveSecret();

    /**
     * 由 Spring 配置类注入 yml 中的 jwt.secret，确保签发端（tenant-user）与验证端（gateway）使用同一密钥。
     * 启动时由 JwtSecretInjector 调用一次即可。
     */
    public static void setSecret(String s) {
        if (StringUtils.hasText(s)) {
            secret = s;
        }
    }

    /** Token 过期时间：12 小时 */
    private static final long EXPIRE_TIME = 12 * 60 * 60 * 1000L;
    /** 验证码缓存时间：5 分钟 */
    private static final long CODE_EXPIRE_TIME = 5 * 60 * 1000L;

    private static String resolveSecret() {
        String env = System.getenv("JWT_SECRET");
        if (StringUtils.hasText(env)) {
            return env;
        }
        String prop = System.getProperty("jwt.secret");
        if (StringUtils.hasText(prop)) {
            return prop;
        }
        // 兜底：仅用于本地调试，生产环境必须配置 JWT_SECRET
        log.error("==========================================================");
        log.error("[安全告警] 未检测到 JWT_SECRET 环境变量或 -Djwt.secret 系统属性！");
        log.error("[安全告警] 当前使用开发兜底密钥，仅限本地调试，禁止用于任何共享/生产环境！");
        log.error("[安全告警] 请通过环境变量 JWT_SECRET 注入至少 32 字符的随机密钥。");
        log.error("==========================================================");
        return DEV_FALLBACK_SECRET;
    }

    private static SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成 Token
     */
    public static String generateToken(Long empId, Long tenantId, String tenantName,
                                       String empName, String phone,
                                       String roleKey, String roleName, Long deptId) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("tid", tenantId);
        claims.put("tname", tenantName);
        claims.put("emp", empName);
        claims.put("phone", phone);
        claims.put("role", roleKey);
        claims.put("rname", roleName);
        claims.put("did", deptId);

        return Jwts.builder()
                .claims(claims)
                .subject(String.valueOf(empId))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRE_TIME))
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * 解析 Token（不抛异常，异常时返回 null）
     */
    public static Claims parseToken(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        try {
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            log.warn("JWT 已过期: {}", e.getMessage());
        } catch (JwtException e) {
            log.warn("JWT 解析失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 从 Token 中提取员工ID
     */
    public static Long getEmpId(String token) {
        Claims claims = parseToken(token);
        if (claims == null) return null;
        try {
            return Long.parseLong(claims.getSubject());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 从 Token 中提取租户ID
     */
    public static Long getTenantId(String token) {
        Claims claims = parseToken(token);
        if (claims == null) return null;
        Object tid = claims.get("tid");
        if (tid instanceof Number) {
            return ((Number) tid).longValue();
        }
        return null;
    }

    /**
     * 从 Token 中提取角色标识
     */
    public static String getRoleKey(String token) {
        Claims claims = parseToken(token);
        if (claims == null) return null;
        return (String) claims.get("role");
    }

    public static Long getDeptId(String token) {
        Claims claims = parseToken(token);
        if (claims == null) return null;
        Object did = claims.get("did");
        if (did instanceof Number) {
            return ((Number) did).longValue();
        }
        return null;
    }

    /**
     * 验证 Token 是否有效
     */
    public static boolean validateToken(String token) {
        return parseToken(token) != null;
    }

    /**
     * 生成验证码缓存 Key
     */
    public static String getSmsCodeKey(String phone) {
        return "sms:code:" + phone;
    }

    /**
     * 验证码过期时间（毫秒）
     */
    public static long getCodeExpireTime() {
        return CODE_EXPIRE_TIME;
    }
}
