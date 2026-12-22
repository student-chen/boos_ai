<template>
  <div class="im-page">
    <el-card class="im-card" shadow="never">
      <div class="im-wrap">
        <!-- 左侧会话列表 -->
        <div class="im-side">
          <div class="side-head">
            <span class="side-title">消息</span>
            <div class="side-tools">
              <el-tag size="small" :type="connTag">{{ connText }}</el-tag>
              <el-button v-if="wsStatus !== 'connected'" size="small" link type="primary" @click="reconnect">重连</el-button>
            </div>
          </div>
          <div v-loading="convLoading" class="conv-list">
            <el-empty v-if="!convLoading && !convs.length" description="暂无会话" :image-size="56" />
            <div
              v-for="c in convs"
              :key="c.convId"
              class="conv-item"
              :class="{ active: String(c.convId) === activeConvId }"
              @click="selectConv(c)"
            >
              <el-badge :value="num(c.unread)" :hidden="!num(c.unread)" :max="99" class="conv-badge">
                <el-avatar :size="42" :src="c.peer?.avatar || undefined">{{ firstChar(c.peer?.name) }}</el-avatar>
              </el-badge>
              <div class="conv-main">
                <div class="conv-line">
                  <span class="conv-name">{{ c.peer?.name || '用户' }}</span>
                  <span class="conv-time">{{ shortTime(c.lastMsgAt) }}</span>
                </div>
                <div class="conv-line">
                  <span class="conv-preview">{{ c.lastMsgPreview || '暂无消息' }}</span>
                </div>
                <div class="conv-sub">
                  <span class="conv-job">{{ c.job?.title || '' }}</span>
                  <span v-if="c.peer?.online" class="online-tag">在线</span>
                </div>
              </div>
            </div>
            <div v-if="convs.length < convTotal" class="more-row">
              <el-button size="small" link type="primary" :loading="convLoading" @click="loadConvs(convPageNum + 1, true)">加载更多会话</el-button>
            </div>
          </div>
        </div>

        <!-- 右侧聊天区 -->
        <div class="im-chat">
          <template v-if="activeConvId && activeConv">
            <div class="chat-head">
              <div class="chat-peer">
                <div class="peer-name">
                  {{ activeConv.peer?.name || '用户' }}
                  <span v-if="activeConv.peer?.title" class="peer-sub">{{ activeConv.peer.title }}</span>
                  <el-tag size="small" :type="activeConv.peer?.online ? 'success' : 'info'" effect="plain" style="margin-left: 8px">
                    {{ activeConv.peer?.online ? '在线' : (activeConv.peer?.activeText || '离线') }}
                  </el-tag>
                </div>
                <div class="peer-job">
                  <span>{{ activeConv.job?.title }} · {{ activeConv.job?.salaryText }} · {{ activeConv.company?.name }}</span>
                  <router-link v-if="activeConv.job?.jobId" :to="`/job/${activeConv.job.jobId}`" class="job-link">查看职位</router-link>
                </div>
              </div>
              <div class="chat-ops">
                <el-button size="small" type="primary" @click="openExchange">交换联系方式</el-button>
                <el-button size="small" :type="peerBlocked ? 'info' : 'danger'" plain @click="toggleBlock">
                  {{ peerBlocked ? '解除拉黑' : '拉黑' }}
                </el-button>
              </div>
            </div>

            <div ref="chatBody" v-loading="msgLoading" class="chat-body" @scroll.passive="onChatScroll">
              <div v-if="hasMore" class="load-more-row">
                <el-button size="small" link type="primary" :loading="loadingMore" @click="loadMore">加载更早消息</el-button>
              </div>
              <div v-else-if="messages.length" class="no-more">没有更多消息了</div>

              <template v-for="m in messages" :key="m.id || m.clientMsgId">
                <div v-if="isSystem(m)" class="sys-msg">
                  <span>{{ systemText(m) }}</span>
                </div>
                <div v-else class="msg-row" :class="{ mine: isMine(m) }">
                  <el-avatar :size="34" :src="rowAvatar(m)" class="msg-avatar">{{ firstChar(rowName(m)) }}</el-avatar>
                  <div class="msg-col">
                    <div class="msg-meta">{{ rowName(m) }} · {{ shortTime(m.createdAt) }}</div>
                    <div class="msg-bubble" :class="{ mine: isMine(m), plain: isMine(m) && [1, 2, 8].includes(num(m.msgType)) }">
                      <!-- 撤回 -->
                      <span v-if="m.status === 1" class="recalled">消息已撤回</span>

                      <!-- 文本 -->
                      <template v-else-if="m.msgType === 1">
                        <div class="text-body">{{ m.content?.text }}</div>
                        <div v-if="m.content?.notice" class="msg-notice">{{ m.content.notice }}</div>
                        <div v-if="m.content?.review" class="msg-review">内容含敏感信息，需人工审核</div>
                      </template>

                      <!-- 表情 -->
                      <template v-else-if="m.msgType === 8">
                        <span class="emoji-body">{{ m.content?.emoji }}</span>
                      </template>

                      <!-- 图片 -->
                      <template v-else-if="m.msgType === 2">
                        <el-image
                          v-if="m.content?.url"
                          :src="m.content.url"
                          :preview-src-list="[m.content.url]"
                          fit="cover"
                          preview-teleported
                          class="img-msg"
                        >
                          <template #error><span class="muted">[图片加载失败]</span></template>
                        </el-image>
                        <span v-else class="muted">[图片]</span>
                      </template>

                      <!-- 附件简历 -->
                      <template v-else-if="m.msgType === 3">
                        <div class="resume-card">
                          <div class="rc-title">{{ m.content?.fileName || '附件简历' }}</div>
                          <div class="rc-ops">
                            <el-link v-if="m.content?.url" :href="m.content.url" target="_blank" type="primary" :underline="false">查看 / 下载简历</el-link>
                            <span v-else class="muted">附件简历已发送</span>
                          </div>
                        </div>
                      </template>

                      <!-- 职位卡片 -->
                      <template v-else-if="m.msgType === 4">
                        <div class="job-card" @click="openJob(m.content)">
                          <div class="jc-title">{{ m.content?.title || '职位' }}</div>
                          <div class="jc-salary">{{ m.content?.salaryText || '' }}</div>
                          <div class="jc-co">{{ m.content?.companyName || '' }} · {{ m.content?.cityName || '' }}</div>
                        </div>
                      </template>

                      <!-- 联系方式交换 -->
                      <template v-else-if="m.msgType === 6">
                        <div class="exchange-card">
                          <div class="ex-head">
                            <span>联系方式交换</span>
                            <el-tag size="small" :type="exStatusTag(m.content?.status)">{{ exStatusText(m.content?.status) }}</el-tag>
                          </div>
                          <div v-if="num(m.content?.status) === 1" class="ex-body">
                            <div v-if="m.content?.isRequester">你已发起联系方式交换，等待对方同意</div>
                            <div v-else>对方请求与你交换联系方式</div>
                            <div v-if="m.content?.remark" class="ex-remark">备注：{{ m.content.remark }}</div>
                            <div v-if="m.content?.myPhone || m.content?.myWechat" class="ex-line muted">
                              我的：{{ m.content?.myPhone ? '手机 ' + m.content.myPhone : '' }} {{ m.content?.myWechat ? '微信 ' + m.content.myWechat : '' }}
                            </div>
                            <div v-if="!m.content?.isRequester" class="ex-ops">
                              <el-button size="small" type="primary" @click="openRespond(m, true)">同意交换</el-button>
                              <el-button size="small" @click="openRespond(m, false)">拒绝</el-button>
                            </div>
                          </div>
                          <div v-else-if="num(m.content?.status) === 2" class="ex-body">
                            <div v-if="m.content?.phone" class="ex-line">对方手机：<b>{{ m.content.phone }}</b></div>
                            <div v-if="m.content?.wechat" class="ex-line">对方微信：<b>{{ m.content.wechat }}</b></div>
                            <div v-if="m.content?.myPhone || m.content?.myWechat" class="ex-line muted">
                              我的：{{ m.content?.myPhone ? '手机 ' + m.content.myPhone : '' }} {{ m.content?.myWechat ? '微信 ' + m.content.myWechat : '' }}
                            </div>
                            <div v-if="m.content?.agreedAt" class="muted">同意时间：{{ m.content.agreedAt }}</div>
                          </div>
                          <div v-else class="ex-body">
                            <span class="muted">{{ num(m.content?.status) === 3 ? (m.content?.isRequester ? '对方已拒绝本次交换' : '你已拒绝本次交换') : '该交换申请已过期' }}</span>
                            <div v-if="m.content?.isRequester" style="margin-top: 8px">
                              <el-button size="small" type="primary" plain @click="openExchange">重新发起交换</el-button>
                            </div>
                          </div>
                        </div>
                      </template>

                      <!-- 面试邀请 / 系统通知 / 其他 -->
                      <template v-else>
                        <div class="text-body">{{ genericText(m) }}</div>
                      </template>
                    </div>
                    <div class="msg-foot">
                      <span v-if="m._pending" class="muted">发送中...</span>
                      <span v-else-if="m._failed" class="failed">发送失败，<el-link type="danger" :underline="false" @click="resend(m)">重发</el-link></span>
                      <span v-if="isMine(m) && m.status === 0 && !m._pending && !m._failed && num(m.seq) > 0" class="muted">
                        {{ num(m.seq) <= peerLastReadSeq ? '已读' : '未读' }}
                      </span>
                      <el-link v-if="canRecall(m)" type="info" :underline="false" class="recall-link" @click="onRecall(m)">撤回</el-link>
                    </div>
                  </div>
                </div>
              </template>
            </div>

            <div class="chat-input">
              <div class="input-tools">
                <el-popover placement="top-start" :width="264" trigger="click">
                  <template #reference>
                    <el-button size="small" text>表情</el-button>
                  </template>
                  <div class="emoji-grid">
                    <span v-for="e in emojis" :key="e" class="emoji-item" @click="sendEmoji(e)">{{ e }}</span>
                  </div>
                </el-popover>
                <el-button size="small" text @click="openImage">图片</el-button>
                <el-button size="small" text @click="openResume">附件简历</el-button>
                <span class="muted" style="margin-left: auto; font-size: 12px">Enter 发送 · Shift+Enter 换行</span>
              </div>
              <el-input
                v-model="inputText"
                type="textarea"
                :rows="3"
                resize="none"
                maxlength="2000"
                placeholder="输入消息内容，按 Enter 发送"
                @keydown="onInputKeydown"
              />
              <div class="send-row">
                <span class="muted" style="font-size: 12px">{{ inputText.length }}/2000</span>
                <el-button type="primary" :loading="sending" @click="sendText">发送</el-button>
              </div>
            </div>
          </template>

          <div v-else class="chat-empty">
            <el-empty :description="convLoading ? '加载中...' : '请选择左侧会话开始聊天'" />
          </div>
        </div>
      </div>
    </el-card>

    <!-- 发起交换联系方式 -->
    <el-dialog v-model="exchangeDlg.visible" title="交换联系方式" width="460px" append-to-body>
      <el-form label-width="80px">
        <el-form-item label="我的手机">
          <el-input v-model="exchangeDlg.phone" maxlength="11" placeholder="选填：同意后对方可见（1 开头 11 位手机号）" />
        </el-form-item>
        <el-form-item label="我的微信">
          <el-input v-model="exchangeDlg.wechat" maxlength="64" placeholder="选填：同意后对方可见" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="exchangeDlg.remark" maxlength="255" placeholder="选填：如“方便电话沟通面试时间”" />
        </el-form-item>
        <div class="muted" style="font-size: 12px; padding-left: 80px">手机号与微信号至少填写一项；对方同意后双方才能看到明文。</div>
      </el-form>
      <template #footer>
        <el-button @click="exchangeDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="exchangeDlg.loading" @click="submitExchange">发送交换申请</el-button>
      </template>
    </el-dialog>

    <!-- 响应交换联系方式 -->
    <el-dialog v-model="respondDlg.visible" title="同意交换联系方式" width="460px" append-to-body>
      <el-form label-width="80px">
        <el-form-item label="我的手机">
          <el-input v-model="respondDlg.phone" maxlength="11" placeholder="选填：同意后对方可见" />
        </el-form-item>
        <el-form-item label="我的微信">
          <el-input v-model="respondDlg.wechat" maxlength="64" placeholder="选填：同意后对方可见" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="respondDlg.remark" maxlength="255" placeholder="选填" />
        </el-form-item>
        <div class="muted" style="font-size: 12px; padding-left: 80px">手机号与微信号至少填写一项，同意后双方可见对方的明文联系方式。</div>
      </el-form>
      <template #footer>
        <el-button @click="respondDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="respondDlg.loading" @click="submitRespond">确认同意</el-button>
      </template>
    </el-dialog>

    <!-- 发送图片 -->
    <el-dialog v-model="imageDlg.visible" title="发送图片" width="460px" append-to-body>
      <el-form label-width="80px">
        <el-form-item label="图片地址">
          <el-input v-model="imageDlg.url" placeholder="https://... 图片 URL" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="imageDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="imageDlg.loading" @click="submitImage">发送</el-button>
      </template>
    </el-dialog>

    <!-- 发送附件简历 -->
    <el-dialog v-model="resumeDlg.visible" title="发送附件简历" width="480px" append-to-body>
      <el-form label-width="90px">
        <el-form-item label="简历名称">
          <el-input v-model="resumeDlg.fileName" maxlength="100" placeholder="如：张三-Java开发-5年.pdf" />
        </el-form-item>
        <el-form-item label="附件ID">
          <el-input v-model="resumeDlg.attachmentId" placeholder="选填：简历附件 ID" />
        </el-form-item>
        <el-form-item label="文件地址">
          <el-input v-model="resumeDlg.url" placeholder="选填：简历附件下载 URL" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resumeDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="resumeDlg.loading" @click="submitResume">发送</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { imApi } from '@/api'
import { getAccessToken } from '@/api/http'
import { imSocket, type WsFrame } from '@/utils/imSocket'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const wsStatus = imSocket.status
const connText = computed(() => (wsStatus.value === 'connected' ? '已连接' : wsStatus.value === 'connecting' ? '连接中' : '未连接'))
const connTag = computed(() => (wsStatus.value === 'connected' ? 'success' : wsStatus.value === 'connecting' ? 'warning' : 'info'))

const num = (v: any) => {
  const n = Number(v)
  return Number.isFinite(n) ? n : 0
}
const str = (v: any) => (v === null || v === undefined ? '' : String(v))
const firstChar = (s: any) => (str(s).trim() ? str(s).trim().slice(0, 1) : '?')

const role = computed<'user' | 'recruiter'>(() => (route.meta.recruiter || route.path.startsWith('/recruiter') ? 'recruiter' : 'user'))
const myRoleNum = computed(() => (role.value === 'recruiter' ? 2 : 1))
const myUserId = computed(() => str(store.me?.id ?? store.me?.userId))

// ---------------- 会话列表 ----------------
const convs = ref<any[]>([])
const convTotal = ref(0)
const convPageNum = ref(1)
const convLoading = ref(false)

function normConv(c: any) {
  return {
    ...c,
    convId: str(c.convId),
    unread: num(c.unread),
    userUnread: num(c.userUnread),
    recruiterUnread: num(c.recruiterUnread),
    myLastReadSeq: num(c.myLastReadSeq),
    peerLastReadSeq: num(c.peerLastReadSeq),
    contactStatus: num(c.contactStatus),
    lastMsgType: num(c.lastMsgType)
  }
}

async function loadConvs(p = 1, append = false) {
  convLoading.value = true
  try {
    const r = await imApi.listConversations({ role: role.value, pageNum: p, pageSize: 20 })
    const list = (r.list || []).map(normConv)
    if (append) {
      const existed = new Set(convs.value.map((x: any) => str(x.convId)))
      convs.value = [...convs.value, ...list.filter((x: any) => !existed.has(str(x.convId)))]
    } else {
      convs.value = list
    }
    convTotal.value = num(r.total)
    convPageNum.value = p
  } catch {
    /* toast by interceptor */
  } finally {
    convLoading.value = false
  }
}

// ---------------- 当前会话与消息 ----------------
const activeConvId = ref('')
const activeConv = ref<any>(null)
const messages = ref<any[]>([])
const msgLoading = ref(false)
const loadingMore = ref(false)
const hasMore = ref(false)
const peerBlocked = ref(false)
const chatBody = ref<HTMLElement | null>(null)
const inputText = ref('')
const sending = ref(false)

const peerLastReadSeq = computed(() => num(activeConv.value?.peerLastReadSeq))

function normMsg(m: any) {
  return {
    ...m,
    id: str(m.id),
    convId: str(m.convId),
    seq: num(m.seq),
    senderId: str(m.senderId),
    senderRole: num(m.senderRole),
    msgType: num(m.msgType),
    status: num(m.status),
    content: m.content || {},
    clientMsgId: str(m.clientMsgId),
    createdAt: str(m.createdAt),
    _pending: false,
    _failed: false
  }
}

function lastSeqOf(list: any[]) {
  let max = 0
  for (const m of list) {
    if (!m._pending && !m._failed && num(m.seq) > max) max = num(m.seq)
  }
  return max
}

function scrollToBottom(force = false) {
  nextTick(() => {
    const el = chatBody.value
    if (el && (force || el.scrollHeight - el.scrollTop - el.clientHeight < 220)) {
      el.scrollTop = el.scrollHeight
    }
  })
}

async function activateConv(cid: string) {
  if (!cid) return
  activeConvId.value = cid
  activeConv.value = null
  messages.value = []
  hasMore.value = false
  peerBlocked.value = false
  msgLoading.value = true
  try {
    const [detail, r] = await Promise.all([imApi.conversationDetail(cid), imApi.messages(cid, { limit: 30 })])
    if (activeConvId.value !== cid) return
    activeConv.value = detail
    messages.value = (r.list || []).map(normMsg)
    hasMore.value = !!r.hasMore
    await nextTick()
    scrollToBottom(true)
    markReadNow()
  } catch {
    /* toast by interceptor */
  } finally {
    if (activeConvId.value === cid) msgLoading.value = false
  }
}

function selectConv(c: any) {
  const cid = str(c.convId)
  if (cid === activeConvId.value) return
  router.replace({ path: route.path, query: { ...route.query, convId: cid } })
}

watch(
  () => route.query.convId,
  (v) => {
    const cid = v ? str(v) : ''
    if (cid && cid !== activeConvId.value) activateConv(cid)
    if (!cid && activeConvId.value) {
      activeConvId.value = ''
      activeConv.value = null
      messages.value = []
    }
  }
)

async function loadMore() {
  if (loadingMore.value || !hasMore.value || !activeConvId.value || !messages.value.length) return
  const cid = activeConvId.value
  const firstSeq = num(messages.value[0].seq)
  if (!firstSeq) return
  loadingMore.value = true
  const el = chatBody.value
  const prevHeight = el ? el.scrollHeight : 0
  try {
    const r = await imApi.messages(cid, { beforeSeq: firstSeq, limit: 30 })
    if (activeConvId.value !== cid) return
    const existed = new Set(messages.value.map((x: any) => x.id))
    const older = (r.list || []).map(normMsg).filter((m: any) => !existed.has(m.id))
    messages.value = [...older, ...messages.value]
    hasMore.value = !!r.hasMore
    await nextTick()
    if (el) el.scrollTop = el.scrollHeight - prevHeight
  } catch {
    /* toast by interceptor */
  } finally {
    loadingMore.value = false
  }
}

function onChatScroll() {
  const el = chatBody.value
  if (!el) return
  if (el.scrollTop <= 8 && hasMore.value && !loadingMore.value && !msgLoading.value) {
    loadMore()
  }
}

// ---------------- 消息展示辅助 ----------------
function isMine(m: any) {
  return m.senderId === myUserId.value
}
function isSystem(m: any) {
  return num(m.senderRole) === 3 || num(m.msgType) === 4 || num(m.msgType) === 7
}
function rowName(m: any) {
  if (isMine(m)) return '我'
  return activeConv.value?.peer?.name || (num(m.senderRole) === 2 ? '招聘者' : '求职者')
}
function rowAvatar(m: any) {
  if (isMine(m)) return store.me?.avatar || undefined
  return activeConv.value?.peer?.avatar || undefined
}
function systemText(m: any) {
  if (num(m.msgType) === 4) return `[职位] ${m.content?.title || ''}`
  return genericText(m)
}
function genericText(m: any) {
  const c = m.content || {}
  if (num(m.msgType) === 5) return `[面试邀请] ${c.title || c.jobTitle || ''} ${c.startTime || ''} ${c.address || c.meetingUrl || ''}`.trim()
  if (num(m.msgType) === 7) return c.text || c.title || '[系统通知]'
  return c.text || c.title || c.notice || c.fileName || '[消息]'
}
function shortTime(t: any) {
  const s = str(t)
  if (!s) return ''
  return s.length >= 16 ? s.slice(5, 16) : s
}
function exStatusText(s: any) {
  const n = num(s)
  return n === 1 ? '待处理' : n === 2 ? '已同意' : n === 3 ? '已拒绝' : n === 4 ? '已过期' : '未知'
}
function exStatusTag(s: any) {
  const n = num(s)
  return n === 1 ? 'warning' : n === 2 ? 'success' : n === 3 ? 'danger' : 'info'
}
function openJob(content: any) {
  const jid = str(content?.jobId)
  if (jid) router.push(`/job/${jid}`)
}

const emojis = ['😀', '😁', '😂', '🤣', '😊', '😍', '🤔', '😎', '😅', '😭', '👍', '👏', '🙏', '💪', '🤝', '🎉', '❤️', '🌹', '☕', '🔥', '✅', '👌', '💯', '🙌']

// ---------------- 消息插入与发送 ----------------
function upsertMessage(m: any): any {
  let idx = -1
  if (m.id) idx = messages.value.findIndex((x: any) => x.id && x.id === m.id)
  if (idx < 0 && m.clientMsgId) idx = messages.value.findIndex((x: any) => x.clientMsgId && x.clientMsgId === m.clientMsgId)
  if (idx >= 0) {
    const old = messages.value[idx]
    messages.value[idx] = { ...old, ...m, _pending: false, _failed: false }
    return messages.value[idx]
  }
  if (m.convId && m.convId === activeConvId.value) {
    const seq = num(m.seq)
    const lastSeq = lastSeqOf(messages.value)
    if (!seq || seq > lastSeq) {
      messages.value.push(m)
    } else {
      const pos = messages.value.findIndex((x: any) => !x._pending && !x._failed && num(x.seq) > seq)
      if (pos >= 0) messages.value.splice(pos, 0, m)
      else messages.value.push(m)
    }
  }
  return m
}

let clientSeq = 0
function genClientMsgId() {
  return 'web-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 8) + (++clientSeq)
}
function nowStr() {
  const d = new Date()
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

async function doSend(msgType: number, content: any) {
  const convId = activeConvId.value
  if (!convId) return
  const clientMsgId = genClientMsgId()
  const local: any = {
    id: '',
    convId,
    seq: 0,
    senderId: myUserId.value,
    senderRole: myRoleNum.value,
    msgType,
    content,
    clientMsgId,
    status: 0,
    createdAt: nowStr(),
    _pending: true,
    _failed: false
  }
  messages.value.push(local)
  scrollToBottom(true)
  await transmit(local, convId)
}

function applyAck(local: any, a: any) {
  local.id = str(a.msgId ?? a.id)
  local.seq = num(a.seq)
  local.status = num(a.status ?? 0)
  local.createdAt = a.createdAt || local.createdAt
  if (a.content) local.content = a.content
  local._pending = false
  local._failed = false
}

async function transmit(local: any, convId: string) {
  try {
    if (wsStatus.value === 'connected') {
      let frame: WsFrame
      try {
        frame = await imSocket.request('MSG_SEND', {
          convId,
          clientMsgId: local.clientMsgId,
          msgType: local.msgType,
          content: local.content
        })
      } catch (e: any) {
        if (e && e.code) throw e
        const res = await imApi.sendMessage(convId, { clientMsgId: local.clientMsgId, msgType: local.msgType, content: local.content })
        applyAck(local, res?.message || res || {})
        emitUnreadRefresh()
        return
      }
      applyAck(local, frame.data || {})
      if (num(local.msgType) === 1 && local.seq > 0) {
        // 回读服务端清洗后的内容（脱敏/审核标记）
        imApi
          .messages(convId, { afterSeq: local.seq - 1, limit: 1 })
          .then((r) => {
            const cleaned = (r.list || [])[0]
            if (cleaned && str(cleaned.id) === local.id) {
              local.content = cleaned.content || local.content
            }
          })
          .catch(() => undefined)
      }
      emitUnreadRefresh()
    } else {
      const res = await imApi.sendMessage(convId, { clientMsgId: local.clientMsgId, msgType: local.msgType, content: local.content })
      applyAck(local, res?.message || res || {})
      emitUnreadRefresh()
    }
  } catch (e: any) {
    if (e && e.code) ElMessage.error(e.message || '发送失败')
    local._pending = false
    local._failed = true
  }
}

async function resend(m: any) {
  if (!m || m._pending) return
  m._failed = false
  m._pending = true
  scrollToBottom(true)
  await transmit(m, activeConvId.value)
}

function onInputKeydown(e: Event | KeyboardEvent) {
  const ev = e as KeyboardEvent
  if (ev.key === 'Enter' && !ev.shiftKey && !ev.isComposing) {
    ev.preventDefault()
    sendText()
  }
}

async function sendText() {
  const text = inputText.value.trim()
  if (!text) {
    ElMessage.warning('请输入消息内容')
    return
  }
  if (text.length > 2000) {
    ElMessage.warning('消息内容不能超过 2000 字')
    return
  }
  inputText.value = ''
  sending.value = true
  try {
    await doSend(1, { text })
  } finally {
    sending.value = false
  }
}

async function sendEmoji(e: string) {
  await doSend(8, { emoji: e })
}

// ---------------- 已读回执 ----------------
function emitUnreadRefresh() {
  window.dispatchEvent(new CustomEvent('im-unread-refresh'))
}

async function markReadNow() {
  const cid = activeConvId.value
  if (!cid || !activeConv.value) return
  const maxSeq = lastSeqOf(messages.value)
  if (!maxSeq) return
  if (num(activeConv.value.myLastReadSeq) >= maxSeq) return
  activeConv.value.myLastReadSeq = maxSeq
  activeConv.value.peerLastReadSeq = num(activeConv.value.peerLastReadSeq)
  if (role.value === 'user') activeConv.value.userUnread = 0
  else activeConv.value.recruiterUnread = 0
  const c = convs.value.find((x: any) => str(x.convId) === cid)
  if (c) {
    c.unread = 0
    if (role.value === 'user') c.userUnread = 0
    else c.recruiterUnread = 0
    c.myLastReadSeq = Math.max(num(c.myLastReadSeq), maxSeq)
  }
  emitUnreadRefresh()
  try {
    if (wsStatus.value === 'connected') {
      imSocket.send('MSG_READ', { convId: cid, seq: maxSeq })
    } else {
      const r = await imApi.markRead(cid, { seq: maxSeq })
      if (r && activeConvId.value === cid && activeConv.value) {
        activeConv.value.userUnread = num(r.userUnread)
        activeConv.value.recruiterUnread = num(r.recruiterUnread)
        activeConv.value.userLastReadSeq = num(r.userLastReadSeq)
        activeConv.value.recruiterLastReadSeq = num(r.recruiterLastReadSeq)
        activeConv.value.myLastReadSeq = role.value === 'user' ? num(r.userLastReadSeq) : num(r.recruiterLastReadSeq)
        activeConv.value.peerLastReadSeq = role.value === 'user' ? num(r.recruiterLastReadSeq) : num(r.userLastReadSeq)
      }
    }
  } catch {
    /* toast by interceptor */
  }
}

// ---------------- 撤回 ----------------
function parseTime(s: any) {
  const t = new Date(str(s).replace(' ', 'T')).getTime()
  return Number.isFinite(t) ? t : 0
}
function canRecall(m: any) {
  if (!isMine(m) || num(m.status) !== 0 || m._pending || m._failed) return false
  const t = parseTime(m.createdAt)
  if (!t) return false
  return Date.now() - t < 118000
}
async function onRecall(m: any) {
  try {
    await ElMessageBox.confirm('确定撤回这条消息？撤回后对方将看到“消息已撤回”。', '撤回消息', { type: 'warning' })
  } catch {
    return
  }
  const cid = activeConvId.value
  try {
    if (wsStatus.value === 'connected') {
      imSocket.send('MSG_RECALL', { convId: cid, msgId: m.id })
    } else {
      const r = await imApi.recall(cid, m.id)
      if (r?.message) upsertMessage(normMsg(r.message))
    }
  } catch (e: any) {
    if (e && e.code) ElMessage.error(e.message || '撤回失败')
  }
}

// ---------------- 摘要同步 ----------------
function applySummaryToActive(s: any) {
  if (!activeConv.value || !s) return
  if (str(s.convId) !== str(activeConv.value.convId)) return
  activeConv.value.userUnread = num(s.userUnread)
  activeConv.value.recruiterUnread = num(s.recruiterUnread)
  activeConv.value.userLastReadSeq = num(s.userLastReadSeq)
  activeConv.value.recruiterLastReadSeq = num(s.recruiterLastReadSeq)
  activeConv.value.contactStatus = num(s.contactStatus)
  if (s.lastMsgPreview !== undefined) activeConv.value.lastMsgPreview = s.lastMsgPreview
  if (s.lastMsgAt !== undefined) activeConv.value.lastMsgAt = s.lastMsgAt
  activeConv.value.myLastReadSeq = role.value === 'user' ? num(s.userLastReadSeq) : num(s.recruiterLastReadSeq)
  activeConv.value.peerLastReadSeq = role.value === 'user' ? num(s.recruiterLastReadSeq) : num(s.userLastReadSeq)
}
function applySummaryToList(cid: string, s: any) {
  if (!s) return
  const c = convs.value.find((x: any) => str(x.convId) === cid)
  if (!c) return
  c.userUnread = num(s.userUnread)
  c.recruiterUnread = num(s.recruiterUnread)
  c.unread = role.value === 'user' ? num(s.userUnread) : num(s.recruiterUnread)
  c.myLastReadSeq = role.value === 'user' ? num(s.userLastReadSeq) : num(s.recruiterLastReadSeq)
  c.peerLastReadSeq = role.value === 'user' ? num(s.recruiterLastReadSeq) : num(s.userLastReadSeq)
  c.lastMsgPreview = s.lastMsgPreview
  c.lastMsgAt = s.lastMsgAt
  c.contactStatus = num(s.contactStatus)
}

// ---------------- WebSocket 帧处理 ----------------
function onFrame(f: WsFrame) {
  const d = f.data || {}
  switch (f.cmd) {
    case 'CONNECTED':
      resyncAfterReconnect()
      break
    case 'MSG_PUSH': {
      const msg = d.message ? upsertMessage(normMsg(d.message)) : null
      if (d.conversation) {
        const cid = str(d.conversation.convId)
        if (cid === activeConvId.value) applySummaryToActive(d.conversation)
        applySummaryToList(cid, d.conversation)
        if (!convs.value.some((x: any) => str(x.convId) === cid)) loadConvs(1, false)
      }
      if (msg && str(msg.convId) === activeConvId.value) {
        if (str(msg.senderId) !== myUserId.value) {
          scrollToBottom()
          markReadNow()
        }
      }
      emitUnreadRefresh()
      break
    }
    case 'MSG_READ_PUSH': {
      const cid = str(d.convId)
      const readerId = str(d.readerId || d.readerUserId)
      const seq = num(d.seq)
      if (cid === activeConvId.value && activeConv.value) {
        if (readerId && readerId === myUserId.value) {
          activeConv.value.myLastReadSeq = Math.max(num(activeConv.value.myLastReadSeq), seq)
        } else {
          activeConv.value.peerLastReadSeq = Math.max(num(activeConv.value.peerLastReadSeq), seq)
        }
      }
      const c = convs.value.find((x: any) => str(x.convId) === cid)
      if (c) {
        if (readerId && readerId === myUserId.value) c.myLastReadSeq = Math.max(num(c.myLastReadSeq), seq)
        else c.peerLastReadSeq = Math.max(num(c.peerLastReadSeq), seq)
      }
      break
    }
    case 'MSG_UPDATE': {
      if (d.message) {
        const m = normMsg(d.message)
        if (str(m.convId) === activeConvId.value) upsertMessage(m)
      }
      break
    }
    case 'CONTACT_EXCHANGE': {
      if (d.message && str(d.message.convId) === activeConvId.value) upsertMessage(normMsg(d.message))
      if (d.conversation) {
        const cid = str(d.conversation.convId)
        if (cid === activeConvId.value) applySummaryToActive(d.conversation)
        applySummaryToList(cid, d.conversation)
      }
      break
    }
    case 'CONV_UPDATE': {
      if (d.conversation) {
        const cid = str(d.conversation.convId)
        if (cid === activeConvId.value) applySummaryToActive(d.conversation)
        applySummaryToList(cid, d.conversation)
      }
      break
    }
    case 'ERROR': {
      if ((f as any).__consumed) break
      ElMessage.error(d.message || '操作失败')
      if (d.clientMsgId) {
        const m = messages.value.find((x: any) => x.clientMsgId && x.clientMsgId === str(d.clientMsgId) && x._pending)
        if (m) {
          m._pending = false
          m._failed = true
        }
      }
      break
    }
    case 'KICK': {
      ElMessage.warning(kickText(d.reason))
      break
    }
    case 'AUTH_FAILED': {
      ElMessage.error('登录已失效，请重新登录')
      break
    }
    case 'BANNED': {
      ElMessage.error('账号已被封禁，无法使用即时通讯')
      break
    }
    default:
      break
  }
}

function kickText(reason: any) {
  const r = str(reason)
  if (r === 'login_other_device') return '你的账号在其他设备登录，当前连接已断开'
  if (r === 'banned') return '账号已被封禁'
  return '连接已被服务器断开：' + (r || '未知原因')
}

let resyncing = false
async function resyncAfterReconnect() {
  if (resyncing) return
  resyncing = true
  try {
    loadConvs(1, false)
    const cid = activeConvId.value
    if (!cid) return
    const after = lastSeqOf(messages.value)
    if (!after) {
      activateConv(cid)
      return
    }
    const r = await imApi.messages(cid, { afterSeq: after, limit: 50 })
    if (activeConvId.value !== cid) return
    const list = r.list || []
    if (list.length) {
      list.map(normMsg).forEach((m: any) => upsertMessage(m))
      scrollToBottom()
      markReadNow()
    }
    const latest = await imApi.messages(cid, { limit: 30 })
    if (activeConvId.value !== cid) return
    ;(latest.list || []).map(normMsg).forEach((m: any) => upsertMessage(m))
  } catch {
    /* ignore */
  } finally {
    resyncing = false
  }
}

function reconnect() {
  imSocket.reconnectNow()
}

// ---------------- 弹窗：交换联系方式 ----------------
const exchangeDlg = reactive({ visible: false, phone: '', wechat: '', remark: '', loading: false })
function openExchange() {
  exchangeDlg.phone = ''
  exchangeDlg.wechat = ''
  exchangeDlg.remark = ''
  exchangeDlg.visible = true
}
function validPhone(p: string) {
  return /^1[3-9]\d{9}$/.test(p)
}
async function submitExchange() {
  const phone = exchangeDlg.phone.trim()
  const wechat = exchangeDlg.wechat.trim()
  const remark = exchangeDlg.remark.trim()
  if (!phone && !wechat) {
    ElMessage.warning('手机号与微信号至少填写一项')
    return
  }
  if (phone && !validPhone(phone)) {
    ElMessage.warning('手机号格式不正确')
    return
  }
  exchangeDlg.loading = true
  try {
    const r = await imApi.initiateExchange(activeConvId.value, { phone: phone || undefined, wechat: wechat || undefined, remark: remark || undefined })
    if (r?.message && str(r.message.convId) === activeConvId.value) upsertMessage(normMsg(r.message))
    exchangeDlg.visible = false
    ElMessage.success('交换申请已发送，等待对方同意')
    scrollToBottom(true)
  } catch {
    /* toast by interceptor */
  } finally {
    exchangeDlg.loading = false
  }
}

const respondDlg = reactive<any>({ visible: false, agree: true, phone: '', wechat: '', remark: '', loading: false, message: null })
function openRespond(m: any, agree: boolean) {
  if (!agree) {
    ElMessageBox.confirm('确定拒绝对方的联系方式交换申请？', '拒绝交换', { type: 'warning' })
      .then(() => callRespond(m, false, {}))
      .catch(() => undefined)
    return
  }
  respondDlg.agree = true
  respondDlg.phone = ''
  respondDlg.wechat = ''
  respondDlg.remark = ''
  respondDlg.message = m
  respondDlg.visible = true
}
async function submitRespond() {
  const phone = respondDlg.phone.trim()
  const wechat = respondDlg.wechat.trim()
  const remark = respondDlg.remark.trim()
  if (!phone && !wechat) {
    ElMessage.warning('同意交换时请至少填写自己的手机号或微信号')
    return
  }
  if (phone && !validPhone(phone)) {
    ElMessage.warning('手机号格式不正确')
    return
  }
  respondDlg.loading = true
  try {
    await callRespond(respondDlg.message, true, { phone: phone || undefined, wechat: wechat || undefined, remark: remark || undefined })
    respondDlg.visible = false
  } finally {
    respondDlg.loading = false
  }
}
async function callRespond(m: any, agree: boolean, extra: { phone?: string; wechat?: string; remark?: string }) {
  const exchangeId = str(m?.content?.exchangeId || m?.exchangeId)
  if (!exchangeId) {
    ElMessage.error('交换申请信息缺失')
    return
  }
  try {
    const r = await imApi.respondExchange(exchangeId, { agree, ...extra })
    if (r?.message && str(r.message.convId) === activeConvId.value) upsertMessage(normMsg(r.message))
    ElMessage.success(agree ? '已同意交换，双方可见联系方式' : '已拒绝交换')
  } catch {
    /* toast by interceptor */
  }
}

// ---------------- 弹窗：图片 / 附件简历 ----------------
const imageDlg = reactive({ visible: false, url: '', loading: false })
function openImage() {
  imageDlg.url = ''
  imageDlg.visible = true
}
async function submitImage() {
  const url = imageDlg.url.trim()
  if (!/^https?:\/\//i.test(url)) {
    ElMessage.warning('请输入以 http(s):// 开头的图片地址')
    return
  }
  imageDlg.loading = true
  try {
    await doSend(2, { url })
    imageDlg.visible = false
  } finally {
    imageDlg.loading = false
  }
}

const resumeDlg = reactive({ visible: false, attachmentId: '', fileName: '', url: '', loading: false })
function openResume() {
  resumeDlg.attachmentId = ''
  resumeDlg.fileName = ''
  resumeDlg.url = ''
  resumeDlg.visible = true
}
async function submitResume() {
  const attachmentId = resumeDlg.attachmentId.trim()
  const url = resumeDlg.url.trim()
  const fileName = resumeDlg.fileName.trim() || '附件简历'
  if (!attachmentId && !url) {
    ElMessage.warning('请至少填写附件ID 或 文件地址')
    return
  }
  resumeDlg.loading = true
  try {
    const content: any = { fileName }
    if (attachmentId) content.attachmentId = attachmentId
    if (url) content.url = url
    await doSend(3, content)
    resumeDlg.visible = false
  } finally {
    resumeDlg.loading = false
  }
}

// ---------------- 拉黑 ----------------
async function toggleBlock() {
  const peerId = str(activeConv.value?.peer?.userId)
  if (!peerId) return
  try {
    if (peerBlocked.value) {
      await imApi.unblock(peerId)
      peerBlocked.value = false
      ElMessage.success('已解除拉黑')
    } else {
      await ElMessageBox.confirm('拉黑后对方将无法给你发送消息，确定拉黑？', '拉黑用户', { type: 'warning' })
      await imApi.block(peerId)
      peerBlocked.value = true
      ElMessage.success('已拉黑对方')
    }
  } catch {
    /* 取消或已 toast */
  }
}

// ---------------- 生命周期 ----------------
let offFrame: (() => void) | null = null

onMounted(async () => {
  offFrame = imSocket.onFrame(onFrame)
  imSocket.connect(store.token || getAccessToken())
  await loadConvs(1, false)
  const q = route.query.convId
  if (q) activateConv(str(q))
})

onBeforeUnmount(() => {
  if (offFrame) offFrame()
  offFrame = null
  imSocket.disconnect()
})
</script>

<style scoped>
.im-page {
  max-width: 1180px;
  margin: 16px auto;
}
.im-card {
  height: calc(100vh - 104px);
  min-height: 560px;
}
.im-card :deep(.el-card__body) {
  height: 100%;
  padding: 0;
}
.im-wrap {
  display: flex;
  height: 100%;
}
.im-side {
  width: 310px;
  flex-shrink: 0;
  border-right: 1px solid #e8f0f0;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.side-head {
  height: 52px;
  padding: 0 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #e8f0f0;
  flex-shrink: 0;
}
.side-title {
  font-weight: 600;
  font-size: 16px;
}
.side-tools {
  display: flex;
  align-items: center;
  gap: 6px;
}
.conv-list {
  flex: 1;
  overflow-y: auto;
  min-height: 0;
}
.conv-item {
  display: flex;
  gap: 10px;
  padding: 12px 14px;
  cursor: pointer;
  border-bottom: 1px solid #f2f3f5;
  transition: background 0.15s;
}
.conv-item:hover {
  background: #f2f8f8;
}
.conv-item.active {
  background: #e8f8f7;
}
.conv-badge {
  flex-shrink: 0;
  margin-top: 4px;
}
.conv-main {
  flex: 1;
  min-width: 0;
}
.conv-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.conv-name {
  font-weight: 600;
  font-size: 14px;
  color: #1f2d2f;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.conv-time {
  font-size: 11px;
  color: #a8abb2;
  flex-shrink: 0;
}
.conv-preview {
  font-size: 12px;
  color: #8fa2a3;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 200px;
}
.conv-sub {
  margin-top: 3px;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: #b1b3b8;
}
.conv-job {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.online-tag {
  color: #67c23a;
  flex-shrink: 0;
}
.more-row {
  text-align: center;
  padding: 8px 0;
}
.im-chat {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.chat-head {
  height: 62px;
  padding: 0 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #e8f0f0;
  flex-shrink: 0;
  gap: 10px;
}
.chat-peer {
  min-width: 0;
}
.peer-name {
  font-weight: 600;
  font-size: 15px;
  display: flex;
  align-items: center;
}
.peer-sub {
  margin-left: 8px;
  font-weight: 400;
  font-size: 12px;
  color: #8fa2a3;
}
.peer-job {
  margin-top: 4px;
  font-size: 12px;
  color: #8fa2a3;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.job-link {
  color: #0aa59c;
  margin-left: 8px;
}
.chat-ops {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}
.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 14px 16px;
  background: #f0f8f8;
  min-height: 0;
}
.load-more-row,
.no-more {
  text-align: center;
  font-size: 12px;
  color: #b1b3b8;
  padding: 4px 0 10px;
}
.sys-msg {
  text-align: center;
  margin: 10px 0;
}
.sys-msg span {
  display: inline-block;
  background: #eef1f6;
  color: #8fa2a3;
  font-size: 12px;
  padding: 3px 12px;
  border-radius: 10px;
}
.msg-row {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
  align-items: flex-start;
}
.msg-row.mine {
  flex-direction: row-reverse;
}
.msg-avatar {
  flex-shrink: 0;
  background: #a9b8b9;
  color: #fff;
  font-size: 14px;
}
.msg-col {
  display: flex;
  flex-direction: column;
  max-width: 68%;
}
.msg-row.mine .msg-col {
  align-items: flex-end;
}
.msg-meta {
  font-size: 11px;
  color: #a8abb2;
  margin-bottom: 4px;
}
.msg-bubble {
  background: #fff;
  border: 1px solid #e4eded;
  border-radius: 12px;
  padding: 9px 12px;
  font-size: 14px;
  line-height: 1.6;
  color: #1f2d2f;
  word-break: break-word;
  max-width: 100%;
  box-shadow: 0 2px 8px rgba(9, 58, 62, 0.04);
}
.msg-bubble.mine {
  background: #d3f1ef;
  border-color: #b8e8e4;
}
.msg-bubble.mine.plain {
  background: #0aa59c;
  border-color: #0aa59c;
  color: #fff;
}
.msg-bubble.mine.plain .msg-notice { color: #ffe7c2; }
.msg-bubble.mine.plain .msg-review { color: rgba(255, 255, 255, 0.72); }
.text-body {
  white-space: pre-wrap;
}
.recalled {
  color: #a8abb2;
  font-style: italic;
  font-size: 13px;
}
.msg-notice {
  margin-top: 4px;
  font-size: 11px;
  color: #e6a23c;
}
.msg-review {
  margin-top: 4px;
  font-size: 11px;
  color: #8fa2a3;
}
.emoji-body {
  font-size: 30px;
  line-height: 1.2;
}
.img-msg {
  max-width: 200px;
  max-height: 200px;
  border-radius: 6px;
  display: block;
}
.resume-card {
  min-width: 180px;
}
.rc-title {
  font-weight: 600;
}
.rc-ops {
  margin-top: 4px;
  font-size: 12px;
}
.job-card {
  min-width: 200px;
  cursor: pointer;
}
.jc-title {
  font-weight: 600;
  font-size: 14px;
}
.jc-salary {
  color: #f56c6c;
  font-weight: 600;
  font-size: 13px;
  margin-top: 2px;
}
.jc-co {
  font-size: 12px;
  color: #8fa2a3;
  margin-top: 2px;
}
.exchange-card {
  min-width: 220px;
  max-width: 300px;
  font-size: 13px;
}
.ex-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  margin-bottom: 6px;
}
.ex-body {
  line-height: 1.7;
}
.ex-remark {
  color: #5f7375;
  font-size: 12px;
}
.ex-line b {
  color: #1f2d2f;
  user-select: all;
}
.ex-ops {
  margin-top: 8px;
  display: flex;
  gap: 8px;
}
.msg-foot {
  margin-top: 3px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11px;
}
.failed {
  color: #f56c6c;
}
.recall-link {
  font-size: 11px;
}
.muted {
  color: #8fa2a3;
}
.chat-input {
  border-top: 1px solid #e8f0f0;
  padding: 8px 14px 10px;
  flex-shrink: 0;
  background: #fff;
}
.input-tools {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-bottom: 4px;
}
.emoji-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.emoji-item {
  font-size: 22px;
  cursor: pointer;
  line-height: 1.3;
  padding: 2px;
  border-radius: 4px;
}
.emoji-item:hover {
  background: #edf4f4;
}
.send-row {
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.chat-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
