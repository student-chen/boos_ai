<template>
  <view class="page">
    <view v-if="!store.token" class="card login-tip">
      <text class="tip-title">登录后查看消息</text>
      <text class="tip-desc">与招聘者 / 求职者实时沟通，交换联系方式</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="store.isRecruiter" class="role-tabs">
        <text class="role-tab" :class="{ on: role === 'user' }" @click="switchRole('user')">求职者会话</text>
        <text class="role-tab" :class="{ on: role === 'recruiter' }" @click="switchRole('recruiter')">招聘者会话</text>
      </view>

      <view class="conn-row">
        <view class="conn-dot" :class="chat.status"></view>
        <text class="conn-text">{{ connText }}</text>
        <text v-if="chat.status !== 'connected'" class="conn-link" @click="reconnect">重连</text>
        <text class="conn-sub">共 {{ total }} 个会话</text>
      </view>

      <view v-if="loading && !convs.length" class="card tip"><text>加载中...</text></view>
      <view v-else-if="!convs.length" class="card tip">
        <text class="tip-title">暂无会话</text>
        <text class="tip-desc">{{ role === 'recruiter' ? '可到人才搜索或候选人列表中发起沟通' : '去职位大厅找心仪职位，立即沟通吧' }}</text>
        <button type="primary" size="mini" class="mt" @click="goJobs">去职位大厅</button>
      </view>

      <view v-for="c in convs" :key="c.convId" class="conv-card" @click="openChat(c)">
        <view class="avatar-wrap">
          <image v-if="c.peer?.avatar" class="avatar-img" :src="c.peer.avatar" mode="aspectFill" />
          <view v-else class="avatar">{{ firstChar(c.peer?.name) }}</view>
          <text v-if="c.unread > 0" class="badge">{{ c.unread > 99 ? '99+' : c.unread }}</text>
        </view>
        <view class="conv-main">
          <view class="conv-line1">
            <text class="conv-name">{{ c.peer?.name || '用户' }}</text>
            <text class="conv-time">{{ shortTime(c.lastMsgAt) }}</text>
          </view>
          <view class="conv-line2">
            <text class="conv-preview">{{ c.lastMsgPreview || '暂无消息' }}</text>
          </view>
          <view class="conv-line3">
            <text class="conv-job">{{ c.job?.title || '' }}</text>
            <text v-if="c.peer?.online" class="online-tag">在线</text>
          </view>
        </view>
      </view>

      <view v-if="convs.length" class="footer">
        <text v-if="loadingMore">加载中...</text>
        <text v-else-if="hasMore" class="more-link" @click="loadMore">加载更多会话</text>
        <text v-else class="muted">没有更多了</text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onHide, onPullDownRefresh, onReachBottom, onShow, onUnload } from '@dcloudio/uni-app'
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

const role = ref<'user' | 'recruiter'>(store.isRecruiter ? 'recruiter' : 'user')
let roleTouched = false
const convs = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 20
const loading = ref(false)
const loadingMore = ref(false)
const hasMore = ref(false)
const pageVisible = ref(false)
let offFrame: (() => void) | null = null
let lastReloadAt = 0

const connText = computed(() => (chat.status === 'connected' ? '实时连接正常' : chat.status === 'connecting' ? '连接中...' : '实时连接未建立'))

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

async function load(reset = false) {
  if (!store.token) return
  if (reset) {
    if (loading.value) return
    pageNum.value = 1
    hasMore.value = false
  } else if (loading.value || loadingMore.value || !hasMore.value) {
    return
  }
  if (reset) loading.value = true
  else loadingMore.value = true
  try {
    const r = await imApi.listConversations({ role: role.value, pageNum: pageNum.value, pageSize })
    let rows = (r.list || []).map(normConv)
    if (!reset) {
      const existed = new Set(convs.value.map((x: any) => x.convId))
      rows = rows.filter((x: any) => !existed.has(x.convId))
    }
    convs.value = reset ? rows : convs.value.concat(rows)
    total.value = num(r.total)
    hasMore.value = convs.value.length < total.value
    if (hasMore.value) pageNum.value++
    lastReloadAt = Date.now()
  } catch {
    /* toast by request */
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

function loadMore() {
  if (hasMore.value && !loading.value && !loadingMore.value) load(true === false ? true : false)
}

function switchRole(r: 'user' | 'recruiter') {
  if (role.value === r) return
  roleTouched = true
  role.value = r
  convs.value = []
  total.value = 0
  load(true)
}

function applySummary(cid: string, s: any, moveTop = false): boolean {
  if (!s) return true
  const idx = convs.value.findIndex((c: any) => c.convId === cid)
  if (idx < 0) return false
  const c = convs.value[idx]
  if (s.userUnread !== undefined) c.userUnread = num(s.userUnread)
  if (s.recruiterUnread !== undefined) c.recruiterUnread = num(s.recruiterUnread)
  c.unread = role.value === 'recruiter' ? c.recruiterUnread : c.userUnread
  if (s.userLastReadSeq !== undefined || s.recruiterLastReadSeq !== undefined) {
    c.myLastReadSeq = role.value === 'recruiter' ? num(s.recruiterLastReadSeq) : num(s.userLastReadSeq)
    c.peerLastReadSeq = role.value === 'recruiter' ? num(s.userLastReadSeq) : num(s.recruiterLastReadSeq)
  }
  if (s.lastMsgPreview !== undefined) c.lastMsgPreview = s.lastMsgPreview
  if (s.lastMsgAt !== undefined) c.lastMsgAt = s.lastMsgAt
  if (s.contactStatus !== undefined) c.contactStatus = num(s.contactStatus)
  if (moveTop && idx > 0) {
    convs.value.splice(idx, 1)
    convs.value.unshift(c)
  }
  return true
}

function onFrame(f: WsFrame) {
  const d = f.data || {}
  if (f.cmd === 'MSG_PUSH') {
    const cid = str(d.conversation?.convId || d.message?.convId)
    const found = cid ? applySummary(cid, d.conversation, true) : true
    if (!found && pageVisible.value && Date.now() - lastReloadAt > 800) load(true)
    return
  }
  if (f.cmd === 'CONTACT_EXCHANGE' || f.cmd === 'CONV_UPDATE') {
    const cid = str(d.conversation?.convId || d.message?.convId)
    if (!cid) return
    const found = applySummary(cid, d.conversation, f.cmd === 'CONTACT_EXCHANGE')
    if (!found && f.cmd === 'CONTACT_EXCHANGE' && pageVisible.value && Date.now() - lastReloadAt > 800) load(true)
    return
  }
  if (f.cmd === 'KICK') {
    uni.showToast({ title: '账号在其他设备登录，实时连接已断开', icon: 'none' })
  } else if (f.cmd === 'AUTH_FAILED') {
    uni.showToast({ title: '登录已失效，请重新登录', icon: 'none' })
  } else if (f.cmd === 'BANNED') {
    uni.showToast({ title: '账号已被封禁', icon: 'none' })
  }
}

function reconnect() {
  chat.connect()
  setTimeout(() => imSocket.reconnectNow(), 100)
}

function openChat(c: any) {
  uni.navigateTo({ url: `/pages/im/chat?convId=${c.convId}&role=${role.value}` })
}
function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goJobs() {
  uni.navigateTo({ url: '/pages/jobs/jobs' })
}

onShow(async () => {
  pageVisible.value = true
  if (!store.token) {
    if (offFrame) {
      offFrame()
      offFrame = null
    }
    convs.value = []
    total.value = 0
    return
  }
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
  }
  if (store.isRecruiter && !roleTouched) {
    role.value = 'recruiter'
  }
  chat.connect()
  if (!offFrame) offFrame = imSocket.onFrame(onFrame)
  await load(true)
  chat.refreshUnread()
})

onHide(() => {
  pageVisible.value = false
  if (offFrame) {
    offFrame()
    offFrame = null
  }
})

onUnload(() => {
  pageVisible.value = false
  if (offFrame) {
    offFrame()
    offFrame = null
  }
})

onReachBottom(() => {
  if (hasMore.value && !loading.value && !loadingMore.value) load(false)
})

onPullDownRefresh(async () => {
  await load(true)
  chat.refreshUnread()
  uni.stopPullDownRefresh()
})
</script>

<style scoped>
.page { padding: 24rpx; min-height: 100vh; background: #f2f6f7; }
.card {
  background: #fff;
  border-radius: 24rpx;
  border: 1rpx solid #edf4f4;
  box-shadow: 0 12rpx 32rpx rgba(9, 58, 62, 0.05);
  padding: 32rpx;
}
.login-tip, .tip { display: flex; flex-direction: column; align-items: center; text-align: center; padding: 60rpx 32rpx; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #143336; }
.tip-desc { margin-top: 12rpx; color: #8fa2a3; font-size: 25rpx; }
.mt { margin-top: 24rpx; }
.role-tabs {
  display: flex;
  background: #fff;
  border: 1rpx solid #edf4f4;
  border-radius: 999rpx;
  padding: 8rpx;
  margin-bottom: 16rpx;
  box-shadow: 0 8rpx 22rpx rgba(9, 58, 62, 0.04);
}
.role-tab { flex: 1; text-align: center; padding: 14rpx 0; font-size: 27rpx; color: #5f7375; border-radius: 999rpx; transition: all 0.2s ease; }
.role-tab.on {
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  color: #fff;
  font-weight: 600;
  box-shadow: 0 8rpx 18rpx rgba(10, 165, 156, 0.22);
}
.conn-row {
  display: flex;
  align-items: center;
  padding: 4rpx 10rpx 18rpx;
  font-size: 23rpx;
  color: #8fa2a3;
}
.conn-dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #a9b8b9; margin-right: 10rpx; }
.conn-dot.connected { background: #16a36a; box-shadow: 0 0 0 4rpx rgba(22, 163, 106, 0.14); }
.conn-dot.connecting { background: #e6a23c; }
.conn-text { margin-right: 14rpx; }
.conn-link { color: #0aa59c; margin-right: 14rpx; }
.conn-sub { margin-left: auto; }
.conv-card {
  display: flex;
  align-items: center;
  background: #fff;
  border: 1rpx solid #edf4f4;
  border-radius: 24rpx;
  padding: 26rpx 24rpx;
  margin-bottom: 18rpx;
  box-shadow: 0 10rpx 26rpx rgba(9, 58, 62, 0.045);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}
.conv-card:active { transform: scale(0.99); box-shadow: 0 6rpx 16rpx rgba(9, 58, 62, 0.06); }
.avatar-wrap { position: relative; margin-right: 22rpx; }
.avatar {
  width: 92rpx;
  height: 92rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 36rpx;
  font-weight: 700;
}
.avatar-img { width: 92rpx; height: 92rpx; border-radius: 50%; background: #e8f8f7; }
.badge {
  position: absolute;
  top: -8rpx;
  right: -10rpx;
  min-width: 34rpx;
  height: 34rpx;
  line-height: 34rpx;
  text-align: center;
  padding: 0 8rpx;
  border-radius: 17rpx;
  background: #f05656;
  color: #fff;
  font-size: 21rpx;
  box-sizing: border-box;
  box-shadow: 0 4rpx 10rpx rgba(240, 86, 86, 0.28);
}
.conv-main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.conv-line1 { display: flex; justify-content: space-between; align-items: center; }
.conv-name { font-size: 30rpx; font-weight: 600; color: #143336; }
.conv-time { color: #a9b8b9; font-size: 22rpx; flex-shrink: 0; margin-left: 12rpx; }
.conv-line2 { margin-top: 8rpx; }
.conv-preview { color: #5f7375; font-size: 25rpx; display: -webkit-box; -webkit-line-clamp: 1; -webkit-box-orient: vertical; overflow: hidden; }
.conv-line3 { margin-top: 8rpx; display: flex; align-items: center; gap: 12rpx; }
.conv-job { color: #8fa2a3; font-size: 22rpx; }
.online-tag { color: #16a36a; font-size: 21rpx; background: #e8f8f3; padding: 2rpx 10rpx; border-radius: 999rpx; }
.footer { text-align: center; color: #a9b8b9; font-size: 24rpx; padding: 20rpx 0 40rpx; }
.more-link { color: #0aa59c; }
.muted { color: #8fa2a3; }
</style>
