import { defineStore } from 'pinia'
import { imApi } from '@/api/im'
import { imSocket, type ImSocketStatus } from '@/utils/imSocket'
import { getAccessToken } from '@/utils/request'

let bound = false

export const useChatStore = defineStore('app-chat', {
  state: () => ({
    status: 'disconnected' as ImSocketStatus,
    totalUnread: 0,
    userUnread: 0,
    recruiterUnread: 0
  }),
  getters: {
    connected: (s) => s.status === 'connected'
  },
  actions: {
    bind() {
      if (bound) return
      bound = true
      imSocket.onStatus((st) => {
        this.status = st
      })
      imSocket.onFrame((f) => {
        if (f.cmd === 'MSG_PUSH' || f.cmd === 'CONV_UPDATE' || f.cmd === 'CONTACT_EXCHANGE') {
          this.refreshUnread()
        }
      })
    },
    connect(token?: string) {
      this.bind()
      const t = token || getAccessToken()
      if (!t) return
      imSocket.connect(t)
      this.refreshUnread()
    },
    disconnect() {
      imSocket.disconnect()
      this.totalUnread = 0
      this.userUnread = 0
      this.recruiterUnread = 0
      this.setBadge(0)
    },
    async refreshUnread() {
      if (!getAccessToken()) return
      try {
        const d = await imApi.unreadSummary()
        this.totalUnread = Number(d?.totalUnread) || 0
        this.userUnread = Number(d?.userUnread) || 0
        this.recruiterUnread = Number(d?.recruiterUnread) || 0
        this.setBadge(this.totalUnread)
      } catch {
        /* ignore */
      }
    },
    setBadge(total: number) {
      try {
        if (total > 0) {
          uni.setTabBarBadge({ index: 1, text: total > 99 ? '99+' : String(total) })
        } else {
          uni.removeTabBarBadge({ index: 1 })
        }
      } catch {
        /* ignore */
      }
    }
  }
})
