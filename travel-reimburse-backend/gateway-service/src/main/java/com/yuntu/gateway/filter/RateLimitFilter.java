package com.yuntu.gateway.filter;

import com.yuntu.gateway.config.RateLimitProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * ============================================================
 * 网关限流全局过滤器（RateLimitFilter）
 * ============================================================
 *
 * 设计目标：
 *  1. 全局限流：保护下游服务，防止整体被打挂
 *  2. 用户/IP 限流：防止单一用户/IP 滥用，保障多租户公平性
 *
 * 算法：令牌桶（基于 Redis + Lua 原子操作）
 *  - 桶容量 = QPS
 *  - 补充速率 = QPS / 1000（每毫秒补充令牌数）
 *  - 每次请求消耗 1 个令牌
 *
 * 配置来源：
 *  - 优先读 Redis 中的 sys:config:gateway:globalQps / userQps（运维管控页面动态调整）
 *  - Redis 不可用时回退到 application.yml 中的 default-global-qps / default-user-qps
 *  - 本地缓存 5 秒，避免每次请求都查 Redis
 *
 * 执行顺序：
 *  - order = -200，先于 JwtAuthFilter（-100）执行
 *  - 即使是无 Token 的恶意请求也会被限流挡住，保护认证过滤器本身
 *
 * 关键设计：
 *  - 全部异步（Reactor），不阻塞 Netty IO 线程
 *  - Redis 异常时放行（fail-open），避免限流故障导致全站不可用
 *  - 白名单路径（登录、actuator）不限流
 * ============================================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitFilter implements GlobalFilter, Ordered {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final RedisScript<Long> tokenBucketScript;
    private final RateLimitProperties properties;

    /** Redis 中的 QPS 配置 Key（与 OperationController 保持一致） */
    private static final String KEY_GLOBAL_QPS = "sys:config:gateway:globalQps";
    private static final String KEY_USER_QPS = "sys:config:gateway:userQps";

    /** 配置本地缓存（避免每次请求都查 Redis） */
    private final AtomicReference<CachedConfig> configCache = new AtomicReference<>();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // 1. 开关关闭：直接放行
        if (!properties.isEnabled()) {
            return chain.filter(exchange);
        }

        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 2. 白名单放行
        for (String white : properties.getWhiteList()) {
            if (path.contains(white)) {
                return chain.filter(exchange);
            }
        }

        // 3. 加载配置（本地缓存 5 秒）
        return loadConfig()
                .flatMap(config -> {
                    String clientId = resolveClientId(request);
                    String globalKey = properties.getKeyPrefix() + "global";
                    String userKey = properties.getKeyPrefix() + "user:" + clientId;

                    long now = System.currentTimeMillis();
                    double globalRefillRate = config.globalQps / 1000.0;
                    double userRefillRate = config.userQps / 1000.0;

                    // 4. 先全局限流，再用户限流（短路：全局不通过则不查用户桶）
                    return tryAcquire(globalKey, now, config.globalQps, globalRefillRate)
                            .flatMap(globalAllowed -> {
                                if (globalAllowed == 0L) {
                                    log.warn("[限流] 全局QPS超限 path={} globalQps={}", path, config.globalQps);
                                    return reject(exchange.getResponse(), "系统繁忙，请稍后再试");
                                }
                                return tryAcquire(userKey, now, config.userQps, userRefillRate)
                                        .flatMap(userAllowed -> {
                                            if (userAllowed == 0L) {
                                                log.warn("[限流] 用户QPS超限 path={} clientId={} userQps={}",
                                                        path, clientId, config.userQps);
                                                return reject(exchange.getResponse(), "请求过于频繁，请稍后再试");
                                            }
                                            return chain.filter(exchange);
                                        });
                            });
                })
                .onErrorResume(ex -> {
                    // Redis 异常时 fail-open：记录日志后放行，避免限流故障拖垮全站
                    log.error("[限流] Redis 异常，降级放行 path={} error={}", path, ex.getMessage());
                    return chain.filter(exchange);
                });
    }

    /**
     * 调用 Lua 脚本尝试获取令牌
     */
    private Mono<Long> tryAcquire(String key, long nowMs, int capacity, double refillRate) {
        List<String> keys = Collections.singletonList(key);
        List<String> args = List.of(
                String.valueOf(nowMs),
                String.valueOf(capacity),
                String.valueOf(refillRate)
        );
        return redisTemplate.execute(tokenBucketScript, keys, args)
                .next()
                .defaultIfEmpty(1L);
    }

    /**
     * 加载限流配置：本地缓存 → Redis → 默认值
     */
    private Mono<CachedConfig> loadConfig() {
        CachedConfig cached = configCache.get();
        long now = System.currentTimeMillis();
        if (cached != null && (now - cached.timestamp) < properties.getConfigCacheSeconds() * 1000L) {
            return Mono.just(cached);
        }

        return redisTemplate.opsForValue().get(KEY_GLOBAL_QPS)
                .flatMap(globalQpsStr -> redisTemplate.opsForValue().get(KEY_USER_QPS)
                        .map(userQpsStr -> buildConfig(globalQpsStr, userQpsStr))
                        .defaultIfEmpty(buildConfig(globalQpsStr, null)))
                .defaultIfEmpty(buildConfig(null, null))
                .doOnNext(cfg -> configCache.set(cfg));
    }

    private CachedConfig buildConfig(String globalQpsStr, String userQpsStr) {
        int globalQps = parseOrDefault(globalQpsStr, properties.getDefaultGlobalQps());
        int userQps = parseOrDefault(userQpsStr, properties.getDefaultUserQps());
        return new CachedConfig(globalQps, userQps, System.currentTimeMillis());
    }

    private int parseOrDefault(String value, int defaultValue) {
        if (!StringUtils.hasText(value)) return defaultValue;
        try {
            int v = Integer.parseInt(value);
            return v > 0 ? v : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 客户端标识：优先从请求头取 X-Emp-Id（已认证用户），否则用客户端 IP
     */
    private String resolveClientId(ServerHttpRequest request) {
        String empId = request.getHeaders().getFirst("X-Emp-Id");
        if (StringUtils.hasText(empId) && !"null".equals(empId)) {
            return "emp:" + empId;
        }
        return "ip:" + getClientIp(request);
    }

    private String getClientIp(ServerHttpRequest request) {
        String ip = request.getHeaders().getFirst("X-Forwarded-For");
        if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
            int comma = ip.indexOf(',');
            return comma > 0 ? ip.substring(0, comma).trim() : ip.trim();
        }
        ip = request.getHeaders().getFirst("X-Real-IP");
        if (StringUtils.hasText(ip)) return ip;
        InetSocketAddress remoteAddress = request.getRemoteAddress();
        return remoteAddress != null ? remoteAddress.getAddress().getHostAddress() : "unknown";
    }

    private Mono<Void> reject(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().add("Content-Type", "application/json;charset=UTF-8");
        response.getHeaders().add("Retry-After", "1");
        String body = "{\"code\":429,\"message\":\"" + message + "\",\"data\":null}";
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8))));
    }

    @Override
    public int getOrder() {
        // 先于 JwtAuthFilter(-100) 执行，保护认证过滤器
        return -200;
    }

    /** 配置缓存载体 */
    private record CachedConfig(int globalQps, int userQps, long timestamp) {}
}
