import request from '@/utils/request'

// 付款台账列表
export function getPaymentList(params) {
  return request({
    url: '/finance-settle-service/payment/list',
    method: 'get',
    params
  })
}

// 发起付款
export function createPayment(data) {
  return request({
    url: '/finance-settle-service/payment',
    method: 'post',
    data
  })
}

// 批量付款
export function batchPayment(data) {
  return request({
    url: '/finance-settle-service/payment/batch',
    method: 'post',
    data
  })
}

// 提交付款请求到银行（异步，2-3秒后返回结果）
export function submitToBank(id, cardId) {
  return request({
    url: `/finance-settle-service/payment/${id}/submit`,
    method: 'put',
    params: { cardId }
  })
}

// 付款重试（必须传入 cardId）
export function retryPayment(id, cardId) {
  return request({
    url: `/finance-settle-service/payment/${id}/retry`,
    method: 'put',
    params: { cardId }
  })
}

// 撤销付款
export function cancelPayment(id) {
  return request({
    url: `/finance-settle-service/payment/${id}/cancel`,
    method: 'put'
  })
}

// 对账差错列表
export function getErrorRecordList(params) {
  return request({
    url: '/finance-settle-service/reconciliation/errors',
    method: 'get',
    params
  })
}

// 处理差错
export function handleError(data) {
  return request({
    url: '/finance-settle-service/reconciliation/handle',
    method: 'post',
    data
  })
}

// 导出部门费用报表
export function exportDeptReport(params) {
  return request({
    url: '/finance-settle-service/report/dept',
    method: 'get',
    params,
    responseType: 'blob'
  })
}

// 导出发票台账
export function exportInvoiceReport(params) {
  return request({
    url: '/finance-settle-service/report/invoice',
    method: 'get',
    params,
    responseType: 'blob'
  })
}

// 导出员工报销台账
export function exportEmployeeReport(params) {
  return request({
    url: '/finance-settle-service/report/employee',
    method: 'get',
    params,
    responseType: 'blob'
  })
}

// 报表预览：部门费用（基于预算列表，统计已使用/使用率）
export function getDeptReportPreview(params) {
  return request({
    url: '/finance-settle-service/budget/list',
    method: 'get',
    params
  })
}

// 报表预览：发票台账（基于 expense-core 的发票列表，财务视图：查全租户，按月可选）
export function getInvoiceReportPreview(params) {
  return request({
    url: '/expense-core-service/invoice/finance-view/list',
    method: 'get',
    params
  })
}

// 报表预览：员工报销台账（基于 expense-core 的报销单列表，财务视图：查全租户，按月可选）
export function getEmployeeReportPreview(params) {
  return request({
    url: '/expense-core-service/bill/finance-view/list',
    method: 'get',
    params
  })
}

// 获取预算使用情况
export function getBudgetUsage(deptId, month) {
  return request({
    url: '/finance-settle-service/budget/usage',
    method: 'get',
    params: { deptId, month }
  })
}

// 对账管理 - 聚合数据
export function getReconciliationDashboard() {
  return request({
    url: '/finance-settle-service/reconciliation/dashboard',
    method: 'get'
  })
}

// 对账管理 - 流水列表
export function getLedgerList(params) {
  return request({
    url: '/finance-settle-service/reconciliation/ledger',
    method: 'get',
    params
  })
}

// ================== 企业银行卡 ==================
// 启用银行卡列表（用于下拉）
export function listEnabledBankCards() {
  return request({
    url: '/finance-settle-service/bank-card/list',
    method: 'get'
  })
}

// 银行卡分页查询（含停用/启用筛选）
export function getBankCardPage(params) {
  return request({
    url: '/finance-settle-service/bank-card/page',
    method: 'get',
    params
  })
}

// 银行卡详情
export function getBankCardDetail(id) {
  return request({
    url: `/finance-settle-service/bank-card/${id}`,
    method: 'get'
  })
}

// 新增/修改/删除 银行卡
export function createBankCard(data) {
  return request({ url: '/finance-settle-service/bank-card', method: 'post', data })
}
export function updateBankCard(data) {
  return request({ url: '/finance-settle-service/bank-card', method: 'put', data })
}
export function deleteBankCard(id) {
  return request({ url: `/finance-settle-service/bank-card/${id}`, method: 'delete' })
}

// ================== 员工自助收入（EMPLOYEE 角色） ==================
// 当前员工的收入流水列表
export function getMyIncomeList(params) {
  return request({
    url: '/finance-settle-service/reconciliation/my-income',
    method: 'get',
    params
  })
}

// 当前员工的收入汇总（本月 / 累计 / 笔数 / 最近到账时间）
export function getMyIncomeSummary() {
  return request({
    url: '/finance-settle-service/reconciliation/my-income/summary',
    method: 'get'
  })
}

// ================== 月度关账（Month Closing） ==================
// 查询指定月份的关账状态
export function getClosingStatus(closeMonth) {
  return request({
    url: '/finance-settle-service/finance/month-closing/status',
    method: 'get',
    params: { closeMonth }
  })
}

// 关账状态列表（按月份区间）
export function getClosingList(params) {
  return request({
    url: '/finance-settle-service/finance/month-closing/list',
    method: 'get',
    params
  })
}

// 待付款清单（关账前检查）
export function getPendingPayment(closeMonth) {
  return request({
    url: '/finance-settle-service/finance/month-closing/pending-payment',
    method: 'get',
    params: { closeMonth }
  })
}

// 手动关账
export function closeMonth(data) {
  return request({
    url: '/finance-settle-service/finance/month-closing/close',
    method: 'post',
    data
  })
}

// 解账
export function reopenMonth(data) {
  return request({
    url: '/finance-settle-service/finance/month-closing/reopen',
    method: 'post',
    data
  })
}

// ================== 财务关账规则配置 ==================
// 获取当前租户的关账配置
export function getFinanceConfig() {
  return request({
    url: '/finance-settle-service/finance-config/current',
    method: 'get'
  })
}

// 保存关账配置（仅企业管理员 / 平台管理员）
export function saveFinanceConfig(data) {
  return request({
    url: '/finance-settle-service/finance-config',
    method: 'post',
    data
  })
}
