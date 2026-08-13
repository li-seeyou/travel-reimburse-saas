-- ============================================================
-- 预算扣减 Lua 脚本（原子操作）
-- ============================================================
--
-- 解决问题：
--   预算余额的「检查 surplus >= amount → 扣减」两步必须原子，
--   否则并发付款下会出现 TOCTOU（Time-Of-Check-To-Time-Of-Use）超扣。
--   原动态计算 SUM(total_amount) WHERE status=6 无法支撑"扣减前预校验"。
--
-- 入参：
--   KEYS[1] = 预算剩余 key（如 budget:surplus:1:100:2026-08）
--   ARGV[1] = 扣减金额（字符串，保留 2 位小数，如 "100.50"）
--   ARGV[2] = 初始余额（DB 加载，仅当 key 不存在时使用，冷启动初始化）
--   ARGV[3] = TTL 秒数（如 "3600"）
--
-- 返回：
--   >=0 字符串 = 成功，返回剩余余额（保留 2 位小数）
--   "-1"      = 余额不足
--   "-2"      = 金额非法（<=0 或非数字）
--
-- 配套：
--   - RedisScriptConfig 预加载
--   - BudgetService.tryDeductBudget 调用
--   - 退款场景由 Java 侧 redisTemplate.opsForValue().increment() 回补
-- ============================================================

local key = KEYS[1]
local amount = tonumber(ARGV[1])
local initSurplus = tonumber(ARGV[2])
local ttl = tonumber(ARGV[3])

if amount == nil or amount <= 0 then
    return "-2"
end

-- 冷启动：Redis 缺失时用 DB 初始值填充（仅首次访问）
local current = redis.call('GET', key)
if not current then
    if initSurplus == nil or initSurplus < 0 then
        return "-1"
    end
    current = string.format("%.2f", initSurplus)
    redis.call('SET', key, current)
    redis.call('EXPIRE', key, ttl)
end

local surplus = tonumber(current)
if surplus == nil then
    return "-1"
end

-- 原子检查 + 扣减
if surplus < amount then
    return "-1"
end

local remaining = surplus - amount
local remainingStr = string.format("%.2f", remaining)
redis.call('SET', key, remainingStr)
redis.call('EXPIRE', key, ttl)

return remainingStr
