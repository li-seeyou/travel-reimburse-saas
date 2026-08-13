import dayjs from 'dayjs'

/**
 * 格式化日期
 */
export function formatDate(date, format = 'YYYY-MM-DD') {
  if (!date) return ''
  return dayjs(date).format(format)
}

/**
 * 格式化日期时间
 */
export function formatDateTime(date, format = 'YYYY-MM-DD HH:mm:ss') {
  if (!date) return ''
  return dayjs(date).format(format)
}

/**
 * 格式化金额
 */
export function formatMoney(amount, decimals = 2) {
  if (amount === null || amount === undefined) return '0.00'
  return Number(amount).toFixed(decimals)
}

/**
 * 生成单据编号
 */
export function generateBillNo(prefix = 'BX') {
  const date = dayjs().format('YYYYMMDD')
  const random = Math.random().toString(36).substring(2, 8).toUpperCase()
  return `${prefix}${date}${random}`
}

/**
 * 状态映射
 */
export const statusMap = {
  // 报销单状态
  bill: {
    0: { label: '待提交', color: 'info' },
    1: { label: '一级审批中', color: 'warning' },
    2: { label: '二级审批中', color: 'warning' },
    3: { label: '待付款', color: 'warning' },
    4: { label: '已驳回', color: 'danger' },
    5: { label: '已作废', color: 'info' },
    6: { label: '已付款', color: 'success' }
  },
  // 出差申请状态
  travel: {
    0: { label: '草稿', color: 'info' },
    1: { label: '审批中', color: 'warning' },
    2: { label: '已通过', color: 'success' },
    3: { label: '已驳回', color: 'danger' }
  },
  // 租户状态
  tenant: {
    0: { label: '冻结', color: 'danger' },
    1: { label: '正常', color: 'success' }
  },
  // 付款状态
  payment: {
    0: { label: '待付款', color: 'warning' },
    1: { label: '付款成功', color: 'success' },
    2: { label: '付款失败', color: 'danger' }
  },
  // 发票状态
  invoice: {
    0: { label: '未归档', color: 'warning' },
    1: { label: '已归档', color: 'success' }
  },
  // 审批结果
  audit: {
    1: { label: '同意', color: 'success' },
    2: { label: '驳回', color: 'danger' }
  }
}

/**
 * 获取状态标签
 */
export function getStatusLabel(type, value) {
  return statusMap[type]?.[value]?.label || '-'
}

/**
 * 获取状态颜色
 */
export function getStatusColor(type, value) {
  return statusMap[type]?.[value]?.color || 'info'
}

/**
 * 费用类型映射
 */
export const costTypeMap = {
  1: { label: '交通费', icon: 'Van' },
  2: { label: '住宿费', icon: 'House' },
  3: { label: '餐饮费', icon: 'Food' },
  4: { label: '出差补贴', icon: 'Coin' },
  5: { label: '业务招待费', icon: 'Bowl' }
}

/**
 * 验证手机号
 */
export function validatePhone(phone) {
  return /^1[3-9]\d{9}$/.test(phone)
}

/**
 * 验证邮箱
 */
export function validateEmail(email) {
  return /^[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,6}$/.test(email)
}

/**
 * 防抖函数
 */
export function debounce(fn, delay = 300) {
  let timer = null
  return function (...args) {
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => fn.apply(this, args), delay)
  }
}

/**
 * 下载文件
 */
export function downloadFile(data, filename) {
  const blob = new Blob([data], { type: 'application/vnd.ms-excel' })
  const link = document.createElement('a')
  link.href = window.URL.createObjectURL(blob)
  link.download = filename
  link.click()
  window.URL.revokeObjectURL(link.href)
}
