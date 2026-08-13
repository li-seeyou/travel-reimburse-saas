-- ============================================================
-- 令牌桶限流 Lua 脚本（原子操作）
-- ============================================================
--
-- 算法说明：
--   1. 每个限流维度（全局/用户/IP）对应一个桶
--   2. 桶容量 = QPS（每秒最大请求数）
--   3. 补充速率 = QPS / 1000（每毫秒补充多少令牌）
--   4. 请求到达时：补充令牌 → 判断是否 >= 1 → 消耗 1 个 → 放行/拒绝
--
-- 入参：
--   KEYS[1] = 限流 key（如 rate_limit:global 或 rate_limit:user:10001）
--   ARGV[1] = 当前时间戳（毫秒）
--   ARGV[2] = 桶容量（capacity = QPS）
--   ARGV[3] = 补充速率（refillRate = QPS / 1000，每毫秒补充令牌数）
--
-- 返回：
--   1 = 放行
--   0 = 拒绝（限流）
--
-- 为什么用 Lua：
--   读 → 计算 → 写 三步必须原子，否则并发下桶状态会错乱
-- ============================================================

local key = KEYS[1]
local now = tonumber(ARGV[1])
local capacity = tonumber(ARGV[2])
local refillRate = tonumber(ARGV[3])

-- 读取桶当前状态：tokens（剩余令牌）+ ts（上次更新时间）
local data = redis.call('hmget', key, 'tokens', 'ts')
local tokens = tonumber(data[1])
local lastTs = tonumber(data[2])

-- 首次初始化：桶满
if tokens == nil then
    tokens = capacity
    lastTs = now
end

-- 按时间差补充令牌（不超过容量）
local elapsed = math.max(0, now - lastTs)
local refilled = elapsed * refillRate
tokens = math.min(capacity, tokens + refilled)

-- 判断 + 消耗
local allowed = 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
end

-- 写回桶状态，3 秒过期（无请求时自动清理，避免 key 堆积）
redis.call('hmset', key, 'tokens', tokens, 'ts', now)
redis.call('pexpire', key, 3000)

return allowed
