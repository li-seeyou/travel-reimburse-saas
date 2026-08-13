import request from '@/utils/request'

// 获取菜单列表
export function getMenuList() {
  return request({
    url: '/tenant-user-service/menu/list',
    method: 'get'
  })
}

// 获取权限树
export function getPermissionTree() {
  return request({
    url: '/tenant-user-service/menu/permission/tree',
    method: 'get'
  })
}

// 新增权限
export function addPermission(data) {
  return request({
    url: '/tenant-user-service/permission',
    method: 'post',
    data
  })
}

// 修改权限
export function updatePermission(data) {
  return request({
    url: '/tenant-user-service/permission',
    method: 'put',
    data
  })
}

// 删除权限
export function deletePermission(id) {
  return request({
    url: `/tenant-user-service/permission/${id}`,
    method: 'delete'
  })
}

// 获取角色列表
export function getRoleList(params) {
  return request({
    url: '/tenant-user-service/role/list',
    method: 'get',
    params
  })
}

// 新增角色
export function addRole(data) {
  return request({
    url: '/tenant-user-service/role',
    method: 'post',
    data
  })
}

// 修改角色
export function updateRole(data) {
  return request({
    url: '/tenant-user-service/role',
    method: 'put',
    data
  })
}

// 删除角色
export function deleteRole(id) {
  return request({
    url: `/tenant-user-service/role/${id}`,
    method: 'delete'
  })
}

// 分配权限
export function assignPermissions(roleId, permIds) {
  return request({
    url: '/tenant-user-service/role/assign',
    method: 'post',
    data: { roleId, permIds }
  })
}
