<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看面试日程</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="top-bar">
        <text class="top-title">面试日程</text>
        <text class="top-link" @click="goApplications">我的投递 ›</text>
      </view>

      <scroll-view scroll-x class="status-tabs" :show-scrollbar="false">
        <text
          v-for="t in IV_STATUS_TABS"
          :key="t.value"
          class="status-tab"
          :class="{ on: statusFilter === t.value }"
          @click="switchStatus(t.value)"
        >{{ t.label }}</text>
      </scroll-view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">{{ statusFilter === '' ? '暂无面试安排' : '该状态下暂无面试' }}</text>
        <button type="primary" size="mini" class="mt" @click="goApplications">查看投递记录</button>
      </view>

      <view v-for="iv in list" :key="iv.id" class="iv-card" @click="openDetail(iv)">
        <view class="ic-head">
          <text class="ic-title">{{ iv.jobTitle || '面试邀请' }}</text>
          <text class="ic-status" :style="{ color: ivStatusColor(iv.status) }">{{ iv.statusText || ivStatusText(iv.status) }}</text>
        </view>
        <view class="ic-meta">
          <text class="tag">{{ iv.interviewTypeText || interviewTypeText(iv.interviewType) }}</text>
          <text class="tag">第 {{ iv.round }} 轮</text>
          <text class="muted">{{ iv.companyName || '' }}</text>
        </view>
        <view class="ic-time">
          <text class="time-text">{{ shortTime(iv.startTime) }}</text>
          <text class="muted">{{ iv.durationMin }} 分钟</text>
        </view>
        <text class="ic-addr">{{ iv.address || iv.meetingUrl || '面试地点待沟通' }}</text>
        <view class="ic-foot">
          <text class="muted">{{ iv.interviewNo }}</text>
          <view class="ic-actions">
            <text v-if="Number(iv.status) === 0" class="act success" @click.stop="onAccept(iv)">接受</text>
            <text class="act primary">查看详情 ›</text>
          </view>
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
import { ref } from 'vue'
import { onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { applicationApi } from '@/api/application'
import { IV_STATUS_TABS, ivStatusColor, ivStatusText, interviewTypeText, shortTime } from '@/utils/progress'

const store = useUserStore()

const statusFilter = ref('')
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goApplications() {
  uni.navigateTo({ url: '/pages/progress/applications' })
}
function openDetail(iv: any) {
  uni.navigateTo({ url: `/pages/progress/interview?id=${iv.id}` })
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
    const params: any = { pageNum: pageNum.value, pageSize }
    if (statusFilter.value !== '') params.status = Number(statusFilter.value)
    const r = await applicationApi.myInterviews(params)
    const rows = r?.list || []
    list.value = reset ? rows : list.value.concat(rows)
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

function switchStatus(v: string) {
  if (statusFilter.value === v) return
  statusFilter.value = v
  load(true)
}

function onAccept(iv: any) {
  uni.showModal({
    title: '接受面试邀请',
    content: `确认接受「${iv.jobTitle || '面试'}」${shortTime(iv.startTime)} 的面试邀请？`,
    confirmText: '确认接受',
    cancelText: '再想想',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await applicationApi.acceptInterview(String(iv.id))
        uni.showToast({ title: '已接受面试邀请', icon: 'success' })
        await load(true)
      } catch {
        /* 已 toast */
      }
    }
  })
}

onShow(() => {
  if (store.token) load(true)
})

onPullDownRefresh(async () => {
  if (store.token) await load(true)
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
.top-bar { display: flex; justify-content: space-between; align-items: center; }
.top-title { font-size: 34rpx; font-weight: 700; }
.top-link { color: #0aa59c; font-size: 26rpx; }
.status-tabs { white-space: nowrap; margin-top: 22rpx; }
.status-tab { display: inline-block; font-size: 26rpx; padding: 12rpx 28rpx; border-radius: 32rpx; background: #fff; color: #5f7375; margin-right: 16rpx; }
.status-tab.on { background: #0aa59c; color: #fff; font-weight: 600; }
.iv-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.ic-head { display: flex; justify-content: space-between; align-items: center; }
.ic-title { font-size: 30rpx; font-weight: 600; flex: 1; margin-right: 16rpx; }
.ic-status { font-size: 26rpx; font-weight: 600; flex-shrink: 0; }
.ic-meta { margin-top: 12rpx; display: flex; align-items: center; gap: 12rpx; flex-wrap: wrap; }
.tag { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.ic-time { margin-top: 16rpx; display: flex; align-items: baseline; gap: 16rpx; }
.time-text { font-size: 32rpx; font-weight: 700; color: #1f2d2f; }
.ic-addr { display: block; margin-top: 8rpx; font-size: 25rpx; color: #5f7375; }
.ic-foot { margin-top: 18rpx; padding-top: 18rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: space-between; align-items: center; }
.ic-actions { display: flex; align-items: center; }
.act { margin-left: 32rpx; font-size: 26rpx; color: #5f7375; }
.act.primary { color: #0aa59c; font-weight: 600; }
.act.success { color: #67c23a; font-weight: 600; }
.load-more { margin-top: 28rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
</style>
