package com.yuntu.common.config;

import lombok.extern.slf4j.Slf4j;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Redisson 客户端配置（显式声明，避免依赖 starter 自动装配）。
 * <p>
 * 历史背景：
 *  redisson-spring-boot-starter 在 Spring Boot 3.x 下对自动装配的配置前缀兼容性不一致，
 *  生产环境曾出现"Redisson 默认连 127.0.0.1:6379、连接失败、分布式锁获取静默失败"的故障，
 *  直接阻塞银行回调链路（流水未写、状态卡 PROCESSING）。
 *  这里显式构造 RedissonClient，统一从 spring.data.redis.* 读配置，避免再次踩坑。
 * <p>
 * 注意：
 *  - address 必须带协议前缀 redis://（单节点模式）
 *  - password 可为空字符串，但 setPassword(null) 与 setPassword("") 行为不同，统一用字符串
 *  - 单例 Bean，由 Spring 容器管理生命周期，shutdown 由 destroyMethod 兜底
 */
@Slf4j
@Configuration
public class RedissonConfig {

    @Value("${spring.data.redis.host:127.0.0.1}")
    private String host;

    @Value("${spring.data.redis.port:6379}")
    private int port;

    @Value("${spring.data.redis.password:}")
    private String password;

    @Value("${spring.data.redis.database:0}")
    private int database;

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient() {
        Config config = new Config();
        String address = "redis://" + host + ":" + port;
        config.useSingleServer()
                .setAddress(address)
                .setDatabase(database)
                .setPassword(password.isEmpty() ? null : password)
                .setConnectTimeout(3000)
                .setTimeout(3000)
                .setRetryAttempts(2);
        RedissonClient client = Redisson.create(config);
        log.info("[Redisson] 客户端初始化完成 | address={} | database={}", address, database);
        return client;
    }
}
