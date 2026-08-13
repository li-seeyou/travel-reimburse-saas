import request from '@/utils/request'

// 出差申请列表
export function getTravelList(params) {
  return request({
    url: '/expense-core-service/travel/list',
    method: 'get',
    params
  })
}

// 新增出差申请
export function addTravel(data) {
  return request({
    url: '/expense-core-service/travel',
    method: 'post',
    data
  })
}

// 修改出差申请
export function updateTravel(data) {
  return request({
    url: '/expense-core-service/travel',
    method: 'put',
    data
  })
}

// 删除出差申请
export function deleteTravel(id) {
  return request({
    url: `/expense-core-service/travel/${id}`,
    method: 'delete'
  })
}

// 撤回出差申请
export function withdrawTravel(id) {
  return request({
    url: `/expense-core-service/travel/${id}/withdraw`,
    method: 'put'
  })
}

// 提交出差申请
export function submitTravel(id) {
  return request({
    url: `/expense-core-service/travel/${id}/submit`,
    method: 'put'
  })
}

// 报销单列表
export function getExpenseBillList(params) {
  return request({
    url: '/expense-core-service/bill/list',
    method: 'get',
    params
  })
}

// 报销单详情
export function getExpenseBillById(id) {
  return request({
    url: `/expense-core-service/bill/${id}`,
    method: 'get'
  })
}

// 新增报销单
export function addExpenseBill(data) {
  return request({
    url: '/expense-core-service/bill',
    method: 'post',
    data
  })
}

// 修改报销单
export function updateExpenseBill(data) {
  return request({
    url: '/expense-core-service/bill',
    method: 'put',
    data
  })
}

// 删除报销单
export function deleteExpenseBill(id) {
  return request({
    url: `/expense-core-service/bill/${id}`,
    method: 'delete'
  })
}

// 新增并提交报销单（同一事务，失败自动回滚）
export function addAndSubmitExpenseBill(data) {
  return request({
    url: '/expense-core-service/bill/submit',
    method: 'post',
    data
  })
}

// 提交报销单
export function submitExpenseBill(id) {
  return request({
    url: `/expense-core-service/bill/${id}/submit`,
    method: 'put'
  })
}

// 撤回报销单
export function withdrawExpenseBill(id) {
  return request({
    url: `/expense-core-service/bill/${id}/withdraw`,
    method: 'put'
  })
}

// 作废报销单
export function cancelExpenseBill(id) {
  return request({
    url: `/expense-core-service/bill/${id}/cancel`,
    method: 'put'
  })
}

// 发票列表
export function getInvoiceList(params) {
  return request({
    url: '/expense-core-service/invoice/list',
    method: 'get',
    params
  })
}

// 上传发票
export function uploadInvoice(data) {
  return request({
    url: '/expense-core-service/invoice/upload',
    method: 'post',
    data,
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

// 删除发票
export function deleteInvoice(id) {
  return request({
    url: `/expense-core-service/invoice/${id}`,
    method: 'delete'
  })
}

// 获取发票预览URL
export function getInvoicePreviewUrl(id) {
  return request({
    url: `/expense-core-service/invoice/${id}/preview`,
    method: 'get'
  })
}

// 发票查重校验
export function checkInvoiceDuplicate(data) {
  return request({
    url: '/expense-core-service/invoice/check',
    method: 'post',
    data
  })
}
