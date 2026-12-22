<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看通知</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="top-card">
        <view class="top-row">
          <text class="top-title">通知中心</text>
          <text :class="['top-unread', unread.total > 0 ? 'active' : '']">{{ unread.total > 0 ? `未读 ${unread.total}` : '全部已读' }}</text>
        </view>
        <view class="top-ops">
          <view :class="['switch', onlyUnread ? 'on' : '']" @click="toggleOnlyUnread">
            <text>{{ onlyUnread ? '仅看未读（开）' : '仅看未读' }}</text>
          </view>
          <view :class="['mark-all', unread.total === 0 ? 'disabled' : '']" @click="markAllRead">
            {{ activeType === 0 ? '全部已读' : typeLabel(activeType) + '全部已读' }}
          </view>
        </view>
        <view v-if="store.isRecruiter" class="role-tabs">
          <view :class="['role-tab', role === 1 ? 'on' : '']" @click="switchRole(1)">求职者通知</view>
          <view :class="['role-tab', role === 2 ? 'on' : '']" @click="switchRole(2)">招聘者通知</view>
        </view>
      </view>

      <scroll-view scroll-x class="type-tabs" :show-scrollbar="false">
        <view
          v-for="t in NOTICE_TYPES"
          :key="t.value"
          :class="['type-tab', activeType === t.value ? 'on' : '']"
          @click="switchType(t.value)"
        >
          <text>{{ t.label }}</text>
          <text v-if="typeUnread(t.value) > 0" class="type-badge">{{ typeUnread(t.value) > 99 ? '99+' : typeUnread(t.value) }}</text>
        </view>
      </scroll-view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">{{ onlyUnread ? '暂无未读通知' : '暂无通知' }}</text>
      </view>

      <view v-for="it in list" :key="it.id" :class="['notice-card', it.isRead ? '' : 'unread']" @click="openItem(it)">
        <view class="nc-head">
          <view class="dot-wrap"><view v-if="!it.isRead" class="dot" /></view>
          <text class="nc-title">{{ it.title }}</text>
          <text class="nc-type">{{ it.typeText || typeLabel(it.type) }}</text>
        </view>
        <text class="nc-content">{{ it.content }}</text>
        <view class="nc-foot">
          <text class="nc-time">{{ shortTime(it.createdAt) }}</text>
          <text v-if="navTarget(it)" class="nc-link">查看详情 ›</text>
          <text v-else-if="!it.isRead" class="nc-link">点击标为已读</text>
        </view>
      </view>

      <view v-if="list.length" class="load-more">
        <text v-if="loadingMore">加载中...</text>
        <text v-else-if="hasMore" class="more-link" @click="loadMore">加载更多</text>
        <text v-else class="muted">没有更多了</text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { onLoad, onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { useNoticeStore } from '@/stores/notice'
import { notificationApi, NOTICE_TYPES } from '@/api/notification'
import { shortTime } from '@/utils/progress'

const store = useUserStore()
const notice = useNoticeStore()

const role = ref(1)
let queryRole = 0
const activeType = ref(0)
const onlyUnread = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 20
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)
const unread = reactive<{ total: number; byType: Record<string, number> }>({ total: 0, byType: {} })

function typeLabel(t: number) {
  return NOTICE_TYPES.find((x) => x.value === Number(t))?.label || '通知'
}

function typeUnread(v: number) {
  if (v === 0) return Number(unread.total) || 0
  return Number(unread.byType?.[String(v)]) || 0
}

function normUnread(raw: any) {
  const byType: Record<string, number> = {}
  for (let i = 1; i <= 7; i++) byType[String(i)] = Number(raw?.byType?.[String(i)]) || 0
  return { total: Number(raw?.total) || 0, byType }
}

function normItem(it: any) {
  return {
    ...it,
    id: String(it.id),
    type: Number(it.type),
    isRead: it.isRead === true || Number(it.isRead) === 1,
    extra: it.extra && typeof it.extra === 'object' ? it.extra : {}
  }
}

async function loadUnread() {
  try {
    const r = await notificationApi.unreadCount({ userRole: role.value })
    const n = normUnread(r)
    unread.total = n.total
    unread.byType = n.byType
  } catch {
    /* 已 toast */
  }
}

async function load(reset: boolean) {
  if (!store.token) return
  if (reset) {
    if (loading.value) return
    loading.value = true
    pageNum.value = 1
  } else {
    if (loadingMore.value || !hasMore.value) return
    loadingMore.value = true
  }
  try {
    const params: any = { userRole: role.value, pageNum: pageNum.value, pageSize }
    if (activeType.value !== 0) params.type = activeType.value
    if (onlyUnread.value) params.isRead = 0
    const r = await notificationApi.list(params)
    const rows = Array.isArray(r?.list) ? r.list.map(normItem) : []
    if (reset) {
      list.value = rows
    } else {
      const seen = new Set(list.value.map((x) => x.id))
      list.value = list.value.concat(rows.filter((x: any) => !seen.has(x.id)))
    }
    total.value = Number(r?.total) || 0
    hasMore.value = !!r?.hasMore && list.value.length < total.value
  } catch {
    if (reset) list.value = []
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

function loadMore() {
  if (!hasMore.value || loadingMore.value) return
  pageNum.value += 1
  load(false)
}

async function reload() {
  await Promise.all([loadUnread(), load(true)])
  notice.refresh()
}

function switchType(v: number) {
  if (activeType.value === v) return
  activeType.value = v
  load(true)
}

function toggleOnlyUnread() {
  onlyUnread.value = !onlyUnread.value
  load(true)
}

function switchRole(r: number) {
  if (role.value === r) return
  role.value = r
  activeType.value = 0
  onlyUnread.value = false
  reload()
}

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function navTarget(it: any) {
  const bt = String(it.bizType || '').toLowerCase()
  const rawId = it.bizId ? String(it.bizId) : ''
  const first = rawId ? rawId.split(':')[0] : ''
  if (bt === 'job' && first) return `/pages/jobs/detail?id=${first}`
  if (bt === 'application') {
    if (role.value === 2) return ''
    return /^\d+$/.test(first) ? `/pages/progress/application?id=${first}` : '/pages/progress/applications'
  }
  if (bt === 'interview') {
    if (role.value === 2) return ''
    return /^\d+$/.test(first) ? `/pages/progress/interview?id=${first}` : '/pages/progress/interviews'
  }
  if (bt === 'im' || bt === 'message' || bt === 'conversation' || bt === 'chat') {
    if (!first) return ''
    return `/pages/im/chat?convId=${first}&role=${role.value === 2 ? 'recruiter' : 'user'}`
  }
  if (bt === 'order') return `/pages/vip/orders?role=${role.value}`
  if (bt === 'job_audit') return role.value === 2 ? '/pages/recruiter/jobs/index' : ''
  return ''
}

async function markOne(it: any) {
  if (it.isRead) return
  try {
    await notificationApi.markRead({ ids: [it.id], userRole: role.value })
    it.isRead = true
  } catch {
    return
  }
  await loadUnread()
  notice.refresh()
  if (onlyUnread.value) {
    list.value = list.value.filter((x) => x.id !== it.id)
    total.value = Math.max(0, total.value - 1)
  }
}

async function openItem(it: any) {
  if (!it.isRead) await markOne(it)
  const target = navTarget(it)
  if (target) {
    uni.navigateTo({ url: target })
  }
}

function markAllRead() {
  if (unread.total === 0) return
  const data: any = { all: true, userRole: role.value }
  if (activeType.value !== 0) data.type = activeType.value
  uni.showModal({
    title: '全部已读',
    content: activeType.value === 0 ? '确认将当前身份下的全部通知标为已读？' : `确认将「${typeLabel(activeType.value)}」通知全部标为已读？`,
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        const r = await notificationApi.markRead(data)
        uni.showToast({ title: `已标记 ${Number(r?.updated) || 0} 条为已读`, icon: 'none' })
        await loadUnread()
        notice.refresh()
        if (onlyUnread.value) {
          await load(true)
        } else {
          list.value = list.value.map((x) => ({ ...x, isRead: true }))
        }
      } catch {
        /* 已 toast */
      }
    }
  })
}

onLoad((q: any) => {
  if (q && q.role) {
    queryRole = Number(q.role) === 2 ? 2 : 1
    role.value = queryRole
  }
})

onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
  }
  if (!queryRole && store.isRecruiter) role.value = 2
  await reload()
})

onPullDownRefresh(async () => {
  if (store.token) await reload()
  uni.stopPullDownRefresh()
})

onReachBottom(() => {
  loadMore()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.top-card { background: #fff; border-radius: 16rpx; padding: 28rpx; }
.top-row { display: flex; justify-content: space-between; align-items: center; }
.top-title { font-size: 34rpx; font-weight: 700; }
.top-unread { font-size: 26rpx; color: #8fa2a3; }
.top-unread.active { color: #f56c6c; font-weight: 600; }
.top-ops { margin-top: 20rpx; display: flex; align-items: center; gap: 20rpx; }
.switch { font-size: 24rpx; padding: 10rpx 24rpx; border-radius: 32rpx; background: #f2f8f8; color: #5f7375; border: 1rpx solid #dcdfe6; }
.switch.on { background: #e8f8f7; color: #0aa59c; border-color: #0aa59c; }
.mark-all { margin-left: auto; font-size: 24rpx; padding: 10rpx 24rpx; border-radius: 32rpx; background: #0aa59c; color: #fff; }
.mark-all.disabled { background: #a9b8b9; }
.role-tabs { margin-top: 20rpx; display: flex; gap: 16rpx; }
.role-tab { flex: 1; text-align: center; font-size: 26rpx; padding: 14rpx 0; border-radius: 12rpx; background: #f2f8f8; color: #5f7375; }
.role-tab.on { background: #e8f8f7; color: #0aa59c; font-weight: 600; }
.type-tabs { white-space: nowrap; margin-top: 22rpx; }
.type-tab { display: inline-flex; align-items: center; font-size: 26rpx; padding: 12rpx 26rpx; border-radius: 32rpx; background: #fff; color: #5f7375; margin-right: 16rpx; }
.type-tab.on { background: #0aa59c; color: #fff; font-weight: 600; }
.type-badge { margin-left: 8rpx; background: #f56c6c; color: #fff; font-size: 20rpx; line-height: 28rpx; min-width: 28rpx; padding: 0 8rpx; border-radius: 16rpx; text-align: center; }
.notice-card { background: #fff; border-radius: 16rpx; padding: 26rpx 28rpx; margin-top: 20rpx; }
.notice-card.unread { border-left: 6rpx solid #f56c6c; }
.nc-head { display: flex; align-items: center; }
.dot-wrap { width: 22rpx; flex-shrink: 0; }
.dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #f56c6c; }
.nc-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; flex: 1; margin-right: 16rpx; }
.nc-type { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; flex-shrink: 0; }
.nc-content { display: block; margin-top: 12rpx; font-size: 26rpx; color: #5f7375; line-height: 1.65; white-space: pre-wrap; word-break: break-word; }
.nc-foot { margin-top: 14rpx; display: flex; justify-content: space-between; align-items: center; }
.nc-time { font-size: 22rpx; color: #8fa2a3; }
.nc-link { font-size: 24rpx; color: #0aa59c; }
.load-more { margin-top: 28rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
.muted { color: #8fa2a3; }
</style>
