import { ref } from 'vue'

export interface WsFrame {
  cmd: string
  requestId?: string
  data?: any
}

export type ImSocketStatus = 'disconnected' | 'connecting' | 'connected'

type FrameListener = (frame: WsFrame) => void
type StatusListener = (status: ImSocketStatus) => void

interface PendingReq {
  resolve: (frame: WsFrame) => void
  reject: (err: any) => void
  timer: any
}

const DEVICE_KEY = 'boss_app_device_id'

function getDeviceId() {
  try {
    let d = uni.getStorageSync(DEVICE_KEY)
    if (!d) {
      d = 'app-' + Math.random().toString(36).slice(2, 10) + Date.now().toString(36)
      uni.setStorageSync(DEVICE_KEY, d)
    }
    return String(d)
  } catch {
    return 'app-' + Date.now().toString(36)
  }
}

function wsUrl(token: string) {
  const env = (import.meta as any).env || {}
  const port = env.VITE_IM_WS_PORT || '9099'
  const apiBase = (env.VITE_API_BASE_URL as string) || ''
  let proto = 'ws:'
  let host = '127.0.0.1'
  const loc = (globalThis as any).location
  if (apiBase) {
    try {
      const u = new URL(apiBase, loc && loc.href ? loc.href : 'http://127.0.0.1')
      proto = u.protocol === 'https:' ? 'wss:' : 'ws:'
      host = u.hostname || host
    } catch {
      /* ignore */
    }
  } else if (loc && loc.hostname) {
    proto = loc.protocol === 'https:' ? 'wss:' : 'ws:'
    host = loc.hostname
  }
  return `${proto}//${host}:${port}/ws?token=${encodeURIComponent(token)}&client=app&deviceId=${encodeURIComponent(getDeviceId())}`
}

class ImSocketClient {
  status = ref<ImSocketStatus>('disconnected')
  private task: any = null
  private token = ''
  private listeners = new Set<FrameListener>()
  private statusListeners = new Set<StatusListener>()
  private pending = new Map<string, PendingReq>()
  private reqSeq = 0
  private heartbeatTimer: any = null
  private reconnectTimer: any = null
  private reconnectAttempt = 0
  private stopped = true
  private kicked = false

  connect(token: string) {
    if (!token) return
    if (this.task && (this.status.value === 'connected' || this.status.value === 'connecting') && this.token === token) return
    this.token = token
    this.stopped = false
    this.kicked = false
    this.reconnectAttempt = 0
    this.open()
  }

  private open() {
    this.clearTimers()
    if (!this.token || this.stopped) return
    this.setStatus('connecting')
    let task: any
    try {
      task = (uni.connectSocket as any)({ url: wsUrl(this.token), complete: () => undefined })
    } catch {
      this.setStatus('disconnected')
      this.scheduleReconnect()
      return
    }
    this.task = task
    task.onOpen(() => {
      if (this.task !== task) return
      this.reconnectAttempt = 0
      this.setStatus('connected')
      this.startHeartbeat()
    })
    task.onMessage((res: any) => {
      if (this.task !== task) return
      let frame: WsFrame
      try {
        const raw = typeof res.data === 'string' ? res.data : ''
        frame = JSON.parse(raw)
      } catch {
        return
      }
      if (!frame || !frame.cmd) return
      if (frame.requestId && this.pending.has(frame.requestId)) {
        const p = this.pending.get(frame.requestId)!
        this.pending.delete(frame.requestId)
        clearTimeout(p.timer)
        if (frame.cmd === 'ERROR') {
          const err: any = new Error(frame.data?.message || '请求失败')
          err.code = frame.data?.code
          ;(frame as any).__consumed = true
          p.reject(err)
        } else {
          p.resolve(frame)
        }
      }
      if (frame.cmd === 'KICK') this.kicked = true
      this.listeners.forEach((fn) => {
        try {
          fn(frame)
        } catch {
          /* ignore listener errors */
        }
      })
    })
    task.onClose((ev: any) => {
      if (this.task !== task) return
      this.task = null
      this.clearTimers()
      this.rejectAll(new Error('连接已断开'))
      this.setStatus('disconnected')
      const code = Number(ev?.code) || 0
      if (code === 4001) {
        this.stopped = true
        this.emit({ cmd: 'AUTH_FAILED', data: { reason: ev?.reason || 'auth failed' } })
        return
      }
      if (code === 4003) {
        this.stopped = true
        this.emit({ cmd: 'BANNED', data: { reason: ev?.reason || 'banned' } })
        return
      }
      if (!this.stopped && !this.kicked) this.scheduleReconnect()
    })
    task.onError(() => {
      /* onClose will follow */
    })
  }

  private emit(frame: WsFrame) {
    this.listeners.forEach((fn) => {
      try {
        fn(frame)
      } catch {
        /* ignore */
      }
    })
  }

  private startHeartbeat() {
    this.heartbeatTimer = setInterval(() => {
      if (this.task && this.status.value === 'connected') {
        this.send('PING', { ts: Date.now() })
      }
    }, 25000)
  }

  private scheduleReconnect() {
    if (this.stopped || this.reconnectTimer) return
    const delay = Math.min(30000, 1000 * Math.pow(2, this.reconnectAttempt))
    this.reconnectAttempt++
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null
      if (!this.stopped && this.token) this.open()
    }, delay)
  }

  reconnectNow() {
    if (!this.token) return
    this.stopped = false
    this.kicked = false
    this.reconnectAttempt = 0
    this.open()
  }

  disconnect() {
    this.stopped = true
    this.clearTimers()
    this.rejectAll(new Error('已断开'))
    if (this.task) {
      const task = this.task
      this.task = null
      try {
        task.close({ code: 1000 })
      } catch {
        /* ignore */
      }
    }
    this.token = ''
    this.setStatus('disconnected')
  }

  private clearTimers() {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer)
      this.reconnectTimer = null
    }
  }

  private rejectAll(err: Error) {
    this.pending.forEach((p) => {
      clearTimeout(p.timer)
      p.reject(err)
    })
    this.pending.clear()
  }

  private setStatus(s: ImSocketStatus) {
    this.status.value = s
    this.statusListeners.forEach((fn) => {
      try {
        fn(s)
      } catch {
        /* ignore */
      }
    })
  }

  onFrame(fn: FrameListener) {
    this.listeners.add(fn)
    return () => {
      this.listeners.delete(fn)
    }
  }

  onStatus(fn: StatusListener) {
    this.statusListeners.add(fn)
    return () => {
      this.statusListeners.delete(fn)
    }
  }

  send(cmd: string, data?: any) {
    if (!this.task || this.status.value !== 'connected') throw new Error('连接未就绪')
    this.task.send({
      data: JSON.stringify(data === undefined ? { cmd } : { cmd, data }),
      fail: () => undefined
    })
  }

  request(cmd: string, data?: any, timeoutMs = 8000): Promise<WsFrame> {
    return new Promise((resolve, reject) => {
      if (!this.task || this.status.value !== 'connected') {
        reject(new Error('连接未就绪'))
        return
      }
      const requestId = `r${Date.now().toString(36)}-${++this.reqSeq}`
      const timer = setTimeout(() => {
        if (this.pending.has(requestId)) {
          this.pending.delete(requestId)
          reject(new Error('请求超时'))
        }
      }, timeoutMs)
      this.pending.set(requestId, { resolve, reject, timer })
      try {
        this.task.send({
          data: JSON.stringify({ cmd, requestId, data }),
          fail: (e: any) => {
            if (this.pending.has(requestId)) {
              this.pending.delete(requestId)
              clearTimeout(timer)
              reject(e || new Error('发送失败'))
            }
          }
        })
      } catch (e: any) {
        clearTimeout(timer)
        this.pending.delete(requestId)
        reject(e)
      }
    })
  }
}

export const imSocket = new ImSocketClient()
