import { defineStore } from 'pinia'
import { getClosingStatus as apiGetClosingStatus } from '@/api/finance'

/**
 * 月度关账状态缓存
 * key: `${tenantId}:${closeMonth}` -> boolean (true=已关账, false=未关账)
 */
export const useMonthClosingStore = defineStore('monthClosing', {
  state: () => ({
    cache: {},
    inflight: {}
  }),

  actions: {
    /**
     * 检查某个月份是否已关账（带缓存 + 内存请求合并）
     * @param {string} closeMonth 形如 "2026-07"
     * @param {number} tenantId   租户 ID
     */
    async check(closeMonth, tenantId = 1) {
      if (!closeMonth) return false
      const key = `${tenantId}:${closeMonth}`
      if (key in this.cache) return this.cache[key]
      if (this.inflight[key]) {
        try { return await this.inflight[key] } catch { return false }
      }

      const promise = (async () => {
        const res = await apiGetClosingStatus(closeMonth)
        const isClosed = Boolean(res?.data?.isClosed)
        this.cache[key] = isClosed
        return isClosed
      })().finally(() => { delete this.inflight[key] })

      this.inflight[key] = promise
      try { return await promise } catch { return false }
    },

    /**
     * 使缓存失效（关账/解账成功后调用）
     */
    invalidate(closeMonth, tenantId = 1) {
      if (!closeMonth) return
      delete this.cache[`${tenantId}:${closeMonth}`]
    },

    clear() {
      this.cache = {}
    }
  }
})
