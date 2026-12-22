import { notificationApi } from '@/api/notification'
import { getAccessToken } from '@/utils/request'

const DEVICE_KEY = 'boss_app_device_id'
const PUSH_STATUS_KEY = 'boss_app_push_status'

export interface PushStatus {
  registered: boolean
  platform: string
  deviceId: string
  cid: string
  appVersion: string
  userRole?: number
  at?: string
  reason?: string
}

export function detectPlatform(): string {
  // #ifdef APP-PLUS
  try {
    const info: any = typeof uni.getSystemInfoSync === 'function' ? uni.getSystemInfoSync() : {}
    if (info.uniPlatform && info.uniPlatform !== 'app') return ''
    const p = String(info.platform || '').toLowerCase()
    return p === 'ios' ? 'ios' : 'android'
  } catch {
    return ''
  }
  // #endif
  return ''
}

export function isAppRuntime() {
  return !!detectPlatform()
}

export function getDeviceId(): string {
  let id = ''
  try {
    id = String(uni.getStorageSync(DEVICE_KEY) || '')
  } catch {
    /* ignore */
  }
  if (!id) {
    id = 'app-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10)
    try {
      uni.setStorageSync(DEVICE_KEY, id)
    } catch {
      /* ignore */
    }
  }
  return id
}

export function getAppVersion(): string {
  try {
    const info: any =
      typeof (uni as any).getAppBaseInfo === 'function'
        ? (uni as any).getAppBaseInfo()
        : typeof uni.getSystemInfoSync === 'function'
          ? uni.getSystemInfoSync()
          : {}
    const v = info.appVersion || info.appWgtVersion || ''
    return v ? String(v).slice(0, 32) : ''
  } catch {
    return ''
  }
}

export function getLocalCid(): string {
  try {
    return String(uni.getStorageSync('boss_app_push_cid') || '')
  } catch {
    return ''
  }
}

function fetchPushClientId(): Promise<string> {
  return new Promise((resolve) => {
    const cached = getLocalCid()
    if (cached) {
      resolve(cached)
      return
    }
    let getter: any = null
    try {
      getter = (uni as any).getPushClientId
    } catch {
      getter = null
    }
    if (typeof getter !== 'function') {
      resolve('')
      return
    }
    try {
      getter({
        success: (res: any) => {
          const cid = String((res && res.cid) || '')
          if (cid) {
            try {
              uni.setStorageSync('boss_app_push_cid', cid)
            } catch {
              /* ignore */
            }
          }
          resolve(cid)
        },
        fail: () => resolve('')
      })
    } catch {
      resolve('')
    }
  })
}

export function getPushStatus(): PushStatus {
  const base: PushStatus = {
    registered: false,
    platform: detectPlatform(),
    deviceId: getDeviceId(),
    cid: getLocalCid(),
    appVersion: getAppVersion()
  }
  try {
    const raw = uni.getStorageSync(PUSH_STATUS_KEY)
    if (raw && typeof raw === 'object') {
      return { ...base, ...(raw as any), platform: base.platform || (raw as any).platform || '', deviceId: base.deviceId }
    }
  } catch {
    /* ignore */
  }
  return base
}

function savePushStatus(s: PushStatus) {
  try {
    uni.setStorageSync(PUSH_STATUS_KEY, s)
  } catch {
    /* ignore */
  }
}

export async function registerPush(userRole?: number): Promise<PushStatus> {
  const platform = detectPlatform()
  const deviceId = getDeviceId()
  const appVersion = getAppVersion()
  const status: PushStatus = {
    registered: false,
    platform,
    deviceId,
    cid: getLocalCid(),
    appVersion,
    userRole: userRole === 2 ? 2 : 1
  }
  if (!platform) {
    status.reason = '当前环境不支持推送注册（仅 App 端支持 android / ios）'
    savePushStatus(status)
    return status
  }
  if (!getAccessToken()) {
    status.reason = '请先登录'
    savePushStatus(status)
    return status
  }
  try {
    const cid = await fetchPushClientId()
    status.cid = cid
    const payload: any = {
      platform,
      deviceId,
      userRole: status.userRole
    }
    if (cid) payload.cid = cid
    if (appVersion) payload.appVersion = appVersion
    const r = await notificationApi.registerDevice(payload)
    status.registered = true
    status.at = new Date().toISOString().replace('T', ' ').slice(0, 19)
    if (r && r.cid) status.cid = String(r.cid)
    if (r && r.userRole) status.userRole = Number(r.userRole)
    savePushStatus(status)
    return status
  } catch (e: any) {
    status.reason = (e && e.message) || '推送设备注册失败'
    savePushStatus(status)
    return status
  }
}

export async function unregisterPush(): Promise<PushStatus> {
  const platform = detectPlatform()
  const deviceId = getDeviceId()
  const status: PushStatus = {
    registered: false,
    platform,
    deviceId,
    cid: getLocalCid(),
    appVersion: getAppVersion()
  }
  if (!platform) {
    status.reason = '当前环境不是 App，无需解绑'
    savePushStatus(status)
    return status
  }
  try {
    await notificationApi.unregisterDevice(deviceId)
    status.reason = '已解绑当前设备'
  } catch (e: any) {
    status.reason = (e && e.message) || '解绑失败'
  }
  savePushStatus(status)
  return status
}
