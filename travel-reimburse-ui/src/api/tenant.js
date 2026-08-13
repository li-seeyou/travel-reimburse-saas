import request from '@/utils/request'

// ========== 租户管理（tenant-user-service 提供）==========

// 租户列表
export function getTenantList(params) {
  return request({
    url: '/tenant-user-service/tenant/list',
    method: 'get',
    params
  })
}

// 获取所有租户
export function getAllTenants() {
  return request({
    url: '/tenant-user-service/tenant/all',
    method: 'get'
  })
}

// 新增租户
export function addTenant(data) {
  return request({
    url: '/tenant-user-service/tenant',
    method: 'post',
    data
  })
}

// 修改租户
export function updateTenant(data) {
  return request({
    url: '/tenant-user-service/tenant',
    method: 'put',
    data
  })
}

// 删除租户（逻辑删除）
export function deleteTenant(tenantId) {
  return request({
    url: `/tenant-user-service/tenant/${tenantId}`,
    method: 'delete'
  })
}

// 启用租户
export function enableTenant(tenantId) {
  return request({
    url: `/tenant-user-service/tenant/${tenantId}/enable`,
    method: 'put'
  })
}

// 冻结租户
export function freezeTenant(tenantId) {
  return request({
    url: `/tenant-user-service/tenant/${tenantId}/freeze`,
    method: 'put'
  })
}

// 获取全局参数配置
export function getGlobalConfig() {
  return request({
    url: '/tenant-user-service/tenant/config/global',
    method: 'get'
  })
}

// 修改全局参数
export function updateGlobalConfig(params) {
  return request({
    url: '/tenant-user-service/tenant/config/global',
    method: 'put',
    params
  })
}
