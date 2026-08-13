import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import router from '@/router'

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30000
})

// 请求拦截器
service.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`
    }
    return config
  },
  (error) => {
    console.error('请求错误:', error)
    return Promise.reject(error)
  }
)

// 响应拦截器
service.interceptors.response.use(
  (response) => {
    // blob / arraybuffer 类型直接返回原始 response，不走统一响应封装
    const contentType = response.headers['content-type'] || ''
    if (contentType.includes('application/vnd.openxmlformats') ||
        contentType.includes('application/octet-stream') ||
        response.config.responseType === 'blob' ||
        response.config.responseType === 'arraybuffer') {
      return response
    }

    const res = response.data

    // 处理双层包装：如果 res.data 本身也是一个标准响应结构（包含 code、message、data 字段）
    if (res.data && typeof res.data === 'object' && !Array.isArray(res.data) && res.data.code !== undefined) {
      const innerRes = res.data
      if (innerRes.code && innerRes.code !== 200) {
        ElMessage.error(innerRes.message || '请求失败')
        return Promise.reject(new Error(innerRes.message || '请求失败'))
      }
      // 转换后端 Integer 字段（0/1）为前端 Boolean
      if (Array.isArray(innerRes.data)) {
        innerRes.data.forEach(item => {
          item.needDeptAudit = item.needDeptAudit === 1 || item.needDeptAudit === true
          item.needFinanceAudit = item.needFinanceAudit === 1 || item.needFinanceAudit === true
          item.needManagerAudit = item.needManagerAudit === 1 || item.needManagerAudit === true
        })
      }
      return innerRes
    }

    // 转换后端 Integer 字段（0/1）为前端 Boolean
    if (res.data) {
      const records = Array.isArray(res.data) ? res.data : (res.data.data || [])
      if (Array.isArray(records)) {
        records.forEach(item => {
          item.needDeptAudit = item.needDeptAudit === 1 || item.needDeptAudit === true
          item.needFinanceAudit = item.needFinanceAudit === 1 || item.needFinanceAudit === true
          item.needManagerAudit = item.needManagerAudit === 1 || item.needManagerAudit === true
        })
      }
    }

    if (res.code && res.code !== 200) {
      ElMessage.error(res.message || '请求失败')

      if (res.code === 401) {
        ElMessageBox.confirm('登录已过期，请重新登录', '提示', {
          confirmButtonText: '确定',
          cancelButtonText: '取消',
          type: 'warning'
        }).then(() => {
          localStorage.removeItem('token')
          router.push('/login')
        })
      }

      return Promise.reject(new Error(res.message || '请求失败'))
    }

    return res
  },
  (error) => {
    console.error('响应错误:', error)
    
    let message = '网络错误，请稍后重试'
    if (error.response) {
      switch (error.response.status) {
        case 400:
          message = '请求参数错误'
          break
        case 401:
          message = '未授权，请重新登录'
          localStorage.removeItem('token')
          router.push('/login')
          break
        case 403:
          message = '拒绝访问'
          break
        case 404:
          message = '请求地址不存在'
          break
        case 500:
          message = '服务器内部错误'
          break
        default:
          message = error.response.data?.message || '请求失败'
      }
    }
    
    ElMessage.error(message)
    return Promise.reject(error)
  }
)

export default service
