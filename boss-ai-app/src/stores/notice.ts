import { defineStore } from 'pinia'
import { notificationApi } from '@/api/notification'
import { getAccessToken } from '@/utils/request'

export const useNoticeStore = defineStore('app-notice', {
  state: () => ({
    total: 0,
    byType: {} as Record<string, number>
  }),
  actions: {
    async refresh() {
      if (!getAccessToken()) return
      try {
        const r = await notificationApi.unreadCount()
        const byType: Record<string, number> = {}
        for (let i = 1; i <= 7; i++) byType[String(i)] = Number(r?.byType?.[String(i)]) || 0
        this.byType = byType
        this.total = Number(r?.total) || 0
      } catch {
        /* ignore */
      }
    },
    reset() {
      this.total = 0
      this.byType = {}
    }
  }
})
