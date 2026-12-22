import { request } from '@/utils/request'

export const authApi = {
  sendSms(data: { phone: string; scene: string }) {
    return request<{ expireSeconds: number; mockCode?: string }>({ url: '/api/auth/v1/sms/send', method: 'POST', data, auth: false })
  },
  register(data: { phone: string; code: string; password?: string; nickname?: string; roleIntent: string }) {
    return request<any>({ url: '/api/auth/v1/register', method: 'POST', data, auth: false })
  },
  loginPassword(data: { phone: string; password: string }) {
    return request<any>({ url: '/api/auth/v1/login/password', method: 'POST', data, auth: false })
  },
  loginSms(data: { phone: string; code: string }) {
    return request<any>({ url: '/api/auth/v1/login/sms', method: 'POST', data, auth: false })
  },
  logout(refreshToken?: string) {
    return request<void>({ url: '/api/auth/v1/logout', method: 'POST', data: refreshToken ? { refreshToken } : {} })
  },
  me() {
    return request<any>({ url: '/api/user/v1/me', method: 'GET' })
  },
  updateMe(data: { nickname?: string; avatar?: string; gender?: number; birthYear?: number }) {
    return request<any>({ url: '/api/user/v1/me', method: 'PUT', data })
  },
  updateProfile(data: {
    currentCityCode?: string
    workYearsCode?: string
    highestDegreeCode?: string
    jobStatus?: number
    selfIntro?: string
    advantage?: string
  }) {
    return request<any>({ url: '/api/user/v1/me/profile', method: 'PUT', data })
  },
  changePassword(data: { oldPassword: string; newPassword: string }) {
    return request<void>({ url: '/api/auth/v1/password', method: 'PUT', data })
  }
}
