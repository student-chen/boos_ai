import { request } from '@/utils/request'

export const contentApi = {
  articles(params: { category?: string; keyword?: string; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/admin/v1/public/articles', method: 'GET', data: params, auth: false })
  },
  articleDetail(id: string) {
    return request<any>({ url: `/api/admin/v1/public/articles/${id}`, method: 'GET', auth: false })
  },
  faqs(params?: { category?: string }) {
    return request<any[]>({ url: '/api/admin/v1/public/faqs', method: 'GET', data: params || {}, auth: false })
  },
  banners(params?: { position?: string }) {
    return request<any[]>({ url: '/api/admin/v1/public/banners', method: 'GET', data: params || {}, auth: false })
  },
  latestVersion(params: { platform: string; versionCode?: number }) {
    return request<any>({ url: '/api/admin/v1/public/app-version/latest', method: 'GET', data: params, auth: false })
  }
}
