package com.yuntu.common.utils;

import com.yuntu.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 分布式锁工具类（基于 Redisson 实现）
 * <p>
 * 实现原理：
 *  1. 加锁：{@link RLock#tryLock(long, long, TimeUnit)} waitTime=0 即非阻塞获取；
 *     底层 Lua 脚本 hash 结构记录重入计数与持有线程 ID。
 *  2. 释放：{@link RLock#unlock()} 由 Redisson 内部 Lua 脚本校验持有者后递减计数。
 *  3. 锁自动过期：通过 leaseTime 控制（默认 30s），与原 SETNX+Lua 实现保持一致行为。
 * <p>
 * 使用场景：
 *  - 资金类业务（付款、关账）防止并发重复操作
 *  - 银行回调幂等处理防止重复消费
 * <p>
 * 相比早期 SETNX+Lua 实现的优势：
 *  - 支持同一线程可重入（RLock 内部维护重入计数）
 *  - 提供更完善的锁状态查询 API（isLocked/isHeldByCurrentThread 等）
 *  - 由 Redisson 统一管理连接池与编解码
 */
@Slf4j
@Component
public class DistributedLock {

    private final RedissonClient redissonClient;

    /** 默认锁过期时间（毫秒），30 秒；与原实现保持一致 */
    private static final long DEFAULT_LEASE_MS = 30_000L;

    /** 非阻塞获取锁的等待时间（毫秒） */
    private static final long NO_WAIT_MS = 0L;

    public DistributedLock(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    /**
     * 带锁执行（无返回值）
     *
     * @param lockKey 锁 key
     * @param action  业务逻辑
     * @throws BusinessException 获取锁失败时抛出
     */
    public void execute(String lockKey, Runnable action) {
        executeWithLock(lockKey, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 带锁执行（有返回值）
     *
     * @param lockKey  锁 key
     * @param supplier 业务逻辑
     * @return 业务返回值
     * @throws BusinessException 获取锁失败时抛出
     */
    public <T> T executeWithLock(String lockKey, Supplier<T> supplier) {
        return executeWithLock(lockKey, DEFAULT_LEASE_MS, supplier);
    }

    /**
     * 带锁执行（自定义过期时间）
     *
     * @param lockKey  锁 key
     * @param leaseMs  锁过期时间（毫秒）
     * @param supplier 业务逻辑
     * @return 业务返回值
     */
    public <T> T executeWithLock(String lockKey, long leaseMs, Supplier<T> supplier) {
        RLock lock = redissonClient.getLock(lockKey);
        boolean acquired;
        try {
            acquired = lock.tryLock(NO_WAIT_MS, leaseMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("获取分布式锁被中断 key=" + lockKey);
        }

        if (!acquired) {
            log.warn("[分布式锁] 获取锁失败 key={}", lockKey);
            throw new BusinessException("操作正在处理中，请勿重复提交");
        }

        try {
            log.debug("[分布式锁] 获取锁成功 key={}", lockKey);
            return supplier.get();
        } finally {
            // 只释放当前线程持有的锁，避免误释放
            if (lock.isHeldByCurrentThread()) {
                try {
                    lock.unlock();
                    log.debug("[分布式锁] 释放锁成功 key={}", lockKey);
                } catch (IllegalMonitorStateException e) {
                    // 锁已过期或被强制释放，忽略
                    log.warn("[分布式锁] 释放锁时锁已失效 key={}", lockKey);
                }
            } else {
                log.warn("[分布式锁] 当前线程未持有锁，跳过释放 key={}", lockKey);
            }
        }
    }

    /**
     * 尝试获取锁（手动控制，需调用方自行释放）
     * <p>
     * 返回的 lockValue 仅作为获取成功的凭证，Redisson 的锁释放基于线程持有判定，
     * 调用方需在同一线程内配对调用 {@link #unlock(String, String)}。
     *
     * @param lockKey 锁 key
     * @return 获取成功返回锁凭证 token，失败返回 null
     */
    public String tryLock(String lockKey) {
        return tryLock(lockKey, DEFAULT_LEASE_MS);
    }

    /**
     * 尝试获取锁（自定义过期时间）
     *
     * @param lockKey 锁 key
     * @param leaseMs 锁过期时间（毫秒）
     * @return 获取成功返回锁凭证 token，失败返回 null
     */
    public String tryLock(String lockKey, long leaseMs) {
        RLock lock = redissonClient.getLock(lockKey);
        try {
            boolean acquired = lock.tryLock(NO_WAIT_MS, leaseMs, TimeUnit.MILLISECONDS);
            if (acquired) {
                return UUID.randomUUID().toString();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("获取分布式锁被中断 key=" + lockKey);
        }
        return null;
    }

    /**
     * 释放锁（与 tryLock 配对使用，须在同一线程调用）
     *
     * @param lockKey   锁 key
     * @param lockValue tryLock 返回的锁凭证
     */
    public void unlock(String lockKey, String lockValue) {
        if (lockValue == null) return;
        RLock lock = redissonClient.getLock(lockKey);
        if (lock.isHeldByCurrentThread()) {
            try {
                lock.unlock();
            } catch (IllegalMonitorStateException e) {
                log.warn("[分布式锁] 释放锁时锁已失效 key={}", lockKey);
            }
        }
    }

    /**
     * 构建锁 key（统一前缀规范）
     */
    public static String buildKey(String namespace, String... parts) {
        StringBuilder sb = new StringBuilder("lock:").append(namespace);
        for (String part : parts) {
            sb.append(":").append(part);
        }
        return sb.toString();
    }
}
