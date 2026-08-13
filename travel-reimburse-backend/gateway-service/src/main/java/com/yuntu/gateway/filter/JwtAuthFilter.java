package com.yuntu.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Gateway JWT 全局认证过滤器
 * <p>
 * 功能：
 * 1. 验证请求头中的 JWT Token
 * 2. 将解析出的用户信息（empId、tenantId、roleKey）传递到下游服务
 * 3. 白名单路径放行（登录、注册、公开接口）
 */
@Slf4j
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String EMP_ID_HEADER = "X-Emp-Id";
    private static final String TENANT_ID_HEADER = "X-Tenant-Id";
    private static final String ROLE_KEY_HEADER = "X-Role-Key";
    private static final String EMP_NAME_HEADER = "X-Emp-Name";
    private static final String TOKEN_HEADER = "X-Token";
    private static final String DEPT_ID_HEADER = "X-Dept-Id";

    /** JWT 签名密钥（需与后端一致） */
    @Value("${jwt.secret:yunTuZhiBao2026TravelReimburseSaaSPlatformSecretKey}")
    private String jwtSecret;

    /** 白名单：不需要认证的路径 */
    private static final String[] WHITE_LIST = {
            "/user/login",
            "/user/sendCode",
            "/user/resetPassword",
            "/invoice/preview",
            "/actuator",
            "/swagger",
            "/v3/api-docs"
    };

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 白名单放行
        for (String white : WHITE_LIST) {
            if (path.contains(white)) {
                return chain.filter(exchange);
            }
        }

        String authHeader = request.getHeaders().getFirst(AUTH_HEADER);
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith(BEARER_PREFIX)) {
            return unauthorized(exchange.getResponse(), "未登录或Token无效");
        }

        String token = authHeader.substring(BEARER_PREFIX.length());

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Long empId = Long.parseLong(claims.getSubject());
            Long tenantId = claims.get("tid", Long.class);
            String roleKey = claims.get("role", String.class);
            String empName = claims.get("emp", String.class);
            Long deptId = claims.get("did", Long.class);

            // 将用户信息转发到下游服务
            ServerHttpRequest mutatedRequest = request.mutate()
                    .header(EMP_ID_HEADER, String.valueOf(empId))
                    .header(TENANT_ID_HEADER, tenantId != null ? String.valueOf(tenantId) : "")
                    .header(ROLE_KEY_HEADER, roleKey != null ? roleKey : "")
                    .header(EMP_NAME_HEADER, URLEncoder.encode(empName != null ? empName : "", StandardCharsets.UTF_8))
                    .header(TOKEN_HEADER, token)
                    .header(DEPT_ID_HEADER, deptId != null ? String.valueOf(deptId) : "")
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());

        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            log.warn("JWT 已过期: {}", e.getMessage());
            return unauthorized(exchange.getResponse(), "Token已过期，请重新登录");
        } catch (Exception e) {
            log.warn("JWT 验证失败: {}", e.getMessage());
            return unauthorized(exchange.getResponse(), "Token验证失败");
        }
    }

    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json;charset=UTF-8");
        String body = "{\"code\":401,\"message\":\"" + message + "\",\"data\":null}";
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8))));
    }

    @Override
    public int getOrder() {
        return -100; // 优先级最高，最先执行
    }
}
