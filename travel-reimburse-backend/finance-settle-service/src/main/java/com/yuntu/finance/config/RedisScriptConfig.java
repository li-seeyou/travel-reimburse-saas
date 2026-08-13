package com.yuntu.finance.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

/**
 * Redis Lua 脚本预加载配置（P1-2）
 * <p>
 * 启动时加载 finance-settle-service 用到的所有 Lua 脚本，
 * 避免每次请求都传脚本体，提升性能（与 gateway-service 一致做法）。
 * <p>
 * 当前加载：
 * <ul>
 *   <li>budget_deduct.lua       — 预算扣减原子操作</li>
 *   <li>bank_balance_deduct.lua — 银行卡余额扣减原子操作</li>
 * </ul>
 * <p>
 * 返回 String 类型：Lua 返回 "-1"/"-2" 表示失败，其他为剩余余额字符串。
 */
@Configuration
public class RedisScriptConfig {

    /**
     * 预算扣减 Lua 脚本
     * <p>
     * 入参：KEYS[1]=预算剩余 key, ARGV[1]=扣减金额, ARGV[2]=初始余额, ARGV[3]=TTL 秒
     * 返回：剩余余额字符串 或 "-1"(余额不足) / "-2"(金额非法)
     */
    @Bean
    public DefaultRedisScript<String> budgetDeductScript() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/budget_deduct.lua")));
        script.setResultType(String.class);
        return script;
    }

    /**
     * 银行卡余额扣减 Lua 脚本
     * <p>
     * 入参：KEYS[1]=银行卡余额 key, ARGV[1]=扣减金额, ARGV[2]=初始余额, ARGV[3]=TTL 秒
     * 返回：剩余余额字符串 或 "-1"(余额不足) / "-2"(金额非法)
     */
    @Bean
    public DefaultRedisScript<String> bankBalanceDeductScript() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/bank_balance_deduct.lua")));
        script.setResultType(String.class);
        return script;
    }
}
