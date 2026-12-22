import { request } from '@/utils/request'

export const applicationApi = {
  apply(data: { jobId: string; resumeId?: string; greeting?: string }) {
    return request<any>({ url: '/api/application/v1/applications', method: 'POST', data })
  },
  myApplications(params: { status?: number; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/application/v1/me/applications', method: 'GET', data: params })
  },
  myApplicationDetail(id: string) {
    return request<any>({ url: `/api/application/v1/me/applications/${id}`, method: 'GET' })
  },
  withdraw(id: string) {
    return request<any>({ url: `/api/application/v1/me/applications/${id}/withdraw`, method: 'POST', data: {} })
  },
  myInterviews(params: { status?: number; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/application/v1/me/interviews', method: 'GET', data: params })
  },
  myInterviewDetail(id: string) {
    return request<any>({ url: `/api/application/v1/me/interviews/${id}`, method: 'GET' })
  },
  acceptInterview(id: string) {
    return request<any>({ url: `/api/application/v1/me/interviews/${id}/accept`, method: 'POST', data: {} })
  },
  declineInterview(id: string, data: { reason?: string }) {
    return request<any>({ url: `/api/application/v1/me/interviews/${id}/decline`, method: 'POST', data })
  },
  rescheduleInterview(id: string, data: { rescheduleTime: string; rescheduleRemark?: string }) {
    return request<any>({ url: `/api/application/v1/me/interviews/${id}/reschedule`, method: 'POST', data })
  }
}

export const recruiterApplicationApi = {
  applications(params: any) {
    return request<any>({ url: '/api/application/v1/recruiter/applications', method: 'GET', data: params })
  },
  stats() {
    return request<any>({ url: '/api/application/v1/recruiter/applications/stats', method: 'GET' })
  },
  detail(id: string) {
    return request<any>({ url: `/api/application/v1/recruiter/applications/${id}`, method: 'GET' })
  },
  markViewed(id: string) {
    return request<any>({ url: `/api/application/v1/recruiter/applications/${id}/view`, method: 'POST', data: {} })
  },
  updateStatus(id: string, data: { toStatus: number; remark?: string }) {
    return request<any>({ url: `/api/application/v1/recruiter/applications/${id}/status`, method: 'PUT', data })
  },
  createInterview(data: any) {
    return request<any>({ url: '/api/application/v1/recruiter/interviews', method: 'POST', data })
  },
  interviews(params: any) {
    return request<any>({ url: '/api/application/v1/recruiter/interviews', method: 'GET', data: params })
  },
  interviewDetail(id: string) {
    return request<any>({ url: `/api/application/v1/recruiter/interviews/${id}`, method: 'GET' })
  },
  updateInterview(id: string, data: any) {
    return request<any>({ url: `/api/application/v1/recruiter/interviews/${id}`, method: 'PUT', data })
  },
  cancelInterview(id: string, data: { reason?: string }) {
    return request<any>({ url: `/api/application/v1/recruiter/interviews/${id}/cancel`, method: 'POST', data })
  },
  completeInterview(id: string) {
    return request<any>({ url: `/api/application/v1/recruiter/interviews/${id}/complete`, method: 'POST', data: {} })
  },
  interviewFeedback(id: string, data: { result: number; rating?: number; comment?: string }) {
    return request<any>({ url: `/api/application/v1/recruiter/interviews/${id}/feedback`, method: 'POST', data })
  },
  favorites(params: { pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/application/v1/recruiter/candidates/favorites', method: 'GET', data: params })
  },
  addFavorite(data: { userId: string; jobId?: string; note?: string; tags?: string[] }) {
    return request<any>({ url: '/api/application/v1/recruiter/candidates/favorites', method: 'POST', data })
  },
  updateFavorite(userId: string, data: { note?: string; tags?: string[] }) {
    return request<any>({ url: `/api/application/v1/recruiter/candidates/favorites/${userId}`, method: 'PUT', data })
  },
  removeFavorite(userId: string) {
    return request<any>({ url: `/api/application/v1/recruiter/candidates/favorites/${userId}`, method: 'DELETE' })
  }
}
