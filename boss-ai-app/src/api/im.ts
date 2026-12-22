import { request } from '@/utils/request'

export const imApi = {
  createConversation(data: { jobId: string; userId?: string; greeting?: string; clientMsgId?: string; source?: number }) {
    return request<any>({ url: '/api/im/v1/conversations', method: 'POST', data })
  },
  listConversations(params: { role?: string; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/im/v1/conversations', method: 'GET', data: params })
  },
  conversationDetail(convId: string) {
    return request<any>({ url: `/api/im/v1/conversations/${convId}`, method: 'GET' })
  },
  messages(convId: string, params: { beforeSeq?: number; afterSeq?: number; limit?: number }) {
    return request<{ list: any[]; hasMore: boolean; limit: number }>({
      url: `/api/im/v1/conversations/${convId}/messages`,
      method: 'GET',
      data: params
    })
  },
  sendMessage(convId: string, data: { clientMsgId: string; msgType: number; content: any }) {
    return request<any>({ url: `/api/im/v1/conversations/${convId}/messages`, method: 'POST', data })
  },
  markRead(convId: string, data: { seq?: number }) {
    return request<any>({ url: `/api/im/v1/conversations/${convId}/read`, method: 'POST', data })
  },
  recall(convId: string, msgId: string) {
    return request<any>({ url: `/api/im/v1/conversations/${convId}/messages/${msgId}/recall`, method: 'POST' })
  },
  initiateExchange(convId: string, data: { phone?: string; wechat?: string; remark?: string }) {
    return request<any>({ url: `/api/im/v1/conversations/${convId}/contact-exchange`, method: 'POST', data })
  },
  respondExchange(exchangeId: string, data: { agree: boolean; phone?: string; wechat?: string; remark?: string }) {
    return request<any>({ url: `/api/im/v1/contact-exchanges/${exchangeId}/respond`, method: 'POST', data })
  },
  unreadSummary() {
    return request<any>({ url: '/api/im/v1/me/im/unread-summary', method: 'GET' })
  },
  block(userId: string) {
    return request<any>({ url: `/api/im/v1/users/${userId}/block`, method: 'POST' })
  },
  unblock(userId: string) {
    return request<any>({ url: `/api/im/v1/users/${userId}/block`, method: 'DELETE' })
  },
  listBlocks(params: { pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/im/v1/me/blocks', method: 'GET', data: params })
  }
}
