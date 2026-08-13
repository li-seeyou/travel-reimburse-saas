package com.yuntu.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 限流配置属性
 * <p>
 * 对应 application.yml 中的 rate-limit 配置项
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "rate-limit")
public class RateLimitProperties {

    /** 限流开关 */
    private boolean enabled = true;

    /** 全局限流 QPS 兜底默认值 */
    private int defaultGlobalQps = 1000;

    /** 单用户/IP 限流 QPS 兜底默认值 */
    private int defaultUserQps = 100;

    /** 配置本地缓存时间（秒） */
    private int configCacheSeconds = 5;

    /** 限流 key 前缀 */
    private String keyPrefix = "rate_limit:";

    /** 白名单路径 */
    private List<String> whiteList = new ArrayList<>();
}
