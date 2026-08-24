import request from '@/utils/request'

/**
 * 首页仪表盘API - 根据角色调用不同的后端服务
 * GET 请求统一加 _t 时间戳，防止浏览器缓存导致首页待办/数据不刷新
 */

// 获取员工首页数据
export function getEmployeeDashboard() {
  return request({
    url: '/expense-core-service/dashboard/employee',
    method: 'get',
    params: { _t: Date.now() }
  })
}

// 获取部门主管首页数据
export function getDeptManagerDashboard() {
  return request({
    url: '/audit-flow-service/dashboard/deptManager',
    method: 'get',
    params: { _t: Date.now() }
  })
}

// 获取财务首页数据
export function getFinanceDashboard() {
  return request({
    url: '/finance-settle-service/dashboard/finance',
    method: 'get',
    params: { _t: Date.now() }
  })
}

// 获取企业管理员首页数据
export function getEnterpriseAdminDashboard() {
  return request({
    url: '/tenant-user-service/dashboard/enterpriseAdmin',
    method: 'get',
    params: { _t: Date.now() }
  })
}

// 获取平台管理员首页数据
export function getPlatformAdminDashboard() {
  return request({
    url: '/tenant-user-service/dashboard/platformAdmin',
    method: 'get',
    params: { _t: Date.now() }
  })
}

// 标记单条通知已读
export function markNotifRead(id) {
  return request({
    url: '/tenant-user-service/dashboard/notification/' + id + '/read',
    method: 'put'
  })
}

// 标记所有通知已读
export function markAllNotifRead() {
  return request({
    url: '/tenant-user-service/dashboard/notification/read-all',
    method: 'put'
  })
}
