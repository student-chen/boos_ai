import { request } from '@/utils/request'

export const userApi = {
  getSetting() {
    return request<any>({ url: '/api/user/v1/me/setting', method: 'GET' })
  },
  updateSetting(data: any) {
    return request<any>({ url: '/api/user/v1/me/setting', method: 'PUT', data })
  },
  submitRealName(data: { realName: string; idCard: string }) {
    return request<any>({ url: '/api/user/v1/me/realname', method: 'POST', data })
  },
  applyCancel() {
    return request<any>({ url: '/api/user/v1/me/cancel', method: 'POST' })
  },
  revokeCancel() {
    return request<any>({ url: '/api/user/v1/me/cancel/revoke', method: 'POST' })
  },
  myFeedback(params: { pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/user/v1/me/feedback', method: 'GET', data: params })
  },
  submitFeedback(data: { content: string; images?: string[]; contact?: string }) {
    return request<any>({ url: '/api/user/v1/me/feedback', method: 'POST', data })
  },
  submitReport(data: { targetType: number; targetId: string; reasonCode: string; description?: string; evidence?: string[] }) {
    return request<any>({ url: '/api/user/v1/reports', method: 'POST', data })
  },
  searchCompanies(params: { keyword?: string; pageSize?: number }) {
    return request<any[]>({ url: '/api/job/v1/companies/search', method: 'GET', data: params, auth: false })
  },
  updateRecruiterProfile(data: { realName: string; positionTitle: string; workEmail?: string }) {
    return request<any>({ url: '/api/user/v1/recruiter/me', method: 'PUT', data })
  }
}
