import request from '@/utils/request'

/**
 * 首页仪表盘API - 根据角色调用不同的后端服务
 */

// 获取员工首页数据
export function getEmployeeDashboard() {
  return request({
    url: '/expense-core-service/dashboard/employee',
    method: 'get'
  })
}

// 获取部门主管首页数据
export function getDeptManagerDashboard() {
  return request({
    url: '/audit-flow-service/dashboard/deptManager',
    method: 'get'
  })
}

// 获取财务首页数据
export function getFinanceDashboard() {
  return request({
    url: '/finance-settle-service/dashboard/finance',
    method: 'get'
  })
}

// 获取企业管理员首页数据
export function getEnterpriseAdminDashboard() {
  return request({
    url: '/tenant-user-service/dashboard/enterpriseAdmin',
    method: 'get'
  })
}

// 获取平台管理员首页数据
export function getPlatformAdminDashboard() {
  return request({
    url: '/tenant-user-service/dashboard/platformAdmin',
    method: 'get'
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
