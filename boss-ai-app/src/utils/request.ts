/// <reference types="vite/client" />
const baseURL = (import.meta.env.VITE_API_BASE_URL as string) || ''
const ACCESS_KEY = 'boss_app_access'
const REFRESH_KEY = 'boss_app_refresh'

export function getAccessToken(): string {
  try {
    return uni.getStorageSync(ACCESS_KEY) || ''
  } catch {
    return ''
  }
}
export function getRefreshToken(): string {
  try {
    return uni.getStorageSync(REFRESH_KEY) || ''
  } catch {
    return ''
  }
}
export function setTokens(accessToken: string, refreshToken: string) {
  uni.setStorageSync(ACCESS_KEY, accessToken)
  if (refreshToken) uni.setStorageSync(REFRESH_KEY, refreshToken)
}
export function clearTokens() {
  uni.removeStorageSync(ACCESS_KEY)
  uni.removeStorageSync(REFRESH_KEY)
}

export interface ApiResult<T = any> {
  code: number
  message: string
  data: T
  traceId?: string
}

function rawRequest<T>(opts: {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: any
  header?: Record<string, string>
}): Promise<{ status: number; body: ApiResult<T> }> {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseURL + opts.url,
      method: (opts.method || 'GET') as any,
      data: opts.data,
      header: { 'Content-Type': 'application/json', 'X-Client': 'app', ...(opts.header || {}) },
      success: (res: any) => resolve({ status: res.statusCode, body: res.data }),
      fail: (err: any) => reject(err)
    })
  })
}

export async function request<T = any>(opts: {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: any
  auth?: boolean
  header?: Record<string, string>
}): Promise<T> {
  const header: Record<string, string> = { ...(opts.header || {}) }
  const token = getAccessToken()
  if (opts.auth !== false && token) header['Authorization'] = `Bearer ${token}`
  let res = await rawRequest<T>({ ...opts, header })
  if (res.body && res.body.code === 10401 && getRefreshToken() && opts.auth !== false) {
    try {
      const rr = await rawRequest<any>({
        url: '/api/auth/v1/refresh',
        method: 'POST',
        data: { refreshToken: getRefreshToken(), client: 'app' }
      })
      if (rr.body && (rr.body.code === 200)) {
        setTokens(rr.body.data.accessToken, rr.body.data.refreshToken)
        header['Authorization'] = `Bearer ${rr.body.data.accessToken}`
        res = await rawRequest<T>({ ...opts, header })
      } else {
        clearTokens()
      }
    } catch {
      clearTokens()
    }
  }
  const body = res.body
  if (body && typeof body.code === 'number') {
    // 非 auth 服务 Result.ok 返回 code=200，auth 登录返回 code=0，两者都视为成功
    if (body.code === 0 || body.code === 200) return body.data
    await uni.showToast({title: body.message || '请求失败', icon: 'none'})
    return Promise.reject(Object.assign(new Error(body.message || '请求失败'), { code: body.code }))
  }
  return body as any
}
