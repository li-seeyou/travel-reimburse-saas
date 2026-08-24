import { defineStore } from 'pinia'
import { login as apiLogin, logout as apiLogout, getUserInfo as apiGetUserInfo } from '@/api/user'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    userInfo: null,
    menus: [],
    roles: []
  }),

  getters: {
    isLoggedIn: (state) => !!state.token,
    roleKey: (state) => state.userInfo?.roleKey || '',
    roleName: (state) => state.userInfo?.roleName || '',
    tenantId: (state) => state.userInfo?.tenantId ?? null,
    tenantName: (state) => state.userInfo?.tenantName || '',
    userName: (state) => state.userInfo?.empName || '',
    userId: (state) => state.userInfo?.empId ?? null,
    // 兼容历史调用：userStore.deptId 直接读 userInfo.deptId
    deptId: (state) => state.userInfo?.deptId ?? null
  },

  actions: {
    async login(loginForm) {
      const res = await apiLogin(loginForm)
      if (res.code === 200) {
        // 保存 Token
        this.token = res.data.token
        localStorage.setItem('token', res.data.token)
        // 保存用户信息
        this.userInfo = res.data.userInfo
        this.roles = [res.data.userInfo.roleKey]
        // 保存菜单（从登录响应直接获取，避免额外请求）
        this.menus = res.data.userInfo.menus || []
        return res.data
      }
      throw new Error(res.message || '登录失败')
    },

    async getUserInfo() {
      if (!this.token) return null
      try {
        const res = await apiGetUserInfo()
        if (res.code === 200) {
          this.userInfo = res.data
          this.roles = [res.data.roleKey]
          // 如果登录时没拿到菜单，这里补上
          if (!this.menus.length && res.data.menus?.length) {
            this.menus = res.data.menus
          }
        }
        return res.data
      } catch (error) {
        // Token 失效时清除状态
        this.clearAuth()
        return null
      }
    },

    logout() {
      return new Promise((resolve) => {
        apiLogout().finally(() => {
          this.clearAuth()
          resolve()
        })
      })
    },

    clearAuth() {
      this.token = ''
      this.userInfo = null
      this.menus = []
      this.roles = []
      localStorage.removeItem('token')
    }
  }
})
