import request from '@/utils/request'

// 待审批列表
export function getPendingAuditList(params) {
  return request({
    url: '/audit-flow-service/audit/pending',
    method: 'get',
    params
  })
}

// 已审批列表
export function getAuditedList(params) {
  return request({
    url: '/audit-flow-service/audit/audited',
    method: 'get',
    params
  })
}

// 审批操作
export function auditBill(data) {
  return request({
    url: '/audit-flow-service/audit',
    method: 'post',
    data
  })
}

// 转交审批
export function transferAudit(data) {
  return request({
    url: '/audit-flow-service/audit/transfer',
    method: 'post',
    data
  })
}

// 获取审批记录
export function getAuditRecords(billId) {
  return request({
    url: `/audit-flow-service/audit/records/${billId}`,
    method: 'get'
  })
}

// 获取审批流程配置
export function getAuditFlowConfig(billId) {
  return request({
    url: `/audit-flow-service/flow/config/${billId}`,
    method: 'get'
  })
}
