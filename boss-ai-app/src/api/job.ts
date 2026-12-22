import { request } from '@/utils/request'

export const jobApi = {
  jobs(params: any) {
    return request<any>({ url: '/api/job/v1/jobs', method: 'GET', data: params, auth: false })
  },
  detail(id: string) {
    return request<any>({ url: `/api/job/v1/jobs/${id}`, method: 'GET' })
  },
  companyDetail(id: string) {
    return request<any>({ url: `/api/job/v1/companies/${id}`, method: 'GET', auth: false })
  },
  companyJobs(companyId: string, params: any) {
    return request<any>({ url: `/api/job/v1/companies/${companyId}/jobs`, method: 'GET', data: params, auth: false })
  },
  favorite(id: string) {
    return request<any>({ url: `/api/job/v1/jobs/${id}/favorite`, method: 'POST' })
  },
  unfavorite(id: string) {
    return request<any>({ url: `/api/job/v1/jobs/${id}/favorite`, method: 'DELETE' })
  },
  favoriteIds() {
    return request<string[]>({ url: '/api/job/v1/me/favorites/ids', method: 'GET' })
  },
  favorites(params: any) {
    return request<any>({ url: '/api/job/v1/me/favorites', method: 'GET', data: params })
  },
  browseHistory(params: any) {
    return request<any>({ url: '/api/job/v1/me/browse-history', method: 'GET', data: params })
  },
  clearBrowseHistory() {
    return request<void>({ url: '/api/job/v1/me/browse-history', method: 'DELETE' })
  },
  categoriesTree() {
    return request<any[]>({ url: '/api/job/v1/categories/tree', method: 'GET', auth: false })
  }
}

export function salaryText(job: any) {
  if (!job || job.salaryMin == null || job.salaryMax == null) return '面议'
  const fmt = (n: number) => (n >= 1000 ? Math.round(n / 1000) + 'K' : n + '')
  return `${fmt(job.salaryMin)}-${fmt(job.salaryMax)}·${job.salaryMonths || 12}薪`
}

const EXP: Record<string, string> = { '0': '经验不限', '1': '在校/应届', '2': '1年以内', '3': '1-3年', '4': '3-5年', '5': '5-10年', '6': '10年以上' }
const DEGREE: Record<string, string> = { '0': '学历不限', '1': '初中及以下', '2': '中专/中技', '3': '大专', '4': '本科', '5': '硕士', '6': '博士' }
const CITY: Record<string, string> = { '110100': '北京', '310100': '上海', '440100': '广州', '440300': '深圳', '330100': '杭州', '320100': '南京', '510100': '成都', '420100': '武汉', '500100': '重庆', '610100': '西安' }
export const expText = (c?: string) => EXP[c || '0'] || '经验不限'
export const degreeText = (c?: string) => DEGREE[c || '0'] || '学历不限'
export const cityName = (c?: string) => (c ? CITY[c] || c : '')

export const recruiterJobApi = {
  list(params: any) {
    return request<any>({ url: '/api/job/v1/recruiter/jobs', method: 'GET', data: params })
  },
  quota() {
    return request<any>({ url: '/api/job/v1/recruiter/jobs/quota', method: 'GET' })
  },
  overview() {
    return request<any>({ url: '/api/job/v1/recruiter/jobs/stats/overview', method: 'GET' })
  },
  create(data: any) {
    return request<any>({ url: '/api/job/v1/recruiter/jobs', method: 'POST', data })
  },
  detail(id: string) {
    return request<any>({ url: `/api/job/v1/recruiter/jobs/${id}`, method: 'GET' })
  },
  update(id: string, data: any) {
    return request<any>({ url: `/api/job/v1/recruiter/jobs/${id}`, method: 'PUT', data })
  },
  remove(id: string) {
    return request<any>({ url: `/api/job/v1/recruiter/jobs/${id}`, method: 'DELETE' })
  },
  action(id: string, action: 'submit' | 'offline' | 'online' | 'close' | 'copy' | 'refresh') {
    return request<any>({ url: `/api/job/v1/recruiter/jobs/${id}/${action}`, method: 'POST', data: {} })
  },
  stats(id: string) {
    return request<any>({ url: `/api/job/v1/recruiter/jobs/${id}/stats`, method: 'GET' })
  }
}
