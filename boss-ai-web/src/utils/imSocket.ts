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

const DEVICE_KEY = 'boss_web_device_id'

function getDeviceId() {
  let d = localStorage.getItem(DEVICE_KEY)
  if (!d) {
    d = 'web-' + Math.random().toString(36).slice(2, 10) + Date.now().toString(36)
    localStorage.setItem(DEVICE_KEY, d)
  }
  return d
}

function wsPort() {
  const env = (import.meta as any).env || {}
  return env.VITE_IM_WS_PORT || '9099'
}

class ImSocketClient {
  status = ref<ImSocketStatus>('disconnected')
  private ws: WebSocket | null = null
  private token = ''
  private listeners = new Set<FrameListener>()
  private pending = new Map<string, PendingReq>()
  private reqSeq = 0
  private heartbeatTimer: any = null
  private reconnectTimer: any = null
  private stopped = true
  private kicked = false

  connect(token: string) {
    if (!token) return
    if (this.ws && (this.ws.readyState === WebSocket.OPEN || this.ws.readyState === WebSocket.CONNECTING) && this.token === token) return
    this.token = token
    this.stopped = false
    this.kicked = false
    this.open()
  }

  private open() {
    this.clearTimers()
    if (!this.token || this.stopped) return
    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:'
    const host = location.hostname || '127.0.0.1'
    const url = `${proto}//${host}:${wsPort()}/ws?token=${encodeURIComponent(this.token)}&client=web&deviceId=${encodeURIComponent(getDeviceId())}`
    this.setStatus('connecting')
    let ws: WebSocket
    try {
      ws = new WebSocket(url)
    } catch {
      this.setStatus('disconnected')
      this.scheduleReconnect()
      return
    }
    this.ws = ws
    ws.onopen = () => {
      if (this.ws !== ws) return
      this.setStatus('connected')
      this.startHeartbeat()
    }
    ws.onmessage = (ev) => {
      if (this.ws !== ws) return
      let frame: WsFrame
      try {
        frame = JSON.parse(String(ev.data))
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
      if (frame.cmd === 'KICK') {
        this.kicked = true
      }
      this.listeners.forEach((fn) => {
        try {
          fn(frame)
        } catch {
          /* ignore listener errors */
        }
      })
    }
    ws.onclose = (ev) => {
      if (this.ws !== ws) return
      this.ws = null
      this.clearTimers()
      this.rejectAll(new Error('连接已断开'))
      this.setStatus('disconnected')
      if (ev.code === 4001) {
        this.stopped = true
        const f: WsFrame = { cmd: 'AUTH_FAILED', data: { reason: ev.reason || 'auth failed' } }
        this.listeners.forEach((fn) => fn(f))
        return
      }
      if (ev.code === 4003) {
        this.stopped = true
        const f: WsFrame = { cmd: 'BANNED', data: { reason: ev.reason || 'banned' } }
        this.listeners.forEach((fn) => fn(f))
        return
      }
      if (!this.stopped && !this.kicked) this.scheduleReconnect()
    }
    ws.onerror = () => {
      /* onclose will follow */
    }
  }

  private startHeartbeat() {
    this.heartbeatTimer = setInterval(() => {
      if (this.ws && this.ws.readyState === WebSocket.OPEN) {
        this.ws.send(JSON.stringify({ cmd: 'PING', data: { ts: Date.now() } }))
      }
    }, 25000)
  }

  private scheduleReconnect() {
    if (this.stopped || this.reconnectTimer) return
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null
      if (!this.stopped && this.token) this.open()
    }, 3000)
  }

  reconnectNow() {
    if (!this.token) return
    this.stopped = false
    this.kicked = false
    this.open()
  }

  disconnect() {
    this.stopped = true
    this.clearTimers()
    this.rejectAll(new Error('已断开'))
    if (this.ws) {
      const ws = this.ws
      this.ws = null
      try {
        ws.close()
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
  }

  onFrame(fn: FrameListener) {
    this.listeners.add(fn)
    return () => this.listeners.delete(fn)
  }

  send(cmd: string, data?: any) {
    if (!this.ws || this.ws.readyState !== WebSocket.OPEN) throw new Error('连接未就绪')
    this.ws.send(JSON.stringify(data === undefined ? { cmd } : { cmd, data }))
  }

  request(cmd: string, data?: any, timeoutMs = 8000): Promise<WsFrame> {
    return new Promise((resolve, reject) => {
      if (!this.ws || this.ws.readyState !== WebSocket.OPEN) {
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
        this.ws.send(JSON.stringify({ cmd, requestId, data }))
      } catch (e: any) {
        clearTimeout(timer)
        this.pending.delete(requestId)
        reject(e)
      }
    })
  }
}

export const imSocket = new ImSocketClient()
