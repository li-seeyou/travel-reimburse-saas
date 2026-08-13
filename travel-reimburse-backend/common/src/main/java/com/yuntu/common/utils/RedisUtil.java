package com.yuntu.common.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis 操作工具类
 * <p>
 * 支持 Redis 连接失败时的优雅降级，确保业务不依赖 Redis
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisUtil {

    private final RedisTemplate<String, Object> redisTemplate;

    // ========== String 操作 ==========

    public void set(String key, Object value) {
        try {
            redisTemplate.opsForValue().set(key, value);
        } catch (Exception e) {
            log.warn("Redis set 失败，key={}, 错误={}", key, e.getMessage());
        }
    }

    public void set(String key, Object value, long timeout, TimeUnit unit) {
        try {
            redisTemplate.opsForValue().set(key, value, timeout, unit);
        } catch (Exception e) {
            log.warn("Redis set 失败，key={}, timeout={}, 错误={}", key, timeout, e.getMessage());
        }
    }

    public Object get(String key) {
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("Redis get 失败，key={}, 错误={}", key, e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String key, Class<T> clazz) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value != null && clazz.isInstance(value)) {
                return (T) value;
            }
            return null;
        } catch (Exception e) {
            log.warn("Redis get 失败，key={}, 错误={}", key, e.getMessage());
            return null;
        }
    }

    public Boolean delete(String key) {
        try {
            return redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("Redis delete 失败，key={}, 错误={}", key, e.getMessage());
            return false;
        }
    }

    public Long delete(Collection<String> keys) {
        try {
            return redisTemplate.delete(keys);
        } catch (Exception e) {
            log.warn("Redis delete 失败，keys={}, 错误={}", keys, e.getMessage());
            return 0L;
        }
    }

    public Boolean hasKey(String key) {
        try {
            return redisTemplate.hasKey(key);
        } catch (Exception e) {
            log.warn("Redis hasKey 失败，key={}, 错误={}", key, e.getMessage());
            return false;
        }
    }

    public Boolean expire(String key, long timeout, TimeUnit unit) {
        try {
            return redisTemplate.expire(key, timeout, unit);
        } catch (Exception e) {
            log.warn("Redis expire 失败，key={}, 错误={}", key, e.getMessage());
            return false;
        }
    }

    public Long getExpire(String key) {
        try {
            return redisTemplate.getExpire(key, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("Redis getExpire 失败，key={}, 错误={}", key, e.getMessage());
            return -1L;
        }
    }

    // ========== 短信验证码 ==========

    /**
     * 存储短信验证码，默认5分钟过期
     */
    public void setSmsCode(String phone, String code) {
        try {
            String key = JwtUtil.getSmsCodeKey(phone);
            redisTemplate.opsForValue().set(key, code,
                    JwtUtil.getCodeExpireTime(), TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            log.warn("Redis setSmsCode 失败，phone={}, 错误={}", phone, e.getMessage());
        }
    }

    /**
     * 获取短信验证码
     */
    public String getSmsCode(String phone) {
        try {
            String key = JwtUtil.getSmsCodeKey(phone);
            Object value = redisTemplate.opsForValue().get(key);
            return value != null ? value.toString() : null;
        } catch (Exception e) {
            log.warn("Redis getSmsCode 失败，phone={}, 错误={}", phone, e.getMessage());
            return null;
        }
    }

    /**
     * 删除短信验证码
     */
    public void deleteSmsCode(String phone) {
        try {
            String key = JwtUtil.getSmsCodeKey(phone);
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("Redis deleteSmsCode 失败，phone={}, 错误={}", phone, e.getMessage());
        }
    }

    // ========== Token 黑名单 ==========

    /**
     * 将 Token 加入黑名单
     */
    public void addTokenToBlacklist(String token, long remainMs) {
        try {
            String key = "token:blacklist:" + token;
            redisTemplate.opsForValue().set(key, "1", remainMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            log.warn("Redis addTokenToBlacklist 失败，错误={}", e.getMessage());
        }
    }

    /**
     * 检查 Token 是否在黑名单中
     */
    public boolean isTokenBlacklisted(String token) {
        try {
            String key = "token:blacklist:" + token;
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.warn("Redis isTokenBlacklisted 失败，错误={}", e.getMessage());
            return false;
        }
    }

    // ========== 部门/员工热点数据缓存 ==========

    private static final String DEPT_KEY = "cache:dept:";
    private static final String EMP_KEY = "cache:emp:";

    public void cacheDepartment(Long tenantId, Long deptId, Object data) {
        try {
            String key = DEPT_KEY + tenantId + ":" + deptId;
            redisTemplate.opsForValue().set(key, data, 10, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("Redis cacheDepartment 失败，错误={}", e.getMessage());
        }
    }

    public Object getCachedDepartment(Long tenantId, Long deptId) {
        try {
            String key = DEPT_KEY + tenantId + ":" + deptId;
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("Redis getCachedDepartment 失败，错误={}", e.getMessage());
            return null;
        }
    }

    public void cacheEmployee(Long tenantId, Long empId, Object data) {
        try {
            String key = EMP_KEY + tenantId + ":" + empId;
            redisTemplate.opsForValue().set(key, data, 10, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("Redis cacheEmployee 失败，错误={}", e.getMessage());
        }
    }

    public Object getCachedEmployee(Long tenantId, Long empId) {
        try {
            String key = EMP_KEY + tenantId + ":" + empId;
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("Redis getCachedEmployee 失败，错误={}", e.getMessage());
            return null;
        }
    }

    public void evictEmployeeCache(Long tenantId, Long empId) {
        try {
            String key = EMP_KEY + tenantId + ":" + empId;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("Redis evictEmployeeCache 失败，错误={}", e.getMessage());
        }
    }

    // ========== 预算预扣缓存（Phase 4 预留） ==========

    private static final String BUDGET_KEY = "budget:surplus:";

    public void cacheBudgetSurplus(Long tenantId, Long deptId, String month, String surplus) {
        try {
            String key = BUDGET_KEY + tenantId + ":" + deptId + ":" + month;
            redisTemplate.opsForValue().set(key, surplus, 1, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Redis cacheBudgetSurplus 失败，错误={}", e.getMessage());
        }
    }

    public String getBudgetSurplus(Long tenantId, Long deptId, String month) {
        try {
            String key = BUDGET_KEY + tenantId + ":" + deptId + ":" + month;
            Object value = redisTemplate.opsForValue().get(key);
            return value != null ? value.toString() : null;
        } catch (Exception e) {
            log.warn("Redis getBudgetSurplus 失败，错误={}", e.getMessage());
            return null;
        }
    }

    // ========== 发票查重缓存（Phase 3 预留） ==========

    private static final String INVOICE_KEY = "invoice:dedup:";

    /**
     * 发票查重 Key：租户ID + 发票代码 + 发票号码 + 报销单ID
     */
    public void addInvoiceDedup(Long tenantId, String invoiceCode, String invoiceNo, Long billId) {
        try {
            String key = INVOICE_KEY + tenantId + ":" + invoiceCode + ":" + invoiceNo + ":" + billId;
            redisTemplate.opsForSet().add(key, billId.toString());
            redisTemplate.expire(key, 30, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("Redis addInvoiceDedup 失败，错误={}", e.getMessage());
        }
    }

    public Boolean isInvoiceDuplicated(Long tenantId, String invoiceCode, String invoiceNo, Long billId) {
        try {
            String key = INVOICE_KEY + tenantId + ":" + invoiceCode + ":" + invoiceNo + ":" + billId;
            return redisTemplate.opsForSet().isMember(key, billId.toString());
        } catch (Exception e) {
            log.warn("Redis isInvoiceDuplicated 失败，错误={}", e.getMessage());
            return false;
        }
    }

    public void removeInvoiceDedup(Long tenantId, String invoiceCode, String invoiceNo, Long billId) {
        try {
            String key = INVOICE_KEY + tenantId + ":" + invoiceCode + ":" + invoiceNo + ":" + billId;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("Redis removeInvoiceDedup 失败，错误={}", e.getMessage());
        }
    }
}
