import { request } from '@/utils/request'

export const resumeApi = {
  getMyResume() {
    return request<any>({ url: '/api/resume/v1/me/resume', method: 'GET' })
  },
  updateTitle(title: string) {
    return request<any>({ url: '/api/resume/v1/me/resume/title', method: 'PUT', data: { title } })
  },
  updateVisibility(isOpen: boolean) {
    return request<{ isOpen: number }>({ url: '/api/resume/v1/me/resume/visibility', method: 'PUT', data: { isOpen } })
  },
  addIntention(data: any) {
    return request<any>({ url: '/api/resume/v1/me/resume/intentions', method: 'POST', data })
  },
  updateIntention(id: string, data: any) {
    return request<any>({ url: `/api/resume/v1/me/resume/intentions/${id}`, method: 'PUT', data })
  },
  deleteIntention(id: string) {
    return request<any>({ url: `/api/resume/v1/me/resume/intentions/${id}`, method: 'DELETE' })
  },
  addEducation(data: any) {
    return request<any>({ url: '/api/resume/v1/me/resume/educations', method: 'POST', data })
  },
  updateEducation(id: string, data: any) {
    return request<any>({ url: `/api/resume/v1/me/resume/educations/${id}`, method: 'PUT', data })
  },
  deleteEducation(id: string) {
    return request<any>({ url: `/api/resume/v1/me/resume/educations/${id}`, method: 'DELETE' })
  },
  addWork(data: any) {
    return request<any>({ url: '/api/resume/v1/me/resume/works', method: 'POST', data })
  },
  updateWork(id: string, data: any) {
    return request<any>({ url: `/api/resume/v1/me/resume/works/${id}`, method: 'PUT', data })
  },
  deleteWork(id: string) {
    return request<any>({ url: `/api/resume/v1/me/resume/works/${id}`, method: 'DELETE' })
  },
  addProject(data: any) {
    return request<any>({ url: '/api/resume/v1/me/resume/projects', method: 'POST', data })
  },
  updateProject(id: string, data: any) {
    return request<any>({ url: `/api/resume/v1/me/resume/projects/${id}`, method: 'PUT', data })
  },
  deleteProject(id: string) {
    return request<any>({ url: `/api/resume/v1/me/resume/projects/${id}`, method: 'DELETE' })
  },
  saveSkills(skills: { skillName: string; level: number }[]) {
    return request<any>({ url: '/api/resume/v1/me/resume/skills', method: 'PUT', data: { skills } })
  },
  refresh() {
    return request<any>({ url: '/api/resume/v1/me/resume/refresh', method: 'POST' })
  },
  top() {
    return request<any>({ url: '/api/resume/v1/me/resume/top', method: 'POST' })
  },
  addAttachment(data: any) {
    return request<any>({ url: '/api/resume/v1/me/resume/attachments', method: 'POST', data })
  },
  defaultAttachment(id: string) {
    return request<void>({ url: `/api/resume/v1/me/resume/attachments/${id}/default`, method: 'PUT' })
  },
  deleteAttachment(id: string) {
    return request<void>({ url: `/api/resume/v1/me/resume/attachments/${id}`, method: 'DELETE' })
  },
  reparseAttachment(id: string) {
    return request<any>({ url: `/api/resume/v1/me/resume/attachments/${id}/reparse`, method: 'POST' })
  },
  views(params: { pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/resume/v1/me/resume/views', method: 'GET', data: params })
  }
}

export const talentApi = {
  search(params: any) {
    return request<any>({ url: '/api/resume/v1/talent/search', method: 'GET', data: params })
  },
  recommend(params: { jobId?: string; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/resume/v1/talent/recommend', method: 'GET', data: params })
  },
  micro(userId: string) {
    return request<any>({ url: `/api/resume/v1/resumes/${userId}/micro`, method: 'GET' })
  },
  view(userId: string, data?: { jobId?: string }) {
    return request<any>({ url: `/api/resume/v1/resumes/${userId}/view`, method: 'POST', data: data || {} })
  },
  attachmentAccess(userId: string, attachmentId: string) {
    return request<any>({ url: `/api/resume/v1/resumes/${userId}/attachments/${attachmentId}/access`, method: 'POST', data: {} })
  },
  downloadAttachment(attachmentId: string) {
    return request<any>({ url: `/api/resume/v1/resumes/attachments/${attachmentId}/download`, method: 'POST', data: {} })
  },
  viewsQuota() {
    return request<any>({ url: '/api/resume/v1/me/talent/views-quota', method: 'GET' })
  }
}
