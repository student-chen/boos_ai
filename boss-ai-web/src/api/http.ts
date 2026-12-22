import axios, { AxiosError, type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

const baseURL = (import.meta.env.VITE_API_BASE_URL as string) || ''

export interface ApiResult<T = any> {
  code: number
  message: string
  data: T
  traceId?: string
}

const http = axios.create({ baseURL, timeout: 15000 })

const TOKEN_KEY = 'boss_web_access'
const REFRESH_KEY = 'boss_web_refresh'

export function getAccessToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}
export function getRefreshToken() {
  return localStorage.getItem(REFRESH_KEY) || ''
}
export function setTokens(accessToken: string, refreshToken: string) {
  localStorage.setItem(TOKEN_KEY, accessToken)
  if (refreshToken) localStorage.setItem(REFRESH_KEY, refreshToken)
}
export function clearTokens() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_KEY)
}

http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  config.headers = config.headers || ({} as any)
  if (!config.headers['X-Client']) config.headers['X-Client'] = 'web'
  const token = getAccessToken()
  if (token && !config.headers['Authorization']) {
    config.headers['Authorization'] = `Bearer ${token}`
  }
  return config
})

let refreshing: Promise<string> | null = null

async function doRefresh(): Promise<string> {
  const refreshToken = getRefreshToken()
  if (!refreshToken) throw new Error('no refresh token')
  if (!refreshing) {
    refreshing = axios
      .post<ApiResult<any>>(`${baseURL}/api/auth/v1/refresh`, { refreshToken, client: 'web' }, { headers: { 'X-Client': 'web' } })
      .then((res) => {
        const body = res.data
        if (body.code !== 200) throw new Error(body.message || 'refresh failed')
        setTokens(body.data.accessToken, body.data.refreshToken)
        return body.data.accessToken as string
      })
      .finally(() => {
        setTimeout(() => (refreshing = null), 0)
      })
  }
  return refreshing
}

function toLogin() {
  clearTokens()
  if (!location.pathname.startsWith('/login')) {
    location.href = '/login'
  }
}

http.interceptors.response.use(
  async (res) => {
    const body = res.data as ApiResult
    if (body && typeof body.code === 'number') {
      if (body.code === 0 || body.code === 200) return body.data
      if (body.code === 10401 && !(res.config as any).__retried) {
        try {
          ;(res.config as any).__retried = true
          const newToken = await doRefresh()
          res.config.headers['Authorization'] = `Bearer ${newToken}`
          return http.request(res.config)
        } catch {
          toLogin()
          return Promise.reject(new Error(body.message || '未登录或 Token 失效'))
        }
      }
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(Object.assign(new Error(body.message || '请求失败'), { code: body.code }))
    }
    return body as any
  },
  async (err: AxiosError<ApiResult>) => {
    const status = err.response?.status
    const data = err.response?.data
    if (status === 401 || data?.code === 10401) {
      const cfg = err.config as any
      if (cfg && !cfg.__retried && getRefreshToken()) {
        try {
          cfg.__retried = true
          const newToken = await doRefresh()
          cfg.headers['Authorization'] = `Bearer ${newToken}`
          return http.request(cfg)
        } catch {
          /* fallthrough */
        }
      }
      toLogin()
    }
    ElMessage.error(data?.message || err.message || '网络异常')
    return Promise.reject(err)
  }
)

export function request<T = any>(config: AxiosRequestConfig): Promise<T> {
  return http.request(config) as unknown as Promise<T>
}

export default http
