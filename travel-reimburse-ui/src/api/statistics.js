import request from '@/utils/request'

// 1. 付款概览：KPI + 趋势 + 日分布 + 支付方式
export function getOverview(params) {
  return request({
    url: '/finance-settle-service/statistics/overview',
    method: 'get',
    params
  })
}

// 2. 部门费用排行
export function getDeptRanking(params) {
  return request({
    url: '/finance-settle-service/statistics/dept-ranking',
    method: 'get',
    params
  })
}

// 3. 人员报销排行
export function getPersonRanking(params) {
  return request({
    url: '/finance-settle-service/statistics/person-ranking',
    method: 'get',
    params
  })
}

// 4. 费用类型分布
export function getExpenseType(params) {
  return request({
    url: '/finance-settle-service/statistics/expense-type',
    method: 'get',
    params
  })
}

// 钻取：部门→员工
export function getDeptDrilldown(params) {
  return request({
    url: '/finance-settle-service/statistics/dept-drilldown',
    method: 'get',
    params
  })
}

// 钻取：员工→单据
export function getPersonDrilldown(params) {
  return request({
    url: '/finance-settle-service/statistics/person-drilldown',
    method: 'get',
    params
  })
}