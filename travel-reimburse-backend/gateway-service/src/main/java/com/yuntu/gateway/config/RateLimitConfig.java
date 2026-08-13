package com.yuntu.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

/**
 * 限流相关 Redis 配置
 * <p>
 * - ReactiveStringRedisTemplate：WebFlux 环境下的 Redis 操作
 * - tokenBucketScript：加载 lua/token_bucket.lua，限流过滤器调用
 */
@Configuration
public class RateLimitConfig {

    /**
     * Reactive Redis 模板（String 编码）
     */
    @Bean
    public ReactiveStringRedisTemplate reactiveStringRedisTemplate(ReactiveRedisConnectionFactory factory) {
        return new ReactiveStringRedisTemplate(factory);
    }

    /**
     * 令牌桶 Lua 脚本（启动时加载，避免每次请求都传脚本）
     * <p>
     * 返回 Long：1=放行 0=拒绝
     */
    @Bean
    public DefaultRedisScript<Long> tokenBucketScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/token_bucket.lua")));
        script.setResultType(Long.class);
        return script;
    }
}
