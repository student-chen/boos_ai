import { defineStore } from 'pinia'
import { authApi } from '@/api/auth'
import { clearTokens, getAccessToken, getRefreshToken, setTokens } from '@/utils/request'
import { registerPush, unregisterPush } from '@/utils/device'
import { useChatStore } from '@/stores/chat'
import { useNoticeStore } from '@/stores/notice'

export const useUserStore = defineStore('app-user', {
  state: () => ({
    token: getAccessToken(),
    me: null as any
  }),
  getters: {
    isLogin: (s) => !!s.token,
    isRecruiter: (s) => Array.isArray(s.me?.roles) && s.me.roles.includes('RECRUITER'),
    roleText: (s) => (Array.isArray(s.me?.roles) && s.me.roles.includes('RECRUITER') ? '招聘者' : '求职者')
  },
  actions: {
    applyToken(data: any) {
      this.token = data.accessToken
      setTokens(data.accessToken, data.refreshToken)
      try {
        useChatStore().connect(data.accessToken)
      } catch {
        /* ignore */
      }
      try {
        useNoticeStore().refresh()
      } catch {
        /* ignore */
      }
    },
    async fetchMe() {
      if (!this.token) return null
      this.me = await authApi.me()
      return this.me
    },
    async loadMeSafe() {
      try {
        await this.fetchMe()
      } catch {
        /* 登录态已建立，me 可由后续页面重新拉取 */
      }
      this.syncPushDevice()
    },
    async syncPushDevice() {
      if (!this.token || !this.me) return
      try {
        await registerPush(this.isRecruiter ? 2 : 1)
      } catch {
        /* ignore */
      }
    },
    async loginPassword(phone: string, password: string) {
      const data = await authApi.loginPassword({ phone, password })
      this.applyToken(data)
      await this.loadMeSafe()
    },
    async loginSms(phone: string, code: string) {
      const data = await authApi.loginSms({ phone, code })
      this.applyToken(data)
      await this.loadMeSafe()
    },
    async register(payload: { phone: string; code: string; password?: string; nickname?: string; roleIntent: string }) {
      const data = await authApi.register(payload)
      this.applyToken(data)
      await this.loadMeSafe()
    },
    async logout() {
      try {
        await unregisterPush()
      } catch {
        /* ignore */
      }
      try {
        await authApi.logout(getRefreshToken())
      } catch {
        /* ignore */
      }
      this.token = ''
      this.me = null
      clearTokens()
      try {
        useChatStore().disconnect()
      } catch {
        /* ignore */
      }
      try {
        useNoticeStore().reset()
      } catch {
        /* ignore */
      }
    }
  }
})
