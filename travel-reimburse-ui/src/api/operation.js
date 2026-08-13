import request from '@/utils/request'

// ========== 网关配置 ==========
export function getGatewayConfig() {
  return request({
    url: '/tenant-user-service/operation/gateway/config',
    method: 'get'
  })
}

export function updateGatewayConfig(data) {
  return request({
    url: '/tenant-user-service/operation/gateway/config',
    method: 'put',
    data
  })
}

// ========== MQ 队列 ==========
export function getMqStats() {
  return request({
    url: '/tenant-user-service/operation/mq/stats',
    method: 'get'
  })
}

export function clearDeadLetter() {
  return request({
    url: '/tenant-user-service/operation/mq/dead-letter/clear',
    method: 'post'
  })
}

// ========== 定时任务 ==========
export function getJobs() {
  return request({
    url: '/tenant-user-service/operation/jobs',
    method: 'get'
  })
}

export function toggleJob(jobKey, enabled) {
  return request({
    url: `/tenant-user-service/operation/jobs/${jobKey}/toggle`,
    method: 'put',
    params: { enabled }
  })
}

export function runJob(jobKey) {
  return request({
    url: `/tenant-user-service/operation/jobs/${jobKey}/run`,
    method: 'post'
  })
}

// ========== 缓存 ==========
export function getCacheStats() {
  return request({
    url: '/tenant-user-service/operation/cache/stats',
    method: 'get'
  })
}

export function clearCache() {
  return request({
    url: '/tenant-user-service/operation/cache/clear',
    method: 'post'
  })
}

// ========== 操作日志 ==========
export function getOperationLogs() {
  return request({
    url: '/tenant-user-service/operation/logs',
    method: 'get'
  })
}

export function refreshLogs() {
  return request({
    url: '/tenant-user-service/operation/logs/refresh',
    method: 'post'
  })
}
