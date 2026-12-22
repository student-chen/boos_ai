<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看求职进展</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="top-bar">
        <text class="top-title">我的求职进展</text>
        <text class="top-link" @click="goInterviews">面试日程 ›</text>
      </view>

      <scroll-view scroll-x class="status-tabs" :show-scrollbar="false">
        <text
          v-for="t in APP_STATUS_TABS"
          :key="t.value"
          class="status-tab"
          :class="{ on: statusFilter === t.value }"
          @click="switchStatus(t.value)"
        >{{ t.label }}</text>
      </scroll-view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">{{ statusFilter === '' ? '暂无投递记录' : '该状态下暂无投递' }}</text>
        <button type="primary" size="mini" class="mt" @click="goJobs">去职位大厅</button>
      </view>

      <view v-for="a in list" :key="a.id" class="app-card" @click="openDetail(a)">
        <view class="ac-head">
          <text class="ac-title">{{ (a.job && a.job.title) || '职位已下架' }}</text>
          <text class="ac-salary">{{ (a.job && a.job.salaryText) || '面议' }}</text>
        </view>
        <text class="ac-company">{{ (a.company && a.company.name) || '—' }} · {{ (a.job && a.job.cityName) || '' }}</text>
        <view class="ac-meta">
          <text class="ac-time">投递于 {{ shortTime(a.appliedAt) }}</text>
          <text class="ac-status" :style="{ color: appStatusColor(a.status) }">{{ a.statusText || appStatusText(a.status) }}</text>
        </view>
        <view class="ac-foot">
          <text class="ac-no">编号 {{ a.applicationNo }}</text>
          <view class="ac-actions">
            <text v-if="Number(a.status) === 0" class="act danger" @click.stop="onWithdraw(a)">撤回</text>
            <text class="act primary">查看进展 ›</text>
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
import { APP_STATUS_TABS, appStatusColor, appStatusText, shortTime } from '@/utils/progress'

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
function goJobs() {
  uni.navigateTo({ url: '/pages/jobs/jobs' })
}
function goInterviews() {
  uni.navigateTo({ url: '/pages/progress/interviews' })
}
function openDetail(a: any) {
  uni.navigateTo({ url: `/pages/progress/application?id=${a.id}` })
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
    const r = await applicationApi.myApplications(params)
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

function onWithdraw(a: any) {
  uni.showModal({
    title: '撤回投递',
    content: '确定撤回该投递？仅未查看且 24 小时内的投递可撤回。',
    confirmText: '确认撤回',
    cancelText: '再想想',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await applicationApi.withdraw(String(a.id))
        uni.showToast({ title: '已撤回', icon: 'none' })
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
.app-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.ac-head { display: flex; justify-content: space-between; align-items: center; }
.ac-title { font-size: 30rpx; font-weight: 600; flex: 1; margin-right: 16rpx; }
.ac-salary { color: #f56c6c; font-weight: 700; font-size: 28rpx; flex-shrink: 0; }
.ac-company { display: block; margin-top: 10rpx; color: #5f7375; font-size: 24rpx; }
.ac-meta { margin-top: 14rpx; display: flex; justify-content: space-between; align-items: center; }
.ac-time { color: #8fa2a3; font-size: 24rpx; }
.ac-status { font-size: 26rpx; font-weight: 600; }
.ac-foot { margin-top: 18rpx; padding-top: 18rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: space-between; align-items: center; }
.ac-no { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 22rpx; color: #8fa2a3; }
.ac-actions { display: flex; align-items: center; }
.act { margin-left: 32rpx; font-size: 26rpx; color: #5f7375; }
.act.primary { color: #0aa59c; font-weight: 600; }
.act.danger { color: #f56c6c; }
.load-more { margin-top: 28rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
.muted { color: #8fa2a3; }
</style>
