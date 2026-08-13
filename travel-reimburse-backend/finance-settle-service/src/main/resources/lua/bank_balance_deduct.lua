-- ============================================================
-- 银行卡余额扣减 Lua 脚本（原子操作）
-- ============================================================
--
-- 解决问题：
--   银行付款回调并发执行时，「检查余额 → 扣减」两步必须原子。
--   原 SQL `UPDATE ... WHERE balance >= ?` 已是 DB 行锁原子，
--   但引入 Redis Lua 后：
--     1) 减少高频付款场景下 DB 行锁争用（Redis 单线程串行化）
--     2) 提供与预算扣减一致的统一原子原语
--     3) Redis 不可用时降级回 DB 条件 UPDATE，保持原有原子性
--
-- 入参：
--   KEYS[1] = 银行卡余额 key（如 bank:balance:1）
--   ARGV[1] = 扣减金额（字符串，保留 2 位小数）
--   ARGV[2] = 初始余额（DB 加载，仅当 key 不存在时使用）
--   ARGV[3] = TTL 秒数
--
-- 返回：
--   >=0 字符串 = 成功，返回剩余余额
--   "-1"      = 余额不足
--   "-2"      = 金额非法
--
-- 配套：
--   - RedisScriptConfig 预加载
--   - FinancePaymentService.tryDeductBankBalance 调用
--   - DB 侧同步条件 UPDATE 兜底（affected==0 时记录告警）
-- ============================================================

local key = KEYS[1]
local amount = tonumber(ARGV[1])
local initBalance = tonumber(ARGV[2])
local ttl = tonumber(ARGV[3])

if amount == nil or amount <= 0 then
    return "-2"
end

local current = redis.call('GET', key)
if not current then
    if initBalance == nil or initBalance < 0 then
        return "-1"
    end
    current = string.format("%.2f", initBalance)
    redis.call('SET', key, current)
    redis.call('EXPIRE', key, ttl)
end

local balance = tonumber(current)
if balance == nil then
    return "-1"
end

if balance < amount then
    return "-1"
end

local remaining = balance - amount
local remainingStr = string.format("%.2f", remaining)
redis.call('SET', key, remainingStr)
redis.call('EXPIRE', key, ttl)

return remainingStr
