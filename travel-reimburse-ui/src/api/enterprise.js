import request from '@/utils/request'

// 部门列表
export function getDepartmentList(params) {
  return request({
    url: '/tenant-user-service/department/list',
    method: 'get',
    params
  })
}

// 获取部门树
export function getDepartmentTree(tenantId) {
  return request({
    url: '/tenant-user-service/department/tree',
    method: 'get',
    params: { tenantId }
  })
}

// 新增部门
export function addDepartment(data) {
  return request({
    url: '/tenant-user-service/department',
    method: 'post',
    data
  })
}

// 修改部门
export function updateDepartment(data) {
  return request({
    url: '/tenant-user-service/department',
    method: 'put',
    data
  })
}

// 删除部门
export function deleteDepartment(id) {
  return request({
    url: `/tenant-user-service/department/${id}`,
    method: 'delete'
  })
}

// 员工列表
export function getEmployeeList(params) {
  return request({
    url: '/tenant-user-service/employee/list',
    method: 'get',
    params
  })
}

// 新增员工
export function addEmployee(data) {
  return request({
    url: '/tenant-user-service/employee',
    method: 'post',
    data
  })
}

// 修改员工
export function updateEmployee(data) {
  return request({
    url: '/tenant-user-service/employee',
    method: 'put',
    data
  })
}

// 删除员工
export function deleteEmployee(id) {
  return request({
    url: `/tenant-user-service/employee/${id}`,
    method: 'delete'
  })
}

// 重置密码
export function resetEmployeePassword(id) {
  return request({
    url: `/tenant-user-service/employee/${id}/resetPassword`,
    method: 'put'
  })
}

// 启用/禁用员工
export function toggleEmployeeStatus(id, status) {
  return request({
    url: `/tenant-user-service/employee/${id}/status`,
    method: 'put',
    data: { status }
  })
}

// 获取角色列表
export function getRoleList(params) {
  return request({
    url: '/tenant-user-service/role/all',
    method: 'get',
    params
  })
}

// 获取预算列表
export function getBudgetList(params) {
  return request({
    url: '/finance-settle-service/budget/list',
    method: 'get',
    params
  })
}

// 新增/修改预算
export function saveBudget(data) {
  return request({
    url: '/finance-settle-service/budget',
    method: 'post',
    data
  })
}

// 获取当前部门预算（用于部门主管查看）
export function getMyDeptBudget(params) {
  return request({
    url: '/finance-settle-service/budget/my-dept',
    method: 'get',
    params
  })
}

// 获取审批规则列表
export function getApprovalRuleList(params) {
  return request({
    url: '/audit-flow-service/rule/list',
    method: 'get',
    params
  })
}

// 保存审批规则
export function saveApprovalRule(data) {
  return request({
    url: '/audit-flow-service/rule',
    method: 'post',
    data
  })
}

// 删除审批规则
export function deleteApprovalRule(id) {
  return request({
    url: `/audit-flow-service/rule/${id}`,
    method: 'delete'
  })
}

// ==================== 企业管理员视角单据查询 ====================

// 企业维度：出差申请列表（全员）
export function getEnterpriseTravelPage(params) {
  return request({
    url: '/expense-core-service/enterprise/expense/travel/page',
    method: 'get',
    params
  })
}

// 企业维度：出差申请详情
export function getEnterpriseTravelById(id) {
  return request({
    url: `/expense-core-service/enterprise/expense/travel/${id}`,
    method: 'get'
  })
}

// 企业维度：报销单列表（全员）
export function getEnterpriseBillPage(params) {
  return request({
    url: '/expense-core-service/enterprise/expense/bill/page',
    method: 'get',
    params
  })
}

// 企业维度：报销单详情
export function getEnterpriseBillById(id) {
  return request({
    url: `/expense-core-service/enterprise/expense/bill/${id}`,
    method: 'get'
  })
}

// 企业维度：付款台账列表（全员）
export function getEnterprisePaymentPage(params) {
  return request({
    url: '/finance-settle-service/enterprise/payment/page',
    method: 'get',
    params
  })
}

// 报销单操作时间线（审批 + 付款合并）
export function getBillOperationTimeline(billId) {
  return request({
    url: `/audit-flow-service/audit/records/bill/${billId}/with-payment`,
    method: 'get'
  })
}

// 出差申请操作时间线（仅审批节点）
export function getTravelOperationTimeline(travelId) {
  return request({
    url: `/audit-flow-service/audit/records/travel/${travelId}/timeline`,
    method: 'get'
  })
}
