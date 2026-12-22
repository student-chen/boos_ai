import axios, { type InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

const baseURL = (import.meta.env.VITE_API_BASE_URL as string) || ''
export const ADMIN_TOKEN_KEY = 'boss_admin_access'
export const ADMIN_REFRESH_KEY = 'boss_admin_refresh'

const http = axios.create({ baseURL, timeout: 20000 })

http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  config.headers = config.headers || ({} as any)
  config.headers['X-Client'] = 'admin'
  const token = localStorage.getItem(ADMIN_TOKEN_KEY)
  if (token && !config.headers['Authorization']) {
    config.headers['Authorization'] = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (res) => {
    if (res.config?.responseType === 'blob') {
      const data = res.data
      if (data instanceof Blob && (data.type || '').toLowerCase().includes('json')) {
        return data.text().then((text) => {
          try {
            const body = JSON.parse(text)
            if (body && typeof body.code === 'number' && body.code !== 0 && body.code !== 200) {
              if (body.code === 10401) {
                localStorage.removeItem(ADMIN_TOKEN_KEY)
                localStorage.removeItem(ADMIN_REFRESH_KEY)
                if (!location.pathname.startsWith('/login')) location.href = '/login'
              }
              ElMessage.error(body.message || '导出失败')
              return Promise.reject(Object.assign(new Error(body.message || '导出失败'), { code: body.code }))
            }
            return body?.data
          } catch {
            return data
          }
        })
      }
      return res
    }
    const body = res.data
    if (body && typeof body.code === 'number') {
      if (body.code === 200) return body.data
      if (body.code === 10401) {
        localStorage.removeItem(ADMIN_TOKEN_KEY)
        localStorage.removeItem(ADMIN_REFRESH_KEY)
        if (!location.pathname.startsWith('/login')) location.href = '/login'
      }
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(Object.assign(new Error(body.message || '请求失败'), { code: body.code }))
    }
    return body
  },
  (err) => {
    const status = err.response?.status
    let data = err.response?.data
    if (data instanceof Blob) {
      return data.text().then((text) => {
        let parsed: any = null
        try { parsed = JSON.parse(text) } catch { parsed = null }
        if (status === 401 || parsed?.code === 10401) {
          localStorage.removeItem(ADMIN_TOKEN_KEY)
          localStorage.removeItem(ADMIN_REFRESH_KEY)
          if (!location.pathname.startsWith('/login')) location.href = '/login'
        }
        ElMessage.error(parsed?.message || err.message || '网络异常')
        return Promise.reject(parsed ? Object.assign(new Error(parsed.message || '请求失败'), { code: parsed.code, response: err.response }) : err)
      })
    }
    if (status === 401 || data?.code === 10401) {
      localStorage.removeItem(ADMIN_TOKEN_KEY)
      localStorage.removeItem(ADMIN_REFRESH_KEY)
      if (!location.pathname.startsWith('/login')) location.href = '/login'
    }
    ElMessage.error(data?.message || err.message || '网络异常')
    return Promise.reject(err)
  }
)

export function request<T = any>(config: any): Promise<T> {
  return http.request(config) as unknown as Promise<T>
}

/** 文件流下载请求：成功返回完整 AxiosResponse（用于读取 Content-Disposition） */
export function requestBlob(config: any): Promise<any> {
  return http.request({ ...config, responseType: 'blob' }) as unknown as Promise<any>
}

/** 从 Content-Disposition 解析文件名并触发浏览器下载 */
export function saveBlobResponse(res: any, fallbackName: string) {
  const data = res?.data
  const blob: Blob = data instanceof Blob ? data : new Blob([data ?? ''], { type: 'application/octet-stream' })
  let filename = fallbackName
  const headers = res?.headers || {}
  const cd = (typeof headers.get === 'function' ? headers.get('content-disposition') : null) || headers['content-disposition'] || ''
  if (cd) {
    const star = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(cd)
    if (star && star[1]) {
      try { filename = decodeURIComponent(star[1].trim().replace(/^"|"$/g, '')) } catch { /* keep fallback */ }
    } else {
      const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(cd)
      if (plain && plain[1]) filename = plain[1].trim()
    }
  }
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export const authApi = {
  captcha: () => request<{ captchaId: string; imageBase64: string }>({ url: '/api/admin/v1/auth/captcha', method: 'GET' }),
  adminLogin: (data: { username: string; password: string; captchaId?: string; captchaCode?: string }) =>
    request<any>({ url: '/api/admin/v1/auth/login', method: 'POST', data }),
  adminLogout: () => request<void>({ url: '/api/admin/v1/auth/logout', method: 'POST' }),
  me: () => request<any>({ url: '/api/admin/v1/auth/me', method: 'GET' }),
  changePassword: (data: { oldPassword: string; newPassword: string }) =>
    request<void>({ url: '/api/admin/v1/auth/password', method: 'PUT', data })
}

export default http
