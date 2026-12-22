<template>
  <view class="chat-page">
    <template v-if="activeConv">
      <view class="peer-card">
        <view class="peer-info">
          <view class="peer-title-row">
            <text class="peer-name">{{ peerName }}</text>
            <text v-if="activeConv.peer?.title" class="peer-sub">{{ activeConv.peer.title }}</text>
            <text class="peer-state" :class="{ online: activeConv.peer?.online }">{{ activeConv.peer?.online ? '在线' : activeConv.peer?.activeText || '离线' }}</text>
          </view>
          <view class="peer-job" @click="goJob">
            <text class="job-title">{{ activeConv.job?.title || '职位' }}</text>
            <text v-if="activeConv.job?.salaryText" class="job-salary">{{ activeConv.job.salaryText }}</text>
            <text class="job-co">{{ activeConv.company?.name || '' }}</text>
            <text class="job-link">查看职位 ›</text>
          </view>
        </view>
        <view class="peer-ops">
          <text class="peer-op" @click="openExchange">交换联系方式</text>
          <text class="peer-op" :class="{ danger: !peerBlocked }" @click="toggleBlock">{{ peerBlocked ? '解除拉黑' : '拉黑' }}</text>
        </view>
      </view>

      <scroll-view class="chat-body" scroll-y :scroll-into-view="scrollTarget" :scroll-with-animation="false" @scrolltoupper="loadMore">
        <view v-if="msgLoading && !messages.length" class="tip-row"><text>加载中...</text></view>
        <view v-else-if="hasMore" class="tip-row" @click="loadMore"><text>{{ loadingMore ? '加载中...' : '点击加载更早消息' }}</text></view>
        <view v-else-if="messages.length" class="tip-row"><text>没有更多消息了</text></view>
        <view v-if="!msgLoading && !messages.length" class="empty-chat"><text>还没有消息，打个招呼吧</text></view>

        <view v-for="m in messages" :key="m.id || m.clientMsgId" :id="rowId(m)">
          <view v-if="isSystem(m)" class="sys-row"><text class="sys-text">{{ systemText(m) }}</text></view>
          <view v-else class="msg-row" :class="{ mine: isMine(m) }">
            <view class="msg-avatar" :class="{ mine: isMine(m) }"><text>{{ firstChar(isMine(m) ? myName() : peerName) }}</text></view>
            <view class="msg-col">
              <view class="msg-meta"><text>{{ isMine(m) ? '我' : peerName }} · {{ shortTime(m.createdAt) }}</text></view>
              <view class="msg-bubble" :class="{ mine: isMine(m) }">
                <text v-if="m.status === 1" class="recalled">消息已撤回</text>
                <template v-else-if="m.msgType === 1">
                  <text class="msg-text">{{ m.content?.text }}</text>
                  <text v-if="m.content?.notice" class="msg-notice">{{ m.content.notice }}</text>
                  <text v-if="m.content?.review" class="msg-review">内容含敏感信息，需人工审核</text>
                </template>
                <template v-else-if="m.msgType === 8">
                  <text class="msg-emoji">{{ m.content?.emoji }}</text>
                </template>
                <template v-else-if="m.msgType === 2">
                  <image v-if="m.content?.url" class="msg-img" :src="m.content.url" mode="widthFix" @click="previewImage(m.content.url)" />
                  <text v-else class="msg-plain">[图片]</text>
                </template>
                <template v-else-if="m.msgType === 3">
                  <view class="resume-card">
                    <text class="rc-title">{{ m.content?.fileName || '附件简历' }}</text>
                    <text v-if="m.content?.url" class="rc-link" @click="openAttachment(m.content.url)">查看 / 下载简历</text>
                    <text v-else class="msg-plain">附件简历已发送</text>
                  </view>
                </template>
                <template v-else-if="m.msgType === 4">
                  <view class="job-card" @click="openJobCard(m.content)">
                    <text class="jc-title">{{ m.content?.title || '职位' }}</text>
                    <text v-if="m.content?.salaryText" class="jc-salary">{{ m.content.salaryText }}</text>
                    <text class="jc-co">{{ m.content?.companyName || '' }}{{ m.content?.cityName ? ' · ' + m.content.cityName : '' }}</text>
                    <text class="jc-link">查看职位详情 ›</text>
                  </view>
                </template>
                <template v-else-if="m.msgType === 6">
                  <view class="ex-card">
                    <view class="ex-head">
                      <text class="ex-title">联系方式交换</text>
                      <text class="ex-status" :class="'s' + num(m.content?.status)">{{ exStatusText(m.content?.status) }}</text>
                    </view>
                    <template v-if="num(m.content?.status) === 1">
                      <text class="ex-line">{{ m.content?.isRequester ? '你已发起联系方式交换，等待对方同意' : '对方请求与你交换联系方式' }}</text>
                      <text v-if="m.content?.remark" class="ex-line muted">备注：{{ m.content.remark }}</text>
                      <text v-if="m.content?.myPhone || m.content?.myWechat" class="ex-line muted">我的：{{ exMine(m.content) }}</text>
                      <view v-if="!m.content?.isRequester" class="ex-ops">
                        <button size="mini" type="primary" @click="openRespond(m, true)">同意交换</button>
                        <button size="mini" @click="openRespond(m, false)">拒绝</button>
                      </view>
                    </template>
                    <template v-else-if="num(m.content?.status) === 2">
                      <view v-if="m.content?.phone" class="ex-line">
                        <text>对方手机：</text>
                        <text class="strong">{{ m.content.phone }}</text>
                        <text class="ex-act" @click="callPhone(m.content.phone)">拨号</text>
                      </view>
                      <view v-if="m.content?.wechat" class="ex-line">
                        <text>对方微信：</text>
                        <text class="strong">{{ m.content.wechat }}</text>
                        <text class="ex-act" @click="copyText(m.content.wechat)">复制</text>
                      </view>
                      <text v-if="m.content?.myPhone || m.content?.myWechat" class="ex-line muted">我的：{{ exMine(m.content) }}</text>
                      <text v-if="m.content?.agreedAt" class="ex-line muted">同意时间：{{ m.content.agreedAt }}</text>
                    </template>
                    <template v-else>
                      <text class="ex-line">{{ num(m.content?.status) === 3 ? (m.content?.isRequester ? '对方已拒绝本次交换' : '你已拒绝本次交换') : '该交换申请已过期' }}</text>
                      <view v-if="m.content?.isRequester" class="ex-ops">
                        <button size="mini" type="primary" plain @click="openExchange">重新发起交换</button>
                      </view>
                    </template>
                  </view>
                </template>
                <template v-else>
                  <text class="msg-text">{{ genericText(m) }}</text>
                </template>
              </view>
              <view class="msg-foot">
                <text v-if="m._pending" class="muted">发送中...</text>
                <text v-else-if="m._failed" class="failed" @click="resend(m)">发送失败，点击重发</text>
                <text v-if="isMine(m) && m.status === 0 && !m._pending && !m._failed && m.seq > 0" class="muted">{{ m.seq <= peerLastReadSeq ? '已读' : '未读' }}</text>
                <text v-if="canRecall(m)" class="recall" @click="onRecall(m)">撤回</text>
              </view>
            </view>
          </view>
        </view>
        <view id="chat-bottom" class="bottom-anchor"></view>
      </scroll-view>

      <view class="input-bar">
        <view class="input-tools">
          <text class="tool-btn" @click="showEmoji = !showEmoji">表情</text>
          <text class="tool-btn" @click="openSheet('actions')">更多</text>
          <text class="tool-tip" v-if="!chat.connected">{{ chat.status === 'connecting' ? '连接中...' : '实时连接未就绪，将自动走接口发送' }}</text>
        </view>
        <view v-if="showEmoji" class="emoji-panel">
          <text v-for="e in emojis" :key="e" class="emoji-item" @click="sendEmoji(e)">{{ e }}</text>
        </view>
        <view class="input-row">
          <textarea v-model="inputText" class="input-box" maxlength="2000" auto-height placeholder="输入消息内容" />
          <button class="send-btn" size="mini" type="primary" :disabled="sending" @click="sendText">发送</button>
        </view>
      </view>
    </template>

    <view v-else class="loading-page"><text>{{ loading ? '加载中...' : '会话不存在或无权访问' }}</text></view>

    <view v-if="sheet.mode" class="mask" @click="closeSheet">
      <view class="sheet" @click.stop>
        <template v-if="sheet.mode === 'actions'">
          <text class="sheet-title">更多操作</text>
          <view class="action-item" @click="openSheet('image')"><text>发送图片</text></view>
          <view class="action-item" @click="openSheet('resume')"><text>发送附件简历</text></view>
          <view class="action-item" @click="openSheet('exchange')"><text>交换联系方式</text></view>
          <view class="action-item" @click="onSheetBlock"><text>{{ peerBlocked ? '解除拉黑' : '拉黑对方' }}</text></view>
          <view class="action-item" @click="onSheetReport"><text>举报对方</text></view>
          <view class="action-item cancel" @click="closeSheet"><text>取消</text></view>
        </template>
        <template v-else-if="sheet.mode === 'exchange'">
          <text class="sheet-title">交换联系方式</text>
          <input v-model="sheet.phone" class="sheet-input" maxlength="11" placeholder="我的手机（选填）" />
          <input v-model="sheet.wechat" class="sheet-input" maxlength="64" placeholder="我的微信（选填）" />
          <input v-model="sheet.remark" class="sheet-input" maxlength="255" placeholder="备注（选填）" />
          <text class="sheet-tip">手机号与微信号至少填写一项，对方同意后双方才能看到明文。</text>
          <view class="sheet-btns">
            <button size="mini" @click="closeSheet">取消</button>
            <button size="mini" type="primary" :disabled="sheet.loading" @click="submitExchange">发送交换申请</button>
          </view>
        </template>
        <template v-else-if="sheet.mode === 'respond'">
          <text class="sheet-title">同意交换联系方式</text>
          <input v-model="sheet.phone" class="sheet-input" maxlength="11" placeholder="我的手机（选填）" />
          <input v-model="sheet.wechat" class="sheet-input" maxlength="64" placeholder="我的微信（选填）" />
          <text class="sheet-tip">手机号与微信号至少填写一项，同意后双方可见对方明文联系方式。</text>
          <view class="sheet-btns">
            <button size="mini" @click="closeSheet">取消</button>
            <button size="mini" type="primary" :disabled="sheet.loading" @click="submitRespond">确认同意</button>
          </view>
        </template>
        <template v-else-if="sheet.mode === 'image'">
          <text class="sheet-title">发送图片</text>
          <input v-model="sheet.url" class="sheet-input" maxlength="500" placeholder="图片地址（http/https 开头）" />
          <view class="sheet-btns">
            <button size="mini" @click="closeSheet">取消</button>
            <button size="mini" type="primary" :disabled="sheet.loading" @click="submitImage">发送</button>
          </view>
        </template>
        <template v-else-if="sheet.mode === 'resume'">
          <text class="sheet-title">发送附件简历</text>
          <input v-model="sheet.fileName" class="sheet-input" maxlength="100" placeholder="简历名称（选填）" />
          <input v-model="sheet.attachmentId" class="sheet-input" maxlength="32" placeholder="附件 ID（选填）" />
          <input v-model="sheet.url" class="sheet-input" maxlength="500" placeholder="文件地址（选填，与附件 ID 至少填一项）" />
          <view class="sheet-btns">
            <button size="mini" @click="closeSheet">取消</button>
            <button size="mini" type="primary" :disabled="sheet.loading" @click="submitResume">发送</button>
          </view>
        </template>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, nextTick, reactive, ref } from 'vue'
import { onHide, onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import { imApi } from '@/api/im'
import { imSocket, type WsFrame } from '@/utils/imSocket'
import { useUserStore } from '@/stores/user'
import { useChatStore } from '@/stores/chat'

const store = useUserStore()
const chat = useChatStore()

const num = (v: any) => {
  const n = Number(v)
  return Number.isFinite(n) ? n : 0
}
const str = (v: any) => (v === null || v === undefined ? '' : String(v))
const firstChar = (s: any) => (str(s).trim() ? str(s).trim().slice(0, 1) : '?')
const shortTime = (t: any) => {
  const s = str(t)
  if (!s) return ''
  return s.length >= 16 ? s.slice(5, 16) : s
}
const nowStr = () => {
  const d = new Date()
  const p = (n: number) => (n < 10 ? '0' + n : String(n))
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}
const parseTime = (s: any) => {
  if (!s) return 0
  const v = new Date(String(s).replace(/-/g, '/')).getTime()
  if (Number.isFinite(v)) return v
  const v2 = new Date(String(s)).getTime()
  return Number.isFinite(v2) ? v2 : 0
}
const validPhone = (p: string) => /^1[3-9]\d{9}$/.test(p)

let convId = ''
let visible = false
let offFrame: (() => void) | null = null
let loaded = false
let resyncing = false
let clientSeq = 0

const loading = ref(true)
const activeConv = ref<any>(null)
const convRole = ref<'user' | 'recruiter'>('user')
const peerBlocked = ref(false)
const messages = ref<any[]>([])
const msgLoading = ref(false)
const loadingMore = ref(false)
const hasMore = ref(false)
const inputText = ref('')
const sending = ref(false)
const showEmoji = ref(false)
const scrollTarget = ref('')

const emojis = ['😀', '😁', '😂', '🤣', '😊', '😍', '🤔', '😎', '😅', '😭', '👍', '👏', '🙏', '💪', '🤝', '🎉', '❤️', '🌹', '☕', '🔥', '✅', '👌', '💯', '🙌']

const sheet = reactive<any>({
  mode: '',
  phone: '',
  wechat: '',
  remark: '',
  url: '',
  fileName: '',
  attachmentId: '',
  loading: false,
  message: null
})

const myUserId = computed(() => str(activeConv.value?.myUserId || store.me?.id || store.me?.userId))
const myRoleNum = computed(() => num(activeConv.value?.myRole) || (convRole.value === 'recruiter' ? 2 : 1))
const myName = () => str(store.me?.nickname || store.me?.name || '我')
const peerName = computed(() => activeConv.value?.peer?.name || '用户')
const peerLastReadSeq = computed(() => num(activeConv.value?.peerLastReadSeq))

function normMsg(m: any) {
  return {
    ...m,
    id: str(m?.id),
    convId: str(m?.convId),
    senderId: str(m?.senderId),
    createdAt: str(m?.createdAt),
    clientMsgId: str(m?.clientMsgId),
    seq: num(m?.seq),
    senderRole: num(m?.senderRole),
    msgType: num(m?.msgType),
    status: num(m?.status),
    content: m?.content || {},
    _pending: false,
    _failed: false
  }
}

function lastSeqOf(list: any[]) {
  let max = 0
  for (const m of list) {
    const s = num(m.seq)
    if (s > max) max = s
  }
  return max
}

function isSystem(m: any) {
  return num(m.senderRole) === 3 || num(m.msgType) === 7
}
function isMine(m: any) {
  const myR = myRoleNum.value
  if (num(m.senderRole) === myR) {
    if (!m.senderId) return true
    const me = myUserId.value
    return !me || str(m.senderId) === me
  }
  return !!m.senderId && str(m.senderId) === myUserId.value && num(m.senderRole) !== 3
}

function jobTitleOf(m: any) {
  return str(m.content?.title || m.content?.jobTitle || m.content?.job?.title || '')
}
function genericText(m: any) {
  const c = m.content || {}
  if (num(m.msgType) === 5) {
    return `面试邀请${c.time ? ' · ' + c.time : ''}${c.address ? ' · ' + c.address : ''}`
  }
  return str(c.text || c.content || c.summary || c.preview || c.title || c.emoji || '[消息]')
}
function systemText(m: any) {
  const c = m.content || {}
  if (num(m.msgType) === 4) {
    const t = jobTitleOf(m)
    return t ? `系统推送了职位：${t}` : '系统推送了职位卡片'
  }
  return str(c.text || c.notice || c.content || c.summary || genericText(m))
}

function exStatusText(status: any) {
  const s = num(status)
  if (s === 1) return '待处理'
  if (s === 2) return '已同意'
  if (s === 3) return '已拒绝'
  if (s === 4) return '已过期'
  return '处理中'
}
function exMine(c: any) {
  const parts: string[] = []
  if (c?.myPhone) parts.push('手机 ' + c.myPhone)
  if (c?.myWechat) parts.push('微信 ' + c.myWechat)
  return parts.join(' / ')
}

function canRecall(m: any) {
  if (!isMine(m)) return false
  if (num(m.status) !== 0 || m._pending || m._failed || !m.id) return false
  const t = parseTime(m.createdAt)
  if (!t) return false
  const diff = Date.now() - t
  return diff >= -5000 && diff < 118000
}

function rowId(m: any) {
  return 'm-' + (m.id ? str(m.id) : str(m.clientMsgId) || 'x')
}

function scrollToBottom() {
  scrollTarget.value = ''
  nextTick(() => {
    setTimeout(() => {
      scrollTarget.value = 'chat-bottom'
    }, 30)
  })
}

function genClientMsgId() {
  clientSeq++
  return `app-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}${clientSeq}`
}

function findMsgIndex(m: any) {
  return messages.value.findIndex((x: any) => {
    if (m.id && x.id && str(x.id) === str(m.id)) return true
    if (m.clientMsgId && x.clientMsgId && str(x.clientMsgId) === str(m.clientMsgId)) return true
    return false
  })
}

function upsertMessage(raw: any) {
  const m = normMsg(raw)
  const idx = findMsgIndex(m)
  if (idx >= 0) {
    const existed = messages.value[idx]
    messages.value.splice(idx, 1, {
      ...existed,
      ...m,
      _pending: false,
      _failed: false,
      content: m.content && Object.keys(m.content).length ? m.content : existed.content
    })
    return messages.value[idx]
  }
  const lastMax = messages.value.length ? num(messages.value[messages.value.length - 1].seq) : 0
  if (!m.seq || m.seq > lastMax) {
    messages.value.push(m)
    return m
  }
  const pos = messages.value.findIndex((x: any) => num(x.seq) > m.seq)
  if (pos < 0) messages.value.push(m)
  else messages.value.splice(pos, 0, m)
  return m
}

async function activateConv(cid: string) {
  msgLoading.value = true
  loaded = false
  loading.value = true
  try {
    const [detail, r] = await Promise.all([imApi.conversationDetail(cid), imApi.messages(cid, { limit: 30 })])
    activeConv.value = detail
    convRole.value = detail?.role === 'recruiter' ? 'recruiter' : 'user'
    messages.value = ((r && r.list) || []).map(normMsg)
    hasMore.value = !!(r && r.hasMore)
    loaded = true
    loading.value = false
    uni.setNavigationBarTitle({ title: detail?.peer?.name || '聊天' })
    loadBlocks()
    nextTick(() => scrollToBottom())
    if (visible) markReadNow()
  } catch {
    loading.value = false
  } finally {
    msgLoading.value = false
  }
}

async function loadBlocks() {
  const pid = str(activeConv.value?.peer?.userId)
  if (!pid) return
  try {
    const r = await imApi.listBlocks({ pageNum: 1, pageSize: 100 })
    peerBlocked.value = ((r && r.list) || []).some((b: any) => str(b.userId) === pid)
  } catch {
    /* ignore */
  }
}

async function loadMore() {
  if (loadingMore.value || msgLoading.value || !hasMore.value || !messages.value.length) return
  loadingMore.value = true
  try {
    const list = messages.value
    const firstSeq = num(list[0].seq)
    const r = await imApi.messages(convId, { beforeSeq: firstSeq, limit: 30 })
    const older = ((r && r.list) || []).map(normMsg).filter((x: any) => findMsgIndex(x) < 0)
    if (older.length) {
      messages.value = older.concat(messages.value)
      const anchor = rowId(older[0])
      scrollTarget.value = ''
      nextTick(() => {
        setTimeout(() => {
          scrollTarget.value = anchor
        }, 30)
      })
    }
    hasMore.value = !!(r && r.hasMore)
  } catch {
    /* ignore */
  } finally {
    loadingMore.value = false
  }
}

async function markReadNow() {
  const c = activeConv.value
  if (!c) return
  const maxSeq = lastSeqOf(messages.value)
  if (!maxSeq) return
  if (num(c.myLastReadSeq) >= maxSeq) return
  c.myLastReadSeq = maxSeq
  if (c.role === 'recruiter') c.recruiterUnread = 0
  else c.userUnread = 0
  try {
    if (chat.connected) {
      imSocket.send('MSG_READ', { convId: c.convId, seq: maxSeq })
    } else {
      const r = await imApi.markRead(c.convId, { seq: maxSeq })
      if (activeConv.value && str(activeConv.value.convId) === str(c.convId)) {
        activeConv.value.userUnread = num(r.userUnread)
        activeConv.value.recruiterUnread = num(r.recruiterUnread)
        activeConv.value.userLastReadSeq = num(r.userLastReadSeq)
        activeConv.value.recruiterLastReadSeq = num(r.recruiterLastReadSeq)
        if (c.role === 'recruiter') {
          activeConv.value.myLastReadSeq = Math.max(num(activeConv.value.myLastReadSeq), num(r.recruiterLastReadSeq))
          activeConv.value.peerLastReadSeq = num(r.userLastReadSeq)
        } else {
          activeConv.value.myLastReadSeq = Math.max(num(activeConv.value.myLastReadSeq), num(r.userLastReadSeq))
          activeConv.value.peerLastReadSeq = num(r.recruiterLastReadSeq)
        }
      }
      chat.refreshUnread()
    }
  } catch {
    /* ignore */
  }
}

function applySummaryToActive(s: any) {
  const c = activeConv.value
  if (!c || !s || str(s.convId) !== str(c.convId)) return
  if (s.userUnread !== undefined) c.userUnread = num(s.userUnread)
  if (s.recruiterUnread !== undefined) c.recruiterUnread = num(s.recruiterUnread)
  if (s.userLastReadSeq !== undefined) c.userLastReadSeq = num(s.userLastReadSeq)
  if (s.recruiterLastReadSeq !== undefined) c.recruiterLastReadSeq = num(s.recruiterLastReadSeq)
  if (s.contactStatus !== undefined) c.contactStatus = num(s.contactStatus)
  if (s.lastMsgPreview !== undefined) c.lastMsgPreview = s.lastMsgPreview
  if (s.lastMsgAt !== undefined) c.lastMsgAt = s.lastMsgAt
  const mySeq = c.role === 'recruiter' ? num(s.recruiterLastReadSeq) : num(s.userLastReadSeq)
  const peerSeq = c.role === 'recruiter' ? num(s.userLastReadSeq) : num(s.recruiterLastReadSeq)
  if (s.userLastReadSeq !== undefined || s.recruiterLastReadSeq !== undefined) {
    c.myLastReadSeq = Math.max(num(c.myLastReadSeq), mySeq)
    c.peerLastReadSeq = Math.max(num(c.peerLastReadSeq), peerSeq)
  }
}

function kickText(reason: any) {
  const r = str(reason)
  if (r === 'login_other_device') return '你的账号在其他设备登录，当前连接已断开'
  if (r === 'auth_failed') return '登录已失效，请重新登录'
  if (r === 'banned') return '账号已被封禁'
  return r ? `连接已断开：${r}` : '连接已断开'
}

function onFrame(f: WsFrame) {
  const d = f.data || {}
  switch (f.cmd) {
    case 'CONNECTED':
      resyncAfterReconnect()
      break
    case 'MSG_PUSH': {
      if (d.conversation) applySummaryToActive(d.conversation)
      if (d.message) {
        const m = upsertMessage(d.message)
        const fromPeer = str(m.convId) === convId && (str(m.senderId) !== myUserId.value || num(m.senderRole) === 3)
        if (fromPeer && visible) {
          scrollToBottom()
          markReadNow()
        }
      }
      break
    }
    case 'MSG_READ_PUSH': {
      if (str(d.convId) !== convId || !activeConv.value) break
      const seq = num(d.seq)
      if (d.readerId && str(d.readerId) === myUserId.value) {
        activeConv.value.myLastReadSeq = Math.max(num(activeConv.value.myLastReadSeq), seq)
      } else {
        activeConv.value.peerLastReadSeq = Math.max(num(activeConv.value.peerLastReadSeq), seq)
      }
      break
    }
    case 'MSG_UPDATE': {
      if (d.message && str(d.message.convId) === convId) upsertMessage(d.message)
      break
    }
    case 'CONTACT_EXCHANGE': {
      if (d.message && str(d.message.convId) === convId) upsertMessage(d.message)
      if (d.conversation) applySummaryToActive(d.conversation)
      if (d.message && visible) scrollToBottom()
      break
    }
    case 'CONV_UPDATE': {
      if (d.conversation) applySummaryToActive(d.conversation)
      break
    }
    case 'ERROR': {
      if ((f as any).__consumed) break
      uni.showToast({ title: d.message || '操作失败', icon: 'none' })
      if (d.clientMsgId) {
        const m = messages.value.find((x: any) => str(x.clientMsgId) === str(d.clientMsgId) && x._pending)
        if (m) {
          m._pending = false
          m._failed = true
        }
      }
      break
    }
    case 'KICK':
      uni.showToast({ title: kickText(d.reason), icon: 'none' })
      break
    case 'AUTH_FAILED':
      uni.showToast({ title: '登录已失效，请重新登录', icon: 'none' })
      break
    case 'BANNED':
      uni.showToast({ title: '账号已被封禁，无法使用即时通讯', icon: 'none' })
      break
  }
}

async function resyncAfterReconnect() {
  if (resyncing || !convId || !loaded) return
  resyncing = true
  try {
    const after = lastSeqOf(messages.value)
    if (!after) {
      resyncing = false
      await activateConv(convId)
      return
    }
    try {
      const r = await imApi.messages(convId, { afterSeq: after, limit: 50 })
      const list = (r && r.list) || []
      if (list.length) {
        list.forEach((x: any) => upsertMessage(x))
        scrollToBottom()
        if (visible) markReadNow()
      }
    } catch {
      /* ignore */
    }
    try {
      const r2 = await imApi.messages(convId, { limit: 30 })
      ;((r2 && r2.list) || []).forEach((x: any) => upsertMessage(x))
    } catch {
      /* ignore */
    }
    try {
      const detail = await imApi.conversationDetail(convId)
      if (detail) activeConv.value = detail
    } catch {
      /* ignore */
    }
  } finally {
    resyncing = false
  }
}

function applyAck(local: any, ack: any) {
  const m = ack && ack.message ? ack.message : ack || {}
  local.id = str(m.id !== undefined ? m.id : ack && ack.msgId)
  local.seq = num(ack && ack.seq !== undefined ? ack.seq : m.seq)
  local.status = num(ack && ack.status !== undefined ? ack.status : m.status !== undefined ? m.status : 0)
  local.createdAt = str((ack && ack.createdAt) || m.createdAt || local.createdAt)
  if (m.content && Object.keys(m.content).length) local.content = m.content
  local._pending = false
  local._failed = false
}

async function applyAckAndRefresh(local: any, ack: any, viaWs: boolean) {
  applyAck(local, ack)
  if (viaWs && num(local.msgType) === 1 && num(local.seq) > 0) {
    try {
      const r = await imApi.messages(convId, { afterSeq: num(local.seq) - 1, limit: 1 })
      const fresh = ((r && r.list) || []).find((x: any) => num(x.seq) === num(local.seq))
      if (fresh) {
        const prevContent = local.content
        Object.assign(local, normMsg(fresh), { _pending: false, _failed: false })
        if (!local.content || !Object.keys(local.content).length) local.content = prevContent
      }
    } catch {
      /* keep local content */
    }
  }
  chat.refreshUnread()
}

function removeLocal(m: any) {
  const i = messages.value.findIndex((x: any) => x === m)
  if (i >= 0) messages.value.splice(i, 1)
}

async function transmit(local: any) {
  local._pending = true
  local._failed = false
  try {
    if (chat.connected) {
      try {
        const ack = await imSocket.request('MSG_SEND', {
          convId,
          clientMsgId: local.clientMsgId,
          msgType: local.msgType,
          content: local.content
        })
        await applyAckAndRefresh(local, (ack && ack.data) || ack, true)
        return
      } catch (e: any) {
        if (e && e.code) {
          removeLocal(local)
          uni.showToast({ title: e.message || '发送失败', icon: 'none' })
          return
        }
        /* ws transport issue: fallback to REST */
      }
    }
    const res = await imApi.sendMessage(convId, {
      clientMsgId: local.clientMsgId,
      msgType: local.msgType,
      content: local.content
    })
    removeLocal(local)
    const saved = upsertMessage(res && res.message ? res.message : res)
    chat.refreshUnread()
    if (saved && visible) scrollToBottom()
  } catch {
    local._pending = false
    local._failed = true
  }
}

async function doSend(msgType: number, content: any): Promise<boolean> {
  if (!convId) return false
  const local: any = {
    id: '',
    convId,
    seq: 0,
    senderId: myUserId.value,
    senderRole: myRoleNum.value,
    msgType,
    content: content || {},
    clientMsgId: genClientMsgId(),
    status: 0,
    createdAt: nowStr(),
    _pending: true,
    _failed: false
  }
  messages.value.push(local)
  scrollToBottom()
  await transmit(local)
  return !local._failed
}

async function resend(m: any) {
  if (!m || m._pending || !m._failed) return
  await transmit(m)
}

async function sendText() {
  if (sending.value) return
  const text = inputText.value.trim()
  if (!text) {
    uni.showToast({ title: '请输入消息内容', icon: 'none' })
    return
  }
  if (text.length > 2000) {
    uni.showToast({ title: '消息内容不能超过 2000 字', icon: 'none' })
    return
  }
  sending.value = true
  inputText.value = ''
  showEmoji.value = false
  try {
    await doSend(1, { text })
  } finally {
    sending.value = false
  }
}

async function sendEmoji(e: string) {
  showEmoji.value = false
  await doSend(8, { emoji: e })
}

async function onRecall(m: any) {
  const ok = await confirmModal('撤回消息', '确定撤回这条消息？撤回后对方将看到“消息已撤回”。')
  if (!ok) return
  try {
    if (chat.connected) {
      imSocket.send('MSG_RECALL', { convId, msgId: m.id })
    } else {
      const r = await imApi.recall(convId, m.id)
      if (r && r.message) upsertMessage(r.message)
    }
  } catch (e: any) {
    uni.showToast({ title: (e && e.message) || '撤回失败', icon: 'none' })
  }
}

function confirmModal(title: string, content: string): Promise<boolean> {
  return new Promise((resolve) => {
    uni.showModal({
      title,
      content,
      success: (res: any) => resolve(!!(res && res.confirm)),
      fail: () => resolve(false)
    })
  })
}

function resetSheet() {
  sheet.phone = ''
  sheet.wechat = ''
  sheet.remark = ''
  sheet.url = ''
  sheet.fileName = ''
  sheet.attachmentId = ''
  sheet.loading = false
  sheet.message = null
}
function openSheet(mode: string) {
  resetSheet()
  sheet.mode = mode
  showEmoji.value = false
}
function closeSheet() {
  if (sheet.loading) return
  sheet.mode = ''
  resetSheet()
}
function openExchange() {
  openSheet('exchange')
}
function onSheetBlock() {
  sheet.mode = ''
  resetSheet()
  toggleBlock()
}
function onSheetReport() {
  sheet.mode = ''
  resetSheet()
  const peer = activeConv.value?.peer || {}
  const uid = String(peer.userId || '')
  if (!uid) {
    uni.showToast({ title: '无法获取对方信息', icon: 'none' })
    return
  }
  const t = encodeURIComponent(`用户：${peerName.value}`)
  uni.navigateTo({ url: `/pages/content/report?targetType=3&targetId=${uid}&title=${t}` })
}

async function submitExchange() {
  const phone = str(sheet.phone).trim()
  const wechat = str(sheet.wechat).trim()
  const remark = str(sheet.remark).trim()
  if (!phone && !wechat) {
    uni.showToast({ title: '手机号与微信号至少填写一项', icon: 'none' })
    return
  }
  if (phone && !validPhone(phone)) {
    uni.showToast({ title: '手机号格式不正确', icon: 'none' })
    return
  }
  if (sheet.loading) return
  sheet.loading = true
  try {
    const data: any = {}
    if (phone) data.phone = phone
    if (wechat) data.wechat = wechat
    if (remark) data.remark = remark
    const r = await imApi.initiateExchange(convId, data)
    if (r && r.message) {
      upsertMessage(r.message)
      scrollToBottom()
    }
    sheet.loading = false
    closeSheet()
    uni.showToast({ title: '交换申请已发送', icon: 'none' })
  } catch {
    sheet.loading = false
  }
}

async function callRespond(m: any, agree: boolean, extra: any): Promise<boolean> {
  const exchangeId = str(m && m.content ? m.content.exchangeId : m && m.exchangeId)
  if (!exchangeId) {
    uni.showToast({ title: '交换申请信息缺失', icon: 'none' })
    return false
  }
  try {
    const r = await imApi.respondExchange(exchangeId, { agree, ...extra })
    if (r && r.message) upsertMessage(r.message)
    uni.showToast({ title: agree ? '已同意交换，双方可见联系方式' : '已拒绝交换', icon: 'none' })
    return true
  } catch {
    return false
  }
}

async function openRespond(m: any, agree: boolean) {
  if (!agree) {
    const ok = await confirmModal('拒绝交换', '确定拒绝对方的联系方式交换申请？')
    if (ok) await callRespond(m, false, {})
    return
  }
  openSheet('respond')
  sheet.message = m
}

async function submitRespond() {
  const phone = str(sheet.phone).trim()
  const wechat = str(sheet.wechat).trim()
  if (!phone && !wechat) {
    uni.showToast({ title: '请至少填写你的手机号或微信号', icon: 'none' })
    return
  }
  if (phone && !validPhone(phone)) {
    uni.showToast({ title: '手机号格式不正确', icon: 'none' })
    return
  }
  if (sheet.loading) return
  sheet.loading = true
  const extra: any = {}
  if (phone) extra.phone = phone
  if (wechat) extra.wechat = wechat
  const ok = await callRespond(sheet.message, true, extra)
  sheet.loading = false
  if (ok) closeSheet()
}

async function submitImage() {
  const url = str(sheet.url).trim()
  if (!/^https?:\/\//i.test(url)) {
    uni.showToast({ title: '请输入 http/https 开头的图片地址', icon: 'none' })
    return
  }
  if (sheet.loading) return
  sheet.loading = true
  try {
    const ok = await doSend(2, { url })
    sheet.loading = false
    if (ok) closeSheet()
  } catch {
    sheet.loading = false
  }
}

async function submitResume() {
  const attachmentId = str(sheet.attachmentId).trim()
  const url = str(sheet.url).trim()
  if (!attachmentId && !url) {
    uni.showToast({ title: '请至少填写附件 ID 或文件地址', icon: 'none' })
    return
  }
  if (sheet.loading) return
  sheet.loading = true
  try {
    const content: any = { fileName: str(sheet.fileName).trim() || '附件简历' }
    if (attachmentId) content.attachmentId = attachmentId
    if (url) content.url = url
    const ok = await doSend(3, content)
    sheet.loading = false
    if (ok) closeSheet()
  } catch {
    sheet.loading = false
  }
}

async function toggleBlock() {
  const pid = str(activeConv.value?.peer?.userId)
  if (!pid) return
  if (peerBlocked.value) {
    try {
      await imApi.unblock(pid)
      peerBlocked.value = false
      uni.showToast({ title: '已解除拉黑', icon: 'none' })
    } catch {
      /* toast by request */
    }
    return
  }
  const ok = await confirmModal('拉黑用户', '拉黑后对方将无法给你发送消息，确定拉黑？')
  if (!ok) return
  try {
    await imApi.block(pid)
    peerBlocked.value = true
    uni.showToast({ title: '已拉黑对方', icon: 'none' })
  } catch {
    /* toast by request */
  }
}

function previewImage(url: string) {
  if (!url) return
  uni.previewImage({ urls: [url], current: url })
}
function openAttachment(url: string) {
  if (!url) return
  const g: any = globalThis as any
  const loc = g && g.location
  const isH5 = !!loc && typeof loc.href === 'string' && (loc.protocol === 'http:' || loc.protocol === 'https:') && !g.plus
  if (isH5 && typeof g.open === 'function') {
    g.open(url, '_blank')
    return
  }
  uni.showLoading({ title: '下载中...' })
  uni.downloadFile({
    url,
    success: (res: any) => {
      uni.hideLoading()
      if (res && res.statusCode === 200 && res.tempFilePath) {
        uni.openDocument({
          filePath: res.tempFilePath,
          success: () => undefined,
          fail: () => uni.showToast({ title: '打开文件失败', icon: 'none' })
        })
      } else {
        uni.showToast({ title: '下载失败', icon: 'none' })
      }
    },
    fail: () => {
      uni.hideLoading()
      uni.showToast({ title: '下载失败', icon: 'none' })
    }
  })
}
function callPhone(phone: string) {
  if (!phone) return
  uni.makePhoneCall({ phoneNumber: phone, fail: () => undefined })
}
function copyText(text: string) {
  if (!text) return
  uni.setClipboardData({
    data: text,
    success: () => uni.showToast({ title: '已复制', icon: 'none' })
  })
}
function goJob() {
  const jid = str(activeConv.value?.job?.jobId)
  if (jid) uni.navigateTo({ url: '/pages/jobs/detail?id=' + jid })
  else uni.showToast({ title: '职位信息缺失', icon: 'none' })
}
function openJobCard(content: any) {
  const jid = str(content?.jobId)
  if (jid) uni.navigateTo({ url: '/pages/jobs/detail?id=' + jid })
}

onLoad((options: any) => {
  convId = str(options && options.convId)
  offFrame = imSocket.onFrame(onFrame)
})

onShow(() => {
  visible = true
  if (!store.token) {
    uni.showToast({ title: '请先登录', icon: 'none' })
    setTimeout(() => {
      uni.navigateBack()
    }, 500)
    return
  }
  chat.connect()
  if (!convId) {
    loading.value = false
    return
  }
  if (!loaded) activateConv(convId)
  else markReadNow()
})

onHide(() => {
  visible = false
})

onUnload(() => {
  visible = false
  if (offFrame) {
    offFrame()
    offFrame = null
  }
})
</script>

<style scoped>
.chat-page { display: flex; flex-direction: column; height: 100vh; background: #f2f8f8; box-sizing: border-box; }
.loading-page { flex: 1; display: flex; align-items: center; justify-content: center; color: #8fa2a3; font-size: 27rpx; }
.peer-card { background: #fff; padding: 20rpx 24rpx; border-bottom: 1rpx solid #e8f0f0; }
.peer-title-row { display: flex; align-items: center; flex-wrap: wrap; gap: 12rpx; }
.peer-name { font-size: 32rpx; font-weight: 700; color: #1f2d2f; }
.peer-sub { font-size: 23rpx; color: #5f7375; }
.peer-state { font-size: 21rpx; color: #8fa2a3; background: #f4f4f5; padding: 2rpx 10rpx; border-radius: 6rpx; }
.peer-state.online { color: #67c23a; background: #f0f9eb; }
.peer-job { margin-top: 12rpx; display: flex; align-items: center; flex-wrap: wrap; gap: 10rpx; font-size: 23rpx; }
.job-title { color: #1f2d2f; font-weight: 600; }
.job-salary { color: #f56c6c; }
.job-co { color: #8fa2a3; }
.job-link { color: #0aa59c; margin-left: auto; }
.peer-ops { margin-top: 16rpx; display: flex; gap: 16rpx; }
.peer-op { font-size: 23rpx; color: #0aa59c; background: #e8f8f7; padding: 8rpx 18rpx; border-radius: 8rpx; }
.peer-op.danger { color: #f56c6c; background: #fef0f0; }
.chat-body { flex: 1; min-height: 0; padding: 16rpx 24rpx; box-sizing: border-box; }
.tip-row { text-align: center; color: #a9b8b9; font-size: 22rpx; padding: 14rpx 0; }
.empty-chat { text-align: center; color: #8fa2a3; font-size: 26rpx; padding: 120rpx 0; }
.bottom-anchor { height: 20rpx; }
.sys-row { display: flex; justify-content: center; padding: 14rpx 0; }
.sys-text { font-size: 22rpx; color: #8fa2a3; background: #ebedf0; padding: 6rpx 18rpx; border-radius: 20rpx; max-width: 80%; text-align: center; }
.msg-row { display: flex; align-items: flex-start; margin-bottom: 26rpx; }
.msg-row.mine { flex-direction: row-reverse; }
.msg-avatar { width: 68rpx; height: 68rpx; border-radius: 50%; background: #8fa2a3; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 28rpx; font-weight: 700; flex-shrink: 0; }
.msg-avatar.mine { background: #0aa59c; }
.msg-col { max-width: 72%; margin: 0 16rpx; display: flex; flex-direction: column; }
.msg-row.mine .msg-col { align-items: flex-end; }
.msg-meta { font-size: 21rpx; color: #a9b8b9; margin-bottom: 8rpx; }
.msg-bubble { background: #fff; border-radius: 14rpx; padding: 18rpx 22rpx; color: #1f2d2f; font-size: 28rpx; line-height: 1.5; word-break: break-all; }
.msg-bubble.mine { background: #0aa59c; color: #fff; }
.msg-text { font-size: 28rpx; line-height: 1.5; white-space: pre-wrap; }
.msg-notice { display: block; margin-top: 8rpx; font-size: 21rpx; opacity: 0.8; }
.msg-review { display: block; margin-top: 8rpx; font-size: 21rpx; color: #e6a23c; }
.msg-bubble.mine .msg-review { color: #fdf6ec; }
.recalled { font-size: 24rpx; color: #8fa2a3; font-style: italic; }
.msg-plain { font-size: 26rpx; opacity: 0.85; }
.msg-emoji { font-size: 56rpx; line-height: 1.2; }
.msg-img { width: 320rpx; border-radius: 10rpx; display: block; background: #e8f8f7; }
.msg-foot { margin-top: 8rpx; display: flex; align-items: center; gap: 14rpx; font-size: 21rpx; }
.msg-row.mine .msg-foot { justify-content: flex-end; }
.muted { color: #8fa2a3; }
.failed { color: #f56c6c; }
.recall { color: #0aa59c; }
.resume-card { display: flex; flex-direction: column; gap: 8rpx; }
.rc-title { font-size: 27rpx; font-weight: 600; }
.rc-link { font-size: 23rpx; color: #0aa59c; }
.msg-bubble.mine .rc-link { color: #d3f1ef; }
.job-card { display: flex; flex-direction: column; gap: 6rpx; min-width: 320rpx; }
.jc-title { font-size: 28rpx; font-weight: 600; }
.jc-salary { font-size: 24rpx; color: #f56c6c; }
.msg-bubble.mine .jc-salary { color: #fde2e2; }
.jc-co { font-size: 22rpx; opacity: 0.8; }
.jc-link { font-size: 22rpx; color: #0aa59c; margin-top: 6rpx; }
.msg-bubble.mine .jc-link { color: #d3f1ef; }
.ex-card { display: flex; flex-direction: column; gap: 10rpx; min-width: 360rpx; }
.ex-head { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; }
.ex-title { font-size: 27rpx; font-weight: 600; }
.ex-status { font-size: 21rpx; padding: 2rpx 12rpx; border-radius: 6rpx; background: rgba(0, 0, 0, 0.08); }
.ex-status.s2 { background: #f0f9eb; color: #67c23a; }
.ex-status.s3 { background: #fef0f0; color: #f56c6c; }
.ex-status.s4 { background: #f4f4f5; color: #8fa2a3; }
.ex-line { font-size: 24rpx; display: flex; align-items: center; gap: 10rpx; flex-wrap: wrap; }
.ex-line.muted { opacity: 0.75; font-size: 22rpx; }
.strong { font-weight: 700; }
.ex-act { color: #0aa59c; font-size: 22rpx; }
.msg-bubble.mine .ex-act { color: #d3f1ef; }
.ex-ops { display: flex; gap: 16rpx; margin-top: 8rpx; }
.input-bar { background: #fff; border-top: 1rpx solid #e8f0f0; padding: 12rpx 20rpx 20rpx; box-sizing: border-box; }
.input-tools { display: flex; align-items: center; gap: 20rpx; margin-bottom: 10rpx; }
.tool-btn { font-size: 25rpx; color: #0aa59c; }
.tool-tip { font-size: 21rpx; color: #e6a23c; margin-left: auto; }
.emoji-panel { display: flex; flex-wrap: wrap; gap: 8rpx; padding: 10rpx 0 14rpx; max-height: 220rpx; overflow-y: auto; border-top: 1rpx solid #f2f6fc; }
.emoji-item { font-size: 44rpx; width: 76rpx; height: 76rpx; line-height: 76rpx; text-align: center; }
.input-row { display: flex; align-items: flex-end; gap: 16rpx; }
.input-box { flex: 1; min-height: 70rpx; max-height: 200rpx; background: #f2f8f8; border-radius: 12rpx; padding: 14rpx 18rpx; font-size: 28rpx; box-sizing: border-box; width: auto; }
.send-btn { flex-shrink: 0; margin: 0; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); z-index: 99; display: flex; flex-direction: column; justify-content: flex-end; }
.sheet { background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 28rpx 28rpx 40rpx; max-height: 80vh; overflow-y: auto; }
.sheet-title { display: block; font-size: 30rpx; font-weight: 600; margin-bottom: 20rpx; text-align: center; }
.sheet-input { height: 78rpx; line-height: 78rpx; background: #f2f8f8; border-radius: 10rpx; padding: 0 20rpx; font-size: 27rpx; margin-bottom: 16rpx; }
.sheet-tip { display: block; font-size: 22rpx; color: #8fa2a3; margin-bottom: 20rpx; }
.sheet-btns { display: flex; justify-content: flex-end; gap: 20rpx; margin-top: 10rpx; }
.action-item { padding: 26rpx 0; text-align: center; font-size: 29rpx; border-bottom: 1rpx solid #f2f6fc; color: #1f2d2f; }
.action-item.cancel { border-bottom: none; color: #8fa2a3; margin-top: 8rpx; }
</style>
