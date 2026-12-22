import { request, requestBlob } from './http'

function clean(obj: Record<string, any> | undefined): Record<string, any> {
  const out: Record<string, any> = {}
  for (const k of Object.keys(obj || {})) {
    const v = obj![k]
    if (v !== '' && v !== null && v !== undefined) out[k] = v
  }
  return out
}

const get = <T = any>(url: string, params?: any) => request<T>({ url, method: 'GET', params: clean(params) })
const post = <T = any>(url: string, data?: any) => request<T>({ url, method: 'POST', data: data ?? {} })
const put = <T = any>(url: string, data?: any) => request<T>({ url, method: 'PUT', data: data ?? {} })
const del = <T = any>(url: string, params?: any) => request<T>({ url, method: 'DELETE', params: clean(params) })
const getBlob = (url: string, params?: any) => requestBlob({ url, method: 'GET', params: clean(params) })
const postBlob = (url: string, data?: any) => requestBlob({ url, method: 'POST', data: data ?? {} })

export const adminApi = {
  dashboard: {
    summary: () => get('/api/admin/v1/dashboard/summary'),
    trend: (days = 7) => get('/api/admin/v1/dashboard/trend', { days })
  },
  stat: {
    dashboard: (params?: any) => get('/api/admin/v1/stat/dashboard', params),
    export: (params?: any) => getBlob('/api/admin/v1/stat/export', params),
    daily: (params?: any) => get('/api/admin/v1/stat/daily', params)
  },
  user: {
    seekers: (params?: any) => get('/api/admin/v1/users/seekers', params),
    seekerDetail: (id: any) => get(`/api/admin/v1/users/seekers/${id}`),
    seekerStatus: (id: any, data: any) => put(`/api/admin/v1/users/seekers/${id}/status`, data),
    seekerExport: (data?: any) => postBlob('/api/admin/v1/users/seekers/export', data),
    recruiters: (params?: any) => get('/api/admin/v1/users/recruiters', params),
    recruiterDetail: (id: any) => get(`/api/admin/v1/users/recruiters/${id}`),
    recruiterStatus: (id: any, data: any) => put(`/api/admin/v1/users/recruiters/${id}/status`, data),
    punishments: (params?: any) => get('/api/admin/v1/punishments', params),
    createPunishment: (data: any) => post('/api/admin/v1/punishments', data),
    revokePunishment: (id: any, data?: any) => post(`/api/admin/v1/punishments/${id}/revoke`, data),
    feedback: (params?: any) => get('/api/admin/v1/feedback', params),
    replyFeedback: (id: any, data: any) => post(`/api/admin/v1/feedback/${id}/reply`, data)
  },
  company: {
    audits: (params?: any) => get('/api/admin/v1/companies/audits', params),
    auditDetail: (id: any) => get(`/api/admin/v1/companies/audits/${id}`),
    approveAudit: (id: any, data?: any) => post(`/api/admin/v1/companies/audits/${id}/approve`, data),
    rejectAudit: (id: any, data: any) => post(`/api/admin/v1/companies/audits/${id}/reject`, data),
    list: (params?: any) => get('/api/admin/v1/companies', params),
    detail: (id: any) => get(`/api/admin/v1/companies/${id}`),
    status: (id: any, data: any) => put(`/api/admin/v1/companies/${id}/status`, data),
    verify: (id: any, data: any) => put(`/api/admin/v1/companies/${id}/verify`, data),
    forceOfflineJobs: (id: any, data: any) => post(`/api/admin/v1/companies/${id}/force-offline-jobs`, data)
  },
  job: {
    audits: (params?: any) => get('/api/admin/v1/jobs/audits', params),
    auditDetail: (id: any) => get(`/api/admin/v1/jobs/audits/${id}`),
    approveAudit: (id: any, data?: any) => post(`/api/admin/v1/jobs/audits/${id}/approve`, data),
    rejectAudit: (id: any, data: any) => post(`/api/admin/v1/jobs/audits/${id}/reject`, data),
    list: (params?: any) => get('/api/admin/v1/jobs', params),
    detail: (id: any) => get(`/api/admin/v1/jobs/${id}`),
    forceOffline: (id: any, data: any) => post(`/api/admin/v1/jobs/${id}/force-offline`, data),
    restore: (id: any, data?: any) => post(`/api/admin/v1/jobs/${id}/restore`, data),
    top: (id: any, data?: any) => post(`/api/admin/v1/jobs/${id}/top`, data),
    categories: (params?: any) => get('/api/admin/v1/job-categories', params),
    createCategory: (data: any) => post('/api/admin/v1/job-categories', data),
    updateCategory: (id: any, data: any) => put(`/api/admin/v1/job-categories/${id}`, data),
    categoryStatus: (id: any, data: any) => put(`/api/admin/v1/job-categories/${id}/status`, data),
    deleteCategory: (id: any) => del(`/api/admin/v1/job-categories/${id}`),
    resumeInspect: (params?: any) => get('/api/admin/v1/resumes/inspect', params)
  },
  risk: {
    reports: (params?: any) => get('/api/admin/v1/reports', params),
    reportDetail: (id: any) => get(`/api/admin/v1/reports/${id}`),
    acceptReport: (id: any) => post(`/api/admin/v1/reports/${id}/accept`),
    handleReport: (id: any, data: any) => post(`/api/admin/v1/reports/${id}/handle`, data),
    sensitiveWords: (params?: any) => get('/api/admin/v1/sensitive-words', params),
    createSensitiveWord: (data: any) => post('/api/admin/v1/sensitive-words', data),
    updateSensitiveWord: (id: any, data: any) => put(`/api/admin/v1/sensitive-words/${id}`, data),
    deleteSensitiveWord: (id: any) => del(`/api/admin/v1/sensitive-words/${id}`),
    importSensitiveWords: (data: any) => post('/api/admin/v1/sensitive-words/import', data),
    conversations: (params?: any) => get('/api/admin/v1/chat-inspect/conversations', params),
    messages: (convId: any, params?: any) => get(`/api/admin/v1/chat-inspect/conversations/${convId}/messages`, params)
  },
  trade: {
    packages: (params?: any) => get('/api/admin/v1/packages', params),
    createPackage: (data: any) => post('/api/admin/v1/packages', data),
    updatePackage: (id: any, data: any) => put(`/api/admin/v1/packages/${id}`, data),
    packageStatus: (id: any, data: any) => put(`/api/admin/v1/packages/${id}/status`, data),
    orders: (params?: any) => get('/api/admin/v1/orders', params),
    orderDetail: (orderNo: any) => get(`/api/admin/v1/orders/${orderNo}`),
    closeOrder: (orderNo: any, data?: any) => post(`/api/admin/v1/orders/${orderNo}/close`, data),
    compensateOrder: (orderNo: any, data: any) => post(`/api/admin/v1/orders/${orderNo}/compensate`, data),
    refunds: (params?: any) => get('/api/admin/v1/refunds', params),
    createRefund: (data: any) => post('/api/admin/v1/refunds', data),
    confirmRefund: (id: any, data?: any) => post(`/api/admin/v1/refunds/${id}/confirm`, data),
    rejectRefund: (id: any, data?: any) => post(`/api/admin/v1/refunds/${id}/reject`, data),
    assetLogs: (params?: any) => get('/api/admin/v1/assets/logs', params),
    adjustAsset: (data: any) => post('/api/admin/v1/assets/adjust', data),
    revenue: (params?: any) => get('/api/admin/v1/revenue/report', params),
    revenueExport: (params?: any) => getBlob('/api/admin/v1/revenue/export', params)
  },
  cms: {
    banners: (params?: any) => get('/api/admin/v1/banners', params),
    createBanner: (data: any) => post('/api/admin/v1/banners', data),
    updateBanner: (id: any, data: any) => put(`/api/admin/v1/banners/${id}`, data),
    bannerStatus: (id: any, data: any) => put(`/api/admin/v1/banners/${id}/status`, data),
    deleteBanner: (id: any) => del(`/api/admin/v1/banners/${id}`),
    hotWords: (params?: any) => get('/api/admin/v1/hot-words', params),
    createHotWord: (data: any) => post('/api/admin/v1/hot-words', data),
    sortHotWords: (data: any) => put('/api/admin/v1/hot-words/sort', data),
    updateHotWord: (id: any, data: any) => put(`/api/admin/v1/hot-words/${id}`, data),
    hotWordStatus: (id: any, data: any) => put(`/api/admin/v1/hot-words/${id}/status`, data),
    deleteHotWord: (id: any) => del(`/api/admin/v1/hot-words/${id}`),
    articles: (params?: any) => get('/api/admin/v1/articles', params),
    articleDetail: (id: any) => get(`/api/admin/v1/articles/${id}`),
    createArticle: (data: any) => post('/api/admin/v1/articles', data),
    updateArticle: (id: any, data: any) => put(`/api/admin/v1/articles/${id}`, data),
    publishArticle: (id: any) => post(`/api/admin/v1/articles/${id}/publish`),
    offlineArticle: (id: any) => post(`/api/admin/v1/articles/${id}/offline`),
    deleteArticle: (id: any) => del(`/api/admin/v1/articles/${id}`),
    faqs: (params?: any) => get('/api/admin/v1/faqs', params),
    createFaq: (data: any) => post('/api/admin/v1/faqs', data),
    updateFaq: (id: any, data: any) => put(`/api/admin/v1/faqs/${id}`, data),
    deleteFaq: (id: any) => del(`/api/admin/v1/faqs/${id}`),
    pushTasks: (params?: any) => get('/api/admin/v1/push/tasks', params),
    createPushTask: (data: any) => post('/api/admin/v1/push/tasks', data)
  },
  system: {
    admins: (params?: any) => get('/api/admin/v1/admins', params),
    createAdmin: (data: any) => post('/api/admin/v1/admins', data),
    updateAdmin: (id: any, data: any) => put(`/api/admin/v1/admins/${id}`, data),
    adminStatus: (id: any, data: any) => put(`/api/admin/v1/admins/${id}/status`, data),
    adminPassword: (id: any, data: any) => put(`/api/admin/v1/admins/${id}/password`, data),
    adminRoles: (id: any, data: any) => put(`/api/admin/v1/admins/${id}/roles`, data),
    deleteAdmin: (id: any) => del(`/api/admin/v1/admins/${id}`),
    roles: (params?: any) => get('/api/admin/v1/roles', params),
    createRole: (data: any) => post('/api/admin/v1/roles', data),
    updateRole: (id: any, data: any) => put(`/api/admin/v1/roles/${id}`, data),
    roleMenus: (id: any, data: any) => put(`/api/admin/v1/roles/${id}/menus`, data),
    roleStatus: (id: any, data: any) => put(`/api/admin/v1/roles/${id}/status`, data),
    deleteRole: (id: any) => del(`/api/admin/v1/roles/${id}`),
    menus: () => get('/api/admin/v1/menus/tree'),
    createMenu: (data: any) => post('/api/admin/v1/menus', data),
    updateMenu: (id: any, data: any) => put(`/api/admin/v1/menus/${id}`, data),
    deleteMenu: (id: any) => del(`/api/admin/v1/menus/${id}`),
    dictTypes: (params?: any) => get('/api/admin/v1/dict-types', params),
    createDictType: (data: any) => post('/api/admin/v1/dict-types', data),
    updateDictType: (id: any, data: any) => put(`/api/admin/v1/dict-types/${id}`, data),
    deleteDictType: (id: any) => del(`/api/admin/v1/dict-types/${id}`),
    dictItems: (params?: any) => get('/api/admin/v1/dict-items', params),
    createDictItem: (data: any) => post('/api/admin/v1/dict-items', data),
    updateDictItem: (id: any, data: any) => put(`/api/admin/v1/dict-items/${id}`, data),
    deleteDictItem: (id: any) => del(`/api/admin/v1/dict-items/${id}`),
    regions: (params?: any) => get('/api/admin/v1/regions', params),
    createRegion: (data: any) => post('/api/admin/v1/regions', data),
    updateRegion: (code: any, data: any) => put(`/api/admin/v1/regions/${code}`, data),
    regionHot: (data: any) => put('/api/admin/v1/regions/hot', data),
    deleteRegion: (code: any) => del(`/api/admin/v1/regions/${code}`),
    configs: (params?: any) => get('/api/admin/v1/configs', params),
    config: (key: any) => get(`/api/admin/v1/configs/${key}`),
    saveConfig: (key: any, data: any) => put(`/api/admin/v1/configs/${key}`, data),
    templates: (params?: any) => get('/api/admin/v1/message-templates', params),
    createTemplate: (data: any) => post('/api/admin/v1/message-templates', data),
    updateTemplate: (id: any, data: any) => put(`/api/admin/v1/message-templates/${id}`, data),
    templateStatus: (id: any, data: any) => put(`/api/admin/v1/message-templates/${id}/status`, data),
    deleteTemplate: (id: any) => del(`/api/admin/v1/message-templates/${id}`),
    testTemplate: (id: any, data: any) => post(`/api/admin/v1/message-templates/${id}/test`, data),
    appVersions: (params?: any) => get('/api/admin/v1/app-versions', params),
    createAppVersion: (data: any) => post('/api/admin/v1/app-versions', data),
    updateAppVersion: (id: any, data: any) => put(`/api/admin/v1/app-versions/${id}`, data),
    appVersionStatus: (id: any, data: any) => put(`/api/admin/v1/app-versions/${id}/status`, data),
    deleteAppVersion: (id: any) => del(`/api/admin/v1/app-versions/${id}`),
    operationLogs: (params?: any) => get('/api/admin/v1/operation-logs', params),
    loginLogs: (params?: any) => get('/api/admin/v1/login-logs', params)
  }
}
