import { defineStore } from 'pinia'
import { ADMIN_REFRESH_KEY, ADMIN_TOKEN_KEY, authApi } from '@/api/http'

interface MenuNode {
  id: string
  parentId?: string
  menuType?: number
  name: string
  path?: string
  component?: string
  perms?: string
  icon?: string
  sort?: number
  visible?: number
  children?: MenuNode[]
}

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as T) : fallback
  } catch {
    return fallback
  }
}

export const useAdminStore = defineStore('admin', {
  state: () => ({
    token: localStorage.getItem(ADMIN_TOKEN_KEY) || '',
    admin: readJson<any>('boss_admin_info', null),
    perms: readJson<string[]>('boss_admin_perms', []),
    menus: readJson<MenuNode[]>('boss_admin_menus', [])
  }),
  getters: {
    isLogin: (s) => !!s.token,
    isSuper: (s) => !!s.admin && (s.admin.roles || []).includes('SUPER_ADMIN'),
    hasPerm: (s) => (perm?: string) => {
      if (!perm) return true
      if (s.admin && (s.admin.roles || []).includes('SUPER_ADMIN')) return true
      return s.perms.includes('*') || s.perms.includes(perm)
    }
  },
  actions: {
    persist() {
      localStorage.setItem(ADMIN_TOKEN_KEY, this.token)
      localStorage.setItem('boss_admin_info', JSON.stringify(this.admin))
      localStorage.setItem('boss_admin_perms', JSON.stringify(this.perms))
      localStorage.setItem('boss_admin_menus', JSON.stringify(this.menus))
    },
    async fetchMe() {
      const data = await authApi.me()
      this.admin = data.admin || this.admin
      this.perms = data.perms || []
      this.menus = data.menus || []
      this.persist()
      return data
    },
    async login(payload: { username: string; password: string; captchaId?: string; captchaCode?: string }) {
      const data = await authApi.adminLogin(payload)
      this.token = data.accessToken
      this.admin = data.admin
      this.perms = data.perms || []
      this.menus = data.menus || []
      localStorage.setItem(ADMIN_REFRESH_KEY, data.refreshToken || '')
      this.persist()
      try {
        await this.fetchMe()
      } catch {
        /* 保留登录返回的权限与菜单兜底 */
      }
      return data
    },
    async logout() {
      try {
        await authApi.adminLogout()
      } catch {
        /* ignore */
      }
      this.token = ''
      this.admin = null
      this.perms = []
      this.menus = []
      localStorage.removeItem(ADMIN_TOKEN_KEY)
      localStorage.removeItem(ADMIN_REFRESH_KEY)
      localStorage.removeItem('boss_admin_info')
      localStorage.removeItem('boss_admin_perms')
      localStorage.removeItem('boss_admin_menus')
    }
  }
})
