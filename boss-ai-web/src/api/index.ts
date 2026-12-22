import { request } from './http'

export const authApi = {
  captcha: () => request<any>({ url: '/api/auth/v1/captcha', method: 'GET' }),
  sendSms: (data: { phone: string; scene: string; captchaId?: string; captchaCode?: string }) =>
    request<{ expireSeconds: number; mockCode?: string }>({ url: '/api/auth/v1/sms/send', method: 'POST', data }),
  register: (data: { phone: string; code: string; password?: string; nickname?: string; roleIntent: string }) =>
    request<any>({ url: '/api/auth/v1/register', method: 'POST', data }),
  loginPassword: (data: { phone: string; password: string; captchaId?: string; captchaCode?: string }) =>
    request<any>({ url: '/api/auth/v1/login/password', method: 'POST', data }),
  loginSms: (data: { phone: string; code: string }) =>
    request<any>({ url: '/api/auth/v1/login/sms', method: 'POST', data }),
  logout: (refreshToken?: string) =>
    request<void>({ url: '/api/auth/v1/logout', method: 'POST', data: refreshToken ? { refreshToken } : {} }),
  changePassword: (data: { oldPassword: string; newPassword: string }) =>
    request<void>({ url: '/api/auth/v1/password', method: 'PUT', data })
}

export const userApi = {
  me: () => request<any>({ url: '/api/user/v1/me', method: 'GET' }),
  updateMe: (data: any) => request<any>({ url: '/api/user/v1/me', method: 'PUT', data }),
  getProfile: () => request<any>({ url: '/api/user/v1/me/profile', method: 'GET' }),
  updateProfile: (data: any) => request<any>({ url: '/api/user/v1/me/profile', method: 'PUT', data }),
  getSetting: () => request<any>({ url: '/api/user/v1/me/setting', method: 'GET' }),
  updateSetting: (data: any) => request<any>({ url: '/api/user/v1/me/setting', method: 'PUT', data }),
  userCard: (userId: string) => request<any>({ url: `/api/user/v1/users/${userId}/card`, method: 'GET' }),
  submitRealName: (data: { realName: string; idCard: string }) =>
    request<any>({ url: '/api/user/v1/me/realname', method: 'POST', data }),
  applyCancel: () => request<any>({ url: '/api/user/v1/me/cancel', method: 'POST' }),
  revokeCancel: () => request<any>({ url: '/api/user/v1/me/cancel/revoke', method: 'POST' }),
  myFeedback: (params: { pageNum?: number; pageSize?: number }) =>
    request<any>({ url: '/api/user/v1/me/feedback', method: 'GET', params }),
  submitFeedback: (data: { content: string; images?: string[]; contact?: string }) =>
    request<any>({ url: '/api/user/v1/me/feedback', method: 'POST', data }),
  companyProfile: () => request<any>({ url: '/api/user/v1/companies/mine/profile', method: 'GET' }),
  updateCompanyProfile: (data: any) => request<any>({ url: '/api/user/v1/companies/mine/profile', method: 'PUT', data }),
  submitCompanyVerify: (data: any) => request<any>({ url: '/api/user/v1/companies/mine/verify', method: 'POST', data }),
  companyTeam: () => request<any>({ url: '/api/user/v1/companies/mine/team', method: 'GET' }),
  inviteMember: (data: { phone: string; realName: string; positionTitle?: string; memberRole: number }) =>
    request<any>({ url: '/api/user/v1/companies/mine/members/invite', method: 'POST', data }),
  updateMemberRole: (memberId: string, data: { memberRole: number }) =>
    request<any>({ url: `/api/user/v1/companies/mine/members/${memberId}`, method: 'PUT', data }),
  removeMember: (memberId: string) =>
    request<any>({ url: `/api/user/v1/companies/mine/members/${memberId}`, method: 'DELETE' }),
  transferAdmin: (data: { userId: string }) =>
    request<any>({ url: '/api/user/v1/companies/mine/transfer-admin', method: 'POST', data }),
  updateRecruiterProfile: (data: { realName: string; positionTitle: string; workEmail?: string }) =>
    request<any>({ url: '/api/user/v1/recruiter/me', method: 'PUT', data })
}

export const jobApi = {
  categories: () => request<any[]>({ url: '/api/job/v1/categories/tree', method: 'GET' }),
  recommendKeywords: () => request<string[]>({ url: '/api/job/v1/jobs/recommend-keywords', method: 'GET' }),
  jobs: (params: any) => request<any>({ url: '/api/job/v1/jobs', method: 'GET', params }),
  detail: (id: string) => request<any>({ url: `/api/job/v1/jobs/${id}`, method: 'GET' }),
  companyJobs: (companyId: string, params: any) => request<any>({ url: `/api/job/v1/companies/${companyId}/jobs`, method: 'GET', params }),
  companyDetail: (companyId: string) => request<any>({ url: `/api/job/v1/companies/${companyId}`, method: 'GET' }),
  searchCompanies: (params: { keyword?: string; pageSize?: number }) =>
    request<any[]>({ url: '/api/job/v1/companies/search', method: 'GET', params }),
  favorite: (id: string) => request<any>({ url: `/api/job/v1/jobs/${id}/favorite`, method: 'POST' }),
  unfavorite: (id: string) => request<any>({ url: `/api/job/v1/jobs/${id}/favorite`, method: 'DELETE' }),
  favoriteIds: () => request<string[]>({ url: '/api/job/v1/me/favorites/ids', method: 'GET' }),
  favorites: (params: any) => request<any>({ url: '/api/job/v1/me/favorites', method: 'GET', params }),
  browseHistory: (params: any) => request<any>({ url: '/api/job/v1/me/browse-history', method: 'GET', params }),
  clearBrowseHistory: () => request<void>({ url: '/api/job/v1/me/browse-history', method: 'DELETE' }),
  recruiterJobs: (params: any) => request<any>({ url: '/api/job/v1/recruiter/jobs', method: 'GET', params }),
  quota: () => request<any>({ url: '/api/job/v1/recruiter/jobs/quota', method: 'GET' }),
  overview: () => request<any>({ url: '/api/job/v1/recruiter/jobs/stats/overview', method: 'GET' }),
  createJob: (data: any) => request<any>({ url: '/api/job/v1/recruiter/jobs', method: 'POST', data }),
  recruiterJobDetail: (id: string) => request<any>({ url: `/api/job/v1/recruiter/jobs/${id}`, method: 'GET' }),
  updateJob: (id: string, data: any) => request<any>({ url: `/api/job/v1/recruiter/jobs/${id}`, method: 'PUT', data }),
  deleteJob: (id: string) => request<any>({ url: `/api/job/v1/recruiter/jobs/${id}`, method: 'DELETE' }),
  action: (id: string, action: string) => request<any>({ url: `/api/job/v1/recruiter/jobs/${id}/${action}`, method: 'POST' }),
  jobStats: (id: string) => request<any>({ url: `/api/job/v1/recruiter/jobs/${id}/stats`, method: 'GET' })
}

export const searchApi = {
  jobs: (params: any) => request<any>({ url: '/api/search/v1/jobs', method: 'GET', params }),
  suggest: (params: any) => request<any[]>({ url: '/api/search/v1/suggest', method: 'GET', params }),
  hotWords: () => request<string[]>({ url: '/api/search/v1/hot-words', method: 'GET' }),
  similar: (id: string) => request<any[]>({ url: `/api/search/v1/jobs/${id}/similar`, method: 'GET' }),
  recommend: (params: any) => request<any>({ url: '/api/search/v1/recommend/jobs', method: 'GET', params }),
  behaviors: (data: any) => request<any>({ url: '/api/search/v1/behaviors', method: 'POST', data }),
  history: () => request<any[]>({ url: '/api/search/v1/me/history', method: 'GET' }),
  clearHistory: () => request<void>({ url: '/api/search/v1/me/history', method: 'DELETE' })
}

export const resumeApi = {
  getMyResume: () => request<any>({ url: '/api/resume/v1/me/resume', method: 'GET' }),
  updateTitle: (title: string) => request<any>({ url: '/api/resume/v1/me/resume/title', method: 'PUT', data: { title } }),
  updateVisibility: (isOpen: boolean) => request<any>({ url: '/api/resume/v1/me/resume/visibility', method: 'PUT', data: { isOpen } }),
  addIntention: (data: any) => request<any>({ url: '/api/resume/v1/me/resume/intentions', method: 'POST', data }),
  updateIntention: (id: string, data: any) => request<any>({ url: `/api/resume/v1/me/resume/intentions/${id}`, method: 'PUT', data }),
  deleteIntention: (id: string) => request<any>({ url: `/api/resume/v1/me/resume/intentions/${id}`, method: 'DELETE' }),
  addEducation: (data: any) => request<any>({ url: '/api/resume/v1/me/resume/educations', method: 'POST', data }),
  updateEducation: (id: string, data: any) => request<any>({ url: `/api/resume/v1/me/resume/educations/${id}`, method: 'PUT', data }),
  deleteEducation: (id: string) => request<any>({ url: `/api/resume/v1/me/resume/educations/${id}`, method: 'DELETE' }),
  addWork: (data: any) => request<any>({ url: '/api/resume/v1/me/resume/works', method: 'POST', data }),
  updateWork: (id: string, data: any) => request<any>({ url: `/api/resume/v1/me/resume/works/${id}`, method: 'PUT', data }),
  deleteWork: (id: string) => request<any>({ url: `/api/resume/v1/me/resume/works/${id}`, method: 'DELETE' }),
  addProject: (data: any) => request<any>({ url: '/api/resume/v1/me/resume/projects', method: 'POST', data }),
  updateProject: (id: string, data: any) => request<any>({ url: `/api/resume/v1/me/resume/projects/${id}`, method: 'PUT', data }),
  deleteProject: (id: string) => request<any>({ url: `/api/resume/v1/me/resume/projects/${id}`, method: 'DELETE' }),
  saveSkills: (skills: any[]) => request<any>({ url: '/api/resume/v1/me/resume/skills', method: 'PUT', data: { skills } }),
  refresh: () => request<any>({ url: '/api/resume/v1/me/resume/refresh', method: 'POST' }),
  top: () => request<any>({ url: '/api/resume/v1/me/resume/top', method: 'POST' }),
  addAttachment: (data: any) => request<any>({ url: '/api/resume/v1/me/resume/attachments', method: 'POST', data }),
  defaultAttachment: (id: string) => request<any>({ url: `/api/resume/v1/me/resume/attachments/${id}/default`, method: 'PUT' }),
  deleteAttachment: (id: string) => request<any>({ url: `/api/resume/v1/me/resume/attachments/${id}`, method: 'DELETE' }),
  reparseAttachment: (id: string) => request<any>({ url: `/api/resume/v1/me/resume/attachments/${id}/reparse`, method: 'POST' }),
  views: (params: any) => request<any>({ url: '/api/resume/v1/me/resume/views', method: 'GET', params }),
  micro: (userId: string) => request<any>({ url: `/api/resume/v1/resumes/${userId}/micro`, method: 'GET' }),
  viewFull: (userId: string, data: any) => request<any>({ url: `/api/resume/v1/resumes/${userId}/view`, method: 'POST', data }),
  attachmentAccess: (userId: string, attachmentId: string) => request<any>({ url: `/api/resume/v1/resumes/${userId}/attachments/${attachmentId}/access`, method: 'POST' }),
  downloadAttachment: (attachmentId: string) => request<any>({ url: `/api/resume/v1/resumes/attachments/${attachmentId}/download`, method: 'POST' }),
  talentSearch: (params: any) => request<any>({ url: '/api/resume/v1/talent/search', method: 'GET', params }),
  talentRecommend: (params: any) => request<any>({ url: '/api/resume/v1/talent/recommend', method: 'GET', params }),
  viewsQuota: () => request<any>({ url: '/api/resume/v1/me/talent/views-quota', method: 'GET' })
}

export const applicationApi = {
  apply: (data: any) => request<any>({ url: '/api/application/v1/applications', method: 'POST', data }),
  myApplications: (params: any) => request<any>({ url: '/api/application/v1/me/applications', method: 'GET', params }),
  myApplicationDetail: (id: string) => request<any>({ url: `/api/application/v1/me/applications/${id}`, method: 'GET' }),
  withdraw: (id: string) => request<any>({ url: `/api/application/v1/me/applications/${id}/withdraw`, method: 'POST' }),
  myInterviews: (params: any) => request<any>({ url: '/api/application/v1/me/interviews', method: 'GET', params }),
  myInterviewDetail: (id: string) => request<any>({ url: `/api/application/v1/me/interviews/${id}`, method: 'GET' }),
  acceptInterview: (id: string) => request<any>({ url: `/api/application/v1/me/interviews/${id}/accept`, method: 'POST' }),
  declineInterview: (id: string, data: any) => request<any>({ url: `/api/application/v1/me/interviews/${id}/decline`, method: 'POST', data }),
  rescheduleInterview: (id: string, data: any) => request<any>({ url: `/api/application/v1/me/interviews/${id}/reschedule`, method: 'POST', data }),
  recruiterApplications: (params: any) => request<any>({ url: '/api/application/v1/recruiter/applications', method: 'GET', params }),
  recruiterStats: () => request<any>({ url: '/api/application/v1/recruiter/applications/stats', method: 'GET' }),
  recruiterTrend: (days?: number) =>
    request<any>({ url: '/api/application/v1/recruiter/stats/trend', method: 'GET', params: days ? { days } : {} }),
  recruiterRanking: () => request<any>({ url: '/api/application/v1/recruiter/stats/ranking', method: 'GET' }),
  recruiterApplicationDetail: (id: string) => request<any>({ url: `/api/application/v1/recruiter/applications/${id}`, method: 'GET' }),
  markApplicationViewed: (id: string) => request<any>({ url: `/api/application/v1/recruiter/applications/${id}/view`, method: 'POST' }),
  updateApplicationStatus: (id: string, data: any) => request<any>({ url: `/api/application/v1/recruiter/applications/${id}/status`, method: 'PUT', data }),
  createInterview: (data: any) => request<any>({ url: '/api/application/v1/recruiter/interviews', method: 'POST', data }),
  recruiterInterviews: (params: any) => request<any>({ url: '/api/application/v1/recruiter/interviews', method: 'GET', params }),
  recruiterInterviewDetail: (id: string) => request<any>({ url: `/api/application/v1/recruiter/interviews/${id}`, method: 'GET' }),
  updateInterview: (id: string, data: any) => request<any>({ url: `/api/application/v1/recruiter/interviews/${id}`, method: 'PUT', data }),
  cancelInterview: (id: string, data: any) => request<any>({ url: `/api/application/v1/recruiter/interviews/${id}/cancel`, method: 'POST', data }),
  completeInterview: (id: string) => request<any>({ url: `/api/application/v1/recruiter/interviews/${id}/complete`, method: 'POST' }),
  interviewFeedback: (id: string, data: any) => request<any>({ url: `/api/application/v1/recruiter/interviews/${id}/feedback`, method: 'POST', data }),
  favorites: (params: any) => request<any>({ url: '/api/application/v1/recruiter/candidates/favorites', method: 'GET', params }),
  addFavorite: (data: any) => request<any>({ url: '/api/application/v1/recruiter/candidates/favorites', method: 'POST', data }),
  updateFavorite: (userId: string, data: any) => request<any>({ url: `/api/application/v1/recruiter/candidates/favorites/${userId}`, method: 'PUT', data }),
  removeFavorite: (userId: string) => request<any>({ url: `/api/application/v1/recruiter/candidates/favorites/${userId}`, method: 'DELETE' })
}

export const imApi = {
  createConversation: (data: { jobId: string; userId?: string; greeting?: string; clientMsgId?: string; source?: number }) =>
    request<any>({ url: '/api/im/v1/conversations', method: 'POST', data }),
  listConversations: (params: { role?: string; pageNum?: number; pageSize?: number }) =>
    request<any>({ url: '/api/im/v1/conversations', method: 'GET', params }),
  conversationDetail: (convId: string) => request<any>({ url: `/api/im/v1/conversations/${convId}`, method: 'GET' }),
  messages: (convId: string, params: { beforeSeq?: number; afterSeq?: number; limit?: number }) =>
    request<{ list: any[]; hasMore: boolean; limit: number }>({ url: `/api/im/v1/conversations/${convId}/messages`, method: 'GET', params }),
  sendMessage: (convId: string, data: { clientMsgId: string; msgType: number; content: any }) =>
    request<any>({ url: `/api/im/v1/conversations/${convId}/messages`, method: 'POST', data }),
  markRead: (convId: string, data: { seq?: number }) =>
    request<any>({ url: `/api/im/v1/conversations/${convId}/read`, method: 'POST', data }),
  recall: (convId: string, msgId: string) =>
    request<any>({ url: `/api/im/v1/conversations/${convId}/messages/${msgId}/recall`, method: 'POST' }),
  initiateExchange: (convId: string, data: { phone?: string; wechat?: string; remark?: string }) =>
    request<any>({ url: `/api/im/v1/conversations/${convId}/contact-exchange`, method: 'POST', data }),
  respondExchange: (exchangeId: string, data: { agree: boolean; phone?: string; wechat?: string; remark?: string }) =>
    request<any>({ url: `/api/im/v1/contact-exchanges/${exchangeId}/respond`, method: 'POST', data }),
  unreadSummary: () => request<any>({ url: '/api/im/v1/me/im/unread-summary', method: 'GET' }),
  block: (userId: string) => request<any>({ url: `/api/im/v1/users/${userId}/block`, method: 'POST' }),
  unblock: (userId: string) => request<any>({ url: `/api/im/v1/users/${userId}/block`, method: 'DELETE' }),
  listBlocks: (params: { pageNum?: number; pageSize?: number }) => request<any>({ url: '/api/im/v1/me/blocks', method: 'GET', params })
}

export const paymentApi = {
  packages: (params?: { userType?: number; packageType?: number; includeOff?: boolean }) =>
    request<{ list: any[]; total: number }>({ url: '/api/payment/v1/packages', method: 'GET', params }),
  packageDetail: (id: string | number) =>
    request<any>({ url: `/api/payment/v1/packages/${id}`, method: 'GET' }),
  createOrder: (data: { packageId: string | number; quantity?: number; payChannel?: number }, idempotencyKey: string) =>
    request<any>({
      url: '/api/payment/v1/orders',
      method: 'POST',
      data,
      headers: { 'Idempotency-Key': idempotencyKey }
    }),
  orderDetail: (orderNo: string) =>
    request<any>({ url: `/api/payment/v1/orders/${orderNo}`, method: 'GET' }),
  payOrder: (orderNo: string, data?: { payChannel?: number }) =>
    request<any>({ url: `/api/payment/v1/orders/${orderNo}/pay`, method: 'POST', data: data || {} }),
  cancelOrder: (orderNo: string) =>
    request<any>({ url: `/api/payment/v1/orders/${orderNo}/cancel`, method: 'POST' }),
  payResult: (orderNo: string) =>
    request<any>({ url: `/api/payment/v1/orders/${orderNo}/pay-result`, method: 'GET' }),
  myOrders: (params: { status?: number; userRole?: number; pageNum?: number; pageSize?: number }) =>
    request<{ list: any[]; total: number; pageNum: number; pageSize: number; hasMore: boolean }>({
      url: '/api/payment/v1/me/orders',
      method: 'GET',
      params
    }),
  membership: (params?: { userRole?: number }) =>
    request<any>({ url: '/api/payment/v1/me/membership', method: 'GET', params }),
  assets: (params?: { userRole?: number }) =>
    request<any>({ url: '/api/payment/v1/me/assets', method: 'GET', params }),
  assetLogs: (params: { assetType?: number; userRole?: number; pageNum?: number; pageSize?: number }) =>
    request<{ list: any[]; total: number; pageNum: number; pageSize: number; hasMore: boolean }>({
      url: '/api/payment/v1/me/asset-logs',
      method: 'GET',
      params
    }),
  mockCallback: (orderNo: string, result: 'success' | 'fail') =>
    request<any>({ url: '/api/payment/v1/callback/mock', method: 'POST', data: { orderNo, result } })
}

export const contentApi = {
  articles: (params: { category?: string; keyword?: string; pageNum?: number; pageSize?: number }) =>
    request<any>({ url: '/api/admin/v1/public/articles', method: 'GET', params }),
  articleDetail: (id: string) => request<any>({ url: `/api/admin/v1/public/articles/${id}`, method: 'GET' }),
  faqs: (params?: { category?: string }) =>
    request<any[]>({ url: '/api/admin/v1/public/faqs', method: 'GET', params }),
  banners: (params?: { position?: string }) =>
    request<any[]>({ url: '/api/admin/v1/public/banners', method: 'GET', params })
}

export const fileApi = {
  upload: (file: File, bizType: string) => {
    const fd = new FormData()
    fd.append('file', file)
    fd.append('bizType', bizType)
    return request<any>({ url: '/api/file/v1/upload', method: 'POST', data: fd, timeout: 60000 })
  },
  presignUpload: (data: { bizType: string; fileName: string; contentType?: string; size: number }) =>
    request<any>({ url: '/api/file/v1/presign/upload', method: 'POST', data }),
  presignConfirm: (data: { objectKey: string; fileName: string; size: number }) =>
    request<any>({ url: '/api/file/v1/presign/confirm', method: 'POST', data }),
  fileUrl: (fileId: string | number) =>
    request<any>({ url: `/api/file/v1/files/${fileId}/url`, method: 'GET' }),
  remove: (fileId: string | number) =>
    request<any>({ url: `/api/file/v1/files/${fileId}`, method: 'DELETE' })
}

export const notificationApi = {  list: (params: { type?: number; isRead?: number; userRole?: number; pageNum?: number; pageSize?: number }) =>
    request<{ list: any[]; total: number; pageNum: number; pageSize: number; hasMore: boolean }>({
      url: '/api/notification/v1/me/notifications', method: 'GET', params
    }),
  unreadCount: (params?: { userRole?: number }) =>
    request<{ total: number; byType: Record<string, number> }>({
      url: '/api/notification/v1/me/notifications/unread-count', method: 'GET', params
    }),
  markRead: (data: { ids?: string[]; all?: boolean; type?: number; userRole?: number }) =>
    request<{ updated: number }>({ url: '/api/notification/v1/me/notifications/read', method: 'POST', data }),
  registerDevice: (data: { platform: string; deviceId: string; cid?: string; appVersion?: string; userRole?: number }) =>
    request<any>({ url: '/api/notification/v1/devices/register', method: 'POST', data }),
  unregisterDevice: (deviceId: string) =>
    request<{ deviceId: string; removed: boolean }>({
      url: `/api/notification/v1/me/devices/${encodeURIComponent(deviceId)}`, method: 'DELETE'
    })
}
