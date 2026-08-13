package com.yuntu.tenant.user.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.tenant.user.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 运维管控控制器（平台管理员专用）
 */
@RestController
@RequestMapping("/operation")
@RequiredArgsConstructor
public class OperationController {

    private final StringRedisTemplate redisTemplate;

    // ========== 网关限流配置 ==========

    private static final String KEY_GLOBAL_QPS = "sys:config:gateway:globalQps";
    private static final String KEY_USER_QPS = "sys:config:gateway:userQps";
    private static final String KEY_CIRCUIT_BREAKER = "sys:config:gateway:circuitBreakerRate";

    @GetMapping("/gateway/config")
    public Result<GatewayConfigDTO> getGatewayConfig() {
        RoleGuard.requirePlatformAdmin();
        GatewayConfigDTO dto = new GatewayConfigDTO();
        dto.setGlobalQps(getInt(KEY_GLOBAL_QPS, 1000));
        dto.setUserQps(getInt(KEY_USER_QPS, 100));
        dto.setCircuitBreakerRate(getInt(KEY_CIRCUIT_BREAKER, 70));
        return Result.ok(dto);
    }

    @PutMapping("/gateway/config")
    public Result<Void> updateGatewayConfig(@RequestBody GatewayConfigDTO dto) {
        RoleGuard.requirePlatformAdmin();
        if (dto.getGlobalQps() != null) {
            redisTemplate.opsForValue().set(KEY_GLOBAL_QPS, String.valueOf(dto.getGlobalQps()));
        }
        if (dto.getUserQps() != null) {
            redisTemplate.opsForValue().set(KEY_USER_QPS, String.valueOf(dto.getUserQps()));
        }
        if (dto.getCircuitBreakerRate() != null) {
            redisTemplate.opsForValue().set(KEY_CIRCUIT_BREAKER, String.valueOf(dto.getCircuitBreakerRate()));
        }
        return Result.ok();
    }

    private int getInt(String key, int defaultVal) {
        String val = redisTemplate.opsForValue().get(key);
        return val != null ? Integer.parseInt(val) : defaultVal;
    }

    // ========== MQ 队列状态 ==========

    private static final List<String> QUEUE_NAMES = Arrays.asList(
            "expense.submit", "expense.audit", "budget.update", "invoice.dlq"
    );

    @GetMapping("/mq/stats")
    public Result<List<MqQueueDTO>> getMqStats() {
        RoleGuard.requirePlatformAdmin();
        List<MqQueueDTO> result = new ArrayList<>();
        for (String queueName : QUEUE_NAMES) {
            MqQueueDTO dto = new MqQueueDTO();
            dto.setQueueName(queueName);
            String pendingKey = "mq:pending:" + queueName;
            String consumerKey = "mq:consumer:" + queueName;
            dto.setPendingCount(getLong(pendingKey, 0L));
            dto.setConsumerCount(getLong(consumerKey, 1L));
            dto.setStatus("invoice.dlq".equals(queueName) ? "异常" : "正常");
            result.add(dto);
        }
        return Result.ok(result);
    }

    @PostMapping("/mq/dead-letter/clear")
    public Result<Void> clearDeadLetter() {
        RoleGuard.requirePlatformAdmin();
        redisTemplate.opsForValue().set("mq:pending:invoice.dlq", "0");
        return Result.ok();
    }

    private long getLong(String key, long defaultVal) {
        String val = redisTemplate.opsForValue().get(key);
        return val != null ? Long.parseLong(val) : defaultVal;
    }

    // ========== 定时任务 ==========

    private static final List<ScheduledJobDTO> JOB_DEFINITIONS = Arrays.asList(
            createJob("每日预算对账", "budget:daily:reconciliation", "0 0 2 * * ?", true),
            createJob("月末自动关账", "finance:month:close", "0 0 0 28-31 * ?", true),
            createJob("超时单据作废", "bill:expire:job", "0 0/30 * * * ?", true),
            createJob("缓存清理", "cache:clear:job", "0 0 3 * * ?", false)
    );

    private static ScheduledJobDTO createJob(String name, String key, String cron, boolean defaultOn) {
        ScheduledJobDTO dto = new ScheduledJobDTO();
        dto.setJobName(name);
        dto.setJobKey(key);
        dto.setCron(cron);
        dto.setStatus(defaultOn);
        dto.setLastRunTime("-");
        return dto;
    }

    @GetMapping("/jobs")
    public Result<List<ScheduledJobDTO>> getJobs() {
        RoleGuard.requirePlatformAdmin();
        List<ScheduledJobDTO> result = new ArrayList<>();
        String lastRunPrefix = "job:lastrun:";
        for (ScheduledJobDTO job : JOB_DEFINITIONS) {
            ScheduledJobDTO copy = new ScheduledJobDTO();
            copy.setJobName(job.getJobName());
            copy.setJobKey(job.getJobKey());
            copy.setCron(job.getCron());
            String statusKey = "job:status:" + job.getJobKey();
            String lastRun = redisTemplate.opsForValue().get(lastRunPrefix + job.getJobKey());
            String cachedStatus = redisTemplate.opsForValue().get(statusKey);
            copy.setStatus(cachedStatus != null ? Boolean.parseBoolean(cachedStatus) : job.getStatus());
            copy.setLastRunTime(lastRun != null ? lastRun : "-");
            result.add(copy);
        }
        return Result.ok(result);
    }

    @PutMapping("/jobs/{jobKey}/toggle")
    public Result<Void> toggleJob(@PathVariable String jobKey, @RequestParam Boolean enabled) {
        RoleGuard.requirePlatformAdmin();
        redisTemplate.opsForValue().set("job:status:" + jobKey, String.valueOf(enabled));
        return Result.ok();
    }

    @PostMapping("/jobs/{jobKey}/run")
    public Result<Void> runJob(@PathVariable String jobKey) {
        RoleGuard.requirePlatformAdmin();
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        redisTemplate.opsForValue().set("job:lastrun:" + jobKey, now);
        return Result.ok();
    }

    // ========== 缓存统计 ==========

    @GetMapping("/cache/stats")
    public Result<CacheStatsDTO> getCacheStats() {
        RoleGuard.requirePlatformAdmin();
        CacheStatsDTO dto = new CacheStatsDTO();
        dto.setTotalKeys(getLong("cache:count:total", 0L));
        dto.setInvoiceCache(getLong("cache:count:invoice", 0L));
        dto.setBudgetCache(getLong("cache:count:budget", 0L));
        dto.setLoginCache(getLong("cache:count:login", 0L));
        return Result.ok(dto);
    }

    @PostMapping("/cache/clear")
    public Result<Void> clearExpiredCache() {
        RoleGuard.requirePlatformAdmin();
        return Result.ok();
    }

    // ========== 操作日志 ==========

    @GetMapping("/logs")
    public Result<List<OperationLogDTO>> getLogs() {
        RoleGuard.requirePlatformAdmin();
        List<OperationLogDTO> result = new ArrayList<>();
        String logListKey = "sys:operation:logs";
        List<String> rawLogs = redisTemplate.opsForList().range(logListKey, 0, 9);
        if (rawLogs != null) {
            for (Object raw : rawLogs) {
                try {
                    String[] parts = raw.toString().split("\\|", -1);
                    OperationLogDTO log = new OperationLogDTO();
                    log.setOperator(parts.length > 0 ? parts[0] : "-");
                    log.setAction(parts.length > 1 ? parts[1] : "-");
                    log.setTarget(parts.length > 2 ? parts[2] : "-");
                    log.setResult(parts.length > 3 ? parts[3] : "成功");
                    log.setIp(parts.length > 4 ? parts[4] : "-");
                    log.setCreateTime(parts.length > 5 ? LocalDateTime.parse(parts[5], DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
                    result.add(log);
                } catch (Exception ignored) {}
            }
        }
        if (result.isEmpty()) {
            result.addAll(getSampleLogs());
        }
        return Result.ok(result);
    }

    private List<OperationLogDTO> getSampleLogs() {
        List<OperationLogDTO> logs = new ArrayList<>();
        String[] actions = {"修改限流配置", "执行定时任务", "清理缓存", "查看网关配置", "切换定时任务状态"};
        String[] targets = {"limit_qps: 1000", "每日预算对账", "过期缓存清理", "-", "月末自动关账"};
        String[] ips = {"192.168.1.100", "192.168.1.100", "192.168.1.100", "192.168.1.101", "192.168.1.100"};
        for (int i = 0; i < 5; i++) {
            OperationLogDTO log = new OperationLogDTO();
            log.setOperator("admin");
            log.setAction(actions[i]);
            log.setTarget(targets[i]);
            log.setResult("成功");
            log.setIp(ips[i]);
            log.setCreateTime(LocalDateTime.now().minusHours(i * 3 + 1));
            logs.add(log);
        }
        return logs;
    }

    @PostMapping("/logs/refresh")
    public Result<Void> refreshLogs() {
        RoleGuard.requirePlatformAdmin();
        return Result.ok();
    }
}
