<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理职位</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
    </view>

    <template v-else>
      <view class="top-bar">
        <view class="quota-row">
          <text class="quota-text">招聘中 {{ quota.onlineCount || 0 }}/{{ quota.onlineLimit || 0 }}</text>
          <text class="quota-dot">·</text>
          <text class="quota-text">今日刷新剩 {{ quota.refreshRemaining ?? 0 }}/{{ quota.refreshDaily ?? 0 }}</text>
        </view>
        <button type="primary" size="mini" class="publish-btn" @click="goCreate">发布职位</button>
      </view>

      <view class="search-bar">
        <input v-model="keyword" class="search-input" placeholder="搜索职位名称" confirm-type="search" @confirm="search" />
        <text class="search-btn" @click="search">搜索</text>
      </view>

      <scroll-view scroll-x class="status-tabs" :show-scrollbar="false">
        <text
          v-for="t in JOB_STATUS_TABS"
          :key="t.value"
          class="status-tab"
          :class="{ on: statusFilter === t.value }"
          @click="switchStatus(t.value)"
        >{{ t.label }}</text>
      </scroll-view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">{{ statusFilter === '' && !keyword ? '还没有发布职位' : '暂无符合条件的职位' }}</text>
        <button v-if="statusFilter === '' && !keyword" type="primary" size="mini" class="mt" @click="goCreate">发布职位</button>
      </view>

      <view v-for="job in list" :key="job.id" class="job-card" @click="openEdit(job)">
        <view class="jc-head">
          <text class="jc-title">{{ job.title }}</text>
          <text class="jc-status" :style="{ color: jobStatusColor(job.status) }">{{ jobStatusText(job.status) }}</text>
        </view>
        <view class="jc-salary">
          <text class="salary-text">{{ salaryText(job) }}</text>
          <text class="muted small">{{ cityName(job.cityCode) }}{{ job.businessArea ? ' · ' + job.businessArea : '' }} · {{ expText(job.experienceCode) }} · {{ degreeText(job.degreeCode) }}</text>
        </view>
        <view class="jc-stats">
          <text class="stat-item">浏览 {{ job.viewCount ?? 0 }}</text>
          <text class="stat-item">沟通 {{ job.chatCount ?? 0 }}</text>
          <text class="stat-item">投递 {{ job.applyCount ?? 0 }}</text>
          <text class="stat-item">收藏 {{ job.favoriteCount ?? 0 }}</text>
        </view>
        <text v-if="job.auditRemark && Number(job.status) === 3" class="reject-tip">驳回原因：{{ job.auditRemark }}</text>
        <view class="jc-foot">
          <text class="muted small">{{ job.jobNo }}</text>
          <text class="muted small">更新 {{ shortTime(job.updatedAt || job.createdAt) }}</text>
        </view>
        <view v-if="job.expired" class="expired-tag">已过期</view>
        <view class="jc-actions">
          <text class="act" @click.stop="openEdit(job)">编辑</text>
          <text class="act" @click.stop="onStats(job)">数据</text>
          <text
            v-for="a in jobActions(job.status)"
            :key="a.action"
            class="act"
            :class="{ warn: a.warn, primary: a.action === 'refresh' || a.action === 'offline' }"
            @click.stop="onAction(job, a.action, a.label)"
          >{{ a.label }}</text>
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
import { onLoad, onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { recruiterJobApi, salaryText, expText, degreeText, cityName } from '@/api/job'
import { shortTime } from '@/utils/progress'
import { JOB_STATUS_TABS, jobStatusText, jobStatusColor, jobActions, JOB_ACTION_CONFIRM, type JobActionItem } from '@/utils/recruiter'

const store = useUserStore()

const statusFilter = ref('')
const keyword = ref('')
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)
const quota = ref<any>({})
const acted = ref('')

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goCreate() {
  uni.navigateTo({ url: '/pages/recruiter/jobs/edit' })
}
function openEdit(job: any) {
  uni.navigateTo({ url: `/pages/recruiter/jobs/edit?id=${job.id}` })
}

async function loadQuota() {
  try {
    quota.value = (await recruiterJobApi.quota()) || {}
  } catch {
    /* ignore */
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
    const params: any = { pageNum: pageNum.value, pageSize, scope: 'mine' }
    if (statusFilter.value !== '') params.status = Number(statusFilter.value)
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    const r = await recruiterJobApi.list(params)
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

function search() {
  load(true)
}

async function onStats(job: any) {
  try {
    const s = await recruiterJobApi.stats(String(job.id))
    uni.showModal({
      title: '职位数据',
      content: `浏览 ${s?.viewCount ?? 0}（今日 ${s?.todayView ?? 0}）\n收藏 ${s?.favoriteCount ?? 0} · 沟通 ${s?.chatCount ?? 0} · 投递 ${s?.applyCount ?? 0}\n投递转化率 ${s?.applyRate ?? 0}%`,
      showCancel: false,
      confirmText: '知道了'
    })
  } catch {
    /* toast 已提示 */
  }
}

function onAction(job: any, action: JobActionItem['action'], label: string) {
  if (acted.value) return
  const cfg = JOB_ACTION_CONFIRM[action]
  uni.showModal({
    title: cfg ? cfg.title : label,
    content: cfg ? cfg.content(job) : `确认${label}「${job.title}」？`,
    confirmText: cfg ? cfg.ok : label,
    success: async (res: any) => {
      if (!res.confirm) return
      acted.value = String(job.id)
      try {
        await recruiterJobApi.action(String(job.id), action)
        uni.showToast({ title: `已${label}`, icon: 'success' })
        await Promise.all([load(true), loadQuota()])
      } catch {
        /* toast 已提示 */
      } finally {
        acted.value = ''
      }
    }
  })
}

onLoad((query: any) => {
  if (query && query.status != null && query.status !== '') statusFilter.value = String(query.status)
})

let inited = false
onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
  }
  if (!store.isRecruiter) return
  const first = !inited
  inited = true
  if (first) loadQuota()
  await load(true)
  if (!first) loadQuota()
})

onPullDownRefresh(async () => {
  await Promise.all([load(true), loadQuota()])
  uni.stopPullDownRefresh()
})

onReachBottom(() => {
  loadMore()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.mt { margin-top: 28rpx; }
.top-bar { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.quota-row { display: flex; align-items: center; gap: 8rpx; flex-wrap: wrap; }
.quota-text { font-size: 24rpx; color: #5f7375; }
.quota-dot { color: #a9b8b9; }
.publish-btn { margin: 0; flex-shrink: 0; }
.search-bar { margin-top: 20rpx; display: flex; align-items: center; background: #fff; border-radius: 16rpx; padding: 0 8rpx 0 24rpx; height: 76rpx; }
.search-input { flex: 1; font-size: 26rpx; height: 76rpx; }
.search-btn { font-size: 26rpx; color: #0aa59c; padding: 12rpx 20rpx; }
.status-tabs { white-space: nowrap; margin-top: 20rpx; }
.status-tab { display: inline-block; font-size: 25rpx; color: #5f7375; background: #fff; padding: 12rpx 24rpx; border-radius: 28rpx; margin-right: 14rpx; }
.status-tab.on { background: #0aa59c; color: #fff; }
.job-card { background: #fff; border-radius: 16rpx; padding: 26rpx 28rpx; margin-top: 20rpx; }
.jc-head { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.jc-title { font-size: 31rpx; font-weight: 600; color: #1f2d2f; flex: 1; word-break: break-all; }
.jc-status { font-size: 24rpx; flex-shrink: 0; font-weight: 600; }
.jc-salary { margin-top: 12rpx; display: flex; flex-direction: column; gap: 6rpx; }
.salary-text { font-size: 28rpx; font-weight: 600; color: #e6502b; }
.jc-stats { margin-top: 16rpx; display: flex; gap: 22rpx; flex-wrap: wrap; }
.stat-item { font-size: 23rpx; color: #5f7375; }
.reject-tip { display: block; margin-top: 12rpx; font-size: 23rpx; color: #f56c6c; }
.jc-foot { margin-top: 14rpx; display: flex; justify-content: space-between; flex-wrap: wrap; gap: 8rpx; }
.jc-actions { margin-top: 18rpx; padding-top: 16rpx; border-top: 1rpx solid #edf4f4; display: flex; flex-wrap: wrap; gap: 10rpx; }
.act { font-size: 23rpx; color: #5f7375; background: #f2f8f8; padding: 8rpx 20rpx; border-radius: 8rpx; }
.act.primary { color: #0aa59c; background: #e8f8f7; }
.act.warn { color: #f56c6c; background: #fef0f0; }
.expired-tag { margin-top: 12rpx; display: inline-block; font-size: 22rpx; color: #f56c6c; background: #fef0f0; padding: 2rpx 14rpx; border-radius: 8rpx; }
.load-more { margin-top: 24rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
</style>
