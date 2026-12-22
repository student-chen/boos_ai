import { defineStore } from 'pinia'
import { authApi, imApi, notificationApi, userApi } from '@/api'
import { clearTokens, getAccessToken, getRefreshToken, setTokens } from '@/api/http'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: getAccessToken(),
    refreshToken: getRefreshToken(),
    me: null as any,
    loaded: false,
    imUnread: 0,
    ntcUnread: 0
  }),
  getters: {
    isLogin: (s) => !!s.token,
    isRecruiter: (s) => Array.isArray(s.me?.roles) && s.me.roles.includes('RECRUITER')
  },
  actions: {
    applyToken(data: any) {
      this.token = data.accessToken
      this.refreshToken = data.refreshToken
      setTokens(data.accessToken, data.refreshToken)
    },
    async fetchMe() {
      if (!this.token) return null
      this.me = await userApi.me()
      this.loaded = true
      return this.me
    },
    async loginPassword(payload: { phone: string; password: string; captchaId?: string; captchaCode?: string }) {
      const data = await authApi.loginPassword(payload)
      this.applyToken(data)
      await this.fetchMe()
      return data
    },
    async loginSms(payload: { phone: string; code: string }) {
      const data = await authApi.loginSms(payload)
      this.applyToken(data)
      await this.fetchMe()
      return data
    },
    async register(payload: { phone: string; code: string; password?: string; nickname?: string; roleIntent: string }) {
      const data = await authApi.register(payload)
      this.applyToken(data)
      await this.fetchMe()
      return data
    },
    async logout() {
      try {
        await authApi.logout(this.refreshToken)
      } catch {
        /* ignore */
      }
      this.token = ''
      this.refreshToken = ''
      this.me = null
      this.loaded = false
      this.imUnread = 0
      this.ntcUnread = 0
      clearTokens()
    },
    async refreshImUnread() {
      if (!this.token) {
        this.imUnread = 0
        return
      }
      try {
        const r = await imApi.unreadSummary()
        this.imUnread = Number(r?.totalUnread) || 0
      } catch {
        /* ignore badge errors */
      }
    },
    async refreshNtcUnread() {
      if (!this.token) {
        this.ntcUnread = 0
        return
      }
      try {
        const r = await notificationApi.unreadCount()
        this.ntcUnread = Number(r?.total) || 0
      } catch {
        /* ignore badge errors */
      }
    }
  }
})
