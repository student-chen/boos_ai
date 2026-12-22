import { request } from '@/utils/request'

export const notificationApi = {
  list(params: { type?: number; isRead?: number; userRole?: number; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/notification/v1/me/notifications', method: 'GET', data: params })
  },
  unreadCount(params?: { userRole?: number }) {
    return request<any>({ url: '/api/notification/v1/me/notifications/unread-count', method: 'GET', data: params })
  },
  markRead(data: { ids?: string[]; all?: boolean; type?: number; userRole?: number }) {
    return request<any>({ url: '/api/notification/v1/me/notifications/read', method: 'POST', data })
  },
  registerDevice(data: { platform: string; deviceId: string; cid?: string; appVersion?: string; userRole?: number }) {
    return request<any>({ url: '/api/notification/v1/devices/register', method: 'POST', data })
  },
  unregisterDevice(deviceId: string) {
    return request<any>({ url: `/api/notification/v1/me/devices/${encodeURIComponent(deviceId)}`, method: 'DELETE' })
  }
}

export const NOTICE_TYPES = [
  { value: 0, label: '全部' },
  { value: 1, label: '系统' },
  { value: 2, label: '求职' },
  { value: 3, label: '面试' },
  { value: 4, label: '聊天' },
  { value: 5, label: '审核' },
  { value: 6, label: '支付' },
  { value: 7, label: '运营' }
]
