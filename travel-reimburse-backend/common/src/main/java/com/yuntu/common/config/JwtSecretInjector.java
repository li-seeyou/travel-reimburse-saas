package com.yuntu.common.config;

import com.yuntu.common.utils.JwtUtil;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * JWT 密钥注入器
 * <p>
 * 启动时将 yml 中的 jwt.secret 注入 JwtUtil 静态工具类，
 * 确保 tenant-user-service 签发 JWT 与 gateway-service 验证 JWT 使用同一密钥，
 * 避免“JWT signature does not match”导致 401。
 * <p>
 * 仅对扫描 com.yuntu 的服务生效（tenant-user / expense-core / audit-flow / finance-settle）。
 * gateway 只扫描 com.yuntu.gateway，但它用 @Value 直接验证，不依赖 JwtUtil。
 * <p>
 * 默认值与 gateway / tenant-user yml 中写死的 jwt.secret 保持一致。
 */
@Component
public class JwtSecretInjector {

    @Value("${jwt.secret:dev-secret-travel-reimburse-2026-change-in-prod-32chars}")
    private String jwtSecret;

    @PostConstruct
    public void init() {
        JwtUtil.setSecret(jwtSecret);
    }
}
