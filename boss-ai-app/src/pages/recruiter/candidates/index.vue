<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看候选人</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
    </view>

    <template v-else>
      <view class="stats-bar">
        <text class="stats-main">共 {{ stats.total ?? 0 }} 份投递</text>
        <text class="stats-sub">今日新增 {{ stats.todayNew ?? 0 }} · 待处理 {{ pendingCount }}</text>
      </view>

      <view class="filter-row">
        <picker mode="selector" :range="jobLabels" :value="jobIdx" @change="onJobChange">
          <view class="job-pick">
            <text class="job-pick-text">{{ jobLabels[jobIdx] }}</text>
            <text class="arrow">▾</text>
          </view>
        </picker>
        <view class="search-box">
          <input v-model="keyword" class="search-input" placeholder="候选人昵称 / 职位" confirm-type="search" @confirm="search" />
          <text class="search-btn" @click="search">搜索</text>
        </view>
      </view>

      <scroll-view scroll-x class="status-tabs" :show-scrollbar="false">
        <text
          v-for="t in APP_STATUS_TABS"
          :key="t.value"
          class="status-tab"
          :class="{ on: statusFilter === t.value }"
          @click="switchStatus(t.value)"
        >{{ t.label }}{{ tabCount(t.value) }}</text>
      </scroll-view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">{{ statusFilter === '' && !keyword ? '暂未收到投递' : '暂无符合条件的候选人' }}</text>
      </view>

      <view v-for="a in list" :key="a.id" class="cand-card" @click="openDetail(a)">
        <view class="cc-head">
          <view class="avatar">
            <image v-if="a.candidate?.avatar" :src="a.candidate.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ (a.candidate?.nickname || a.candidate?.name || '候')[0] }}</text>
          </view>
          <view class="cc-main">
            <view class="cc-name-row">
              <text class="cc-name">{{ a.candidate?.nickname || a.candidate?.name || '候选人' }}</text>
              <text class="cc-status" :style="{ color: appStatusColor(Number(a.status)) }">{{ a.statusText || appStatusText(a.status) }}</text>
            </view>
            <text class="muted small">{{ candidateMeta(a.candidate) }}</text>
          </view>
        </view>

        <view class="cc-job">
          <text class="job-title">{{ a.job?.title || '目标职位' }}</text>
          <text class="muted small">{{ a.job?.salaryText || '' }} · {{ a.job?.cityName || '' }}</text>
        </view>

        <text v-if="a.greeting" class="cc-greeting">“{{ a.greeting }}”</text>

        <view class="cc-foot">
          <text class="muted small">投递于 {{ shortTime(a.appliedAt) }}</text>
          <view class="cc-actions">
            <text class="act" @click.stop="openDetail(a)">详情</text>
            <text class="act primary" @click.stop="startChat(a)">沟通</text>
            <text class="act success" @click.stop="goInterview(a)">发起面试</text>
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
import { computed, ref } from 'vue'
import { onLoad, onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { recruiterApplicationApi } from '@/api/application'
import { recruiterJobApi } from '@/api/job'
import { imApi } from '@/api/im'
import { APP_STATUS_TABS, appStatusColor, appStatusText, shortTime } from '@/utils/progress'

const store = useUserStore()

const statusFilter = ref('')
const keyword = ref('')
const jobFilter = ref('')
const jobOptions = ref<any[]>([])
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)
const stats = ref<any>({ list: [], total: 0, todayNew: 0 })
const chatting = ref('')

const jobLabels = computed(() => ['全部职位', ...jobOptions.value.map((j) => j.title)])
const jobIdx = computed(() => {
  if (!jobFilter.value) return 0
  const i = jobOptions.value.findIndex((j) => String(j.id) === String(jobFilter.value))
  return i < 0 ? 0 : i + 1
})
const pendingCount = computed(() => {
  const row = (stats.value.list || []).find((x: any) => Number(x.status) === 0)
  return row ? Number(row.count) || 0 : 0
})

function tabCount(v: string) {
  const rows = stats.value.list || []
  if (v === '') return rows.reduce((s: number, x: any) => s + (Number(x.count) || 0), 0) || ''
  const row = rows.find((x: any) => String(x.status) === v)
  const n = row ? Number(row.count) || 0 : 0
  return n > 0 ? `(${n})` : ''
}

function candidateMeta(c: any) {
  if (!c) return ''
  return [
    c.workYearsText || '',
    c.degreeText || '',
    c.cityName || '',
    c.age ? `${c.age}岁` : ''
  ].filter(Boolean).join(' · ')
}

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function openDetail(a: any) {
  uni.navigateTo({ url: `/pages/recruiter/candidates/detail?id=${a.applicationId || a.id}` })
}
function goInterview(a: any) {
  uni.navigateTo({ url: `/pages/recruiter/interviews/edit?applicationId=${a.applicationId || a.id}` })
}

async function startChat(a: any) {
  if (chatting.value) return
  const jobId = a.job?.id
  const userId = a.candidate?.userId || a.userId
  if (!jobId || !userId) {
    uni.showToast({ title: '缺少职位或候选人信息', icon: 'none' })
    return
  }
  chatting.value = String(a.id)
  try {
    const r = await imApi.createConversation({ jobId: String(jobId), userId: String(userId) })
    const cid = String((r && r.convId) || (r && r.conversation && r.conversation.convId) || '')
    if (!cid) {
      uni.showToast({ title: '创建会话失败', icon: 'none' })
      return
    }
    uni.navigateTo({ url: `/pages/im/chat?convId=${cid}&role=recruiter` })
  } catch {
    /* toast 已提示 */
  } finally {
    chatting.value = ''
  }
}

async function loadStats() {
  try {
    const s = await recruiterApplicationApi.stats()
    stats.value = s || { list: [], total: 0, todayNew: 0 }
  } catch {
    /* ignore */
  }
}

async function loadJobs() {
  try {
    const r = await recruiterJobApi.list({ pageNum: 1, pageSize: 50, scope: 'mine' })
    jobOptions.value = r?.list || []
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
    const params: any = { pageNum: pageNum.value, pageSize }
    if (statusFilter.value !== '') params.status = Number(statusFilter.value)
    if (jobFilter.value) params.jobId = jobFilter.value
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    const r = await recruiterApplicationApi.applications(params)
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

function onJobChange(e: any) {
  const i = Number(e.detail.value)
  jobFilter.value = i <= 0 ? '' : String(jobOptions.value[i - 1]?.id || '')
  load(true)
}

onLoad((query: any) => {
  if (query && query.status != null && query.status !== '') statusFilter.value = String(query.status)
  if (query && query.jobId) {
    jobFilter.value = String(query.jobId)
  }
})

let inited = false
onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try { await store.fetchMe() } catch { /* ignore */ }
  }
  if (!store.isRecruiter) return
  const first = !inited
  inited = true
  if (first) {
    loadJobs()
    loadStats()
  }
  await load(true)
  if (!first) {
    loadJobs()
    loadStats()
  }
})

onPullDownRefresh(async () => {
  await Promise.all([load(true), loadStats()])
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
.stats-bar { display: flex; justify-content: space-between; align-items: baseline; background: #fff; border-radius: 16rpx; padding: 22rpx 26rpx; gap: 16rpx; }
.stats-main { font-size: 28rpx; font-weight: 600; color: #1f2d2f; }
.stats-sub { font-size: 23rpx; color: #8fa2a3; }
.filter-row { margin-top: 18rpx; display: flex; align-items: center; gap: 14rpx; }
.job-pick { background: #fff; border-radius: 14rpx; padding: 0 20rpx; height: 72rpx; display: flex; align-items: center; max-width: 240rpx; }
.job-pick-text { font-size: 25rpx; color: #1f2d2f; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.arrow { color: #8fa2a3; font-size: 22rpx; margin-left: 8rpx; }
.search-box { flex: 1; display: flex; align-items: center; background: #fff; border-radius: 14rpx; padding: 0 6rpx 0 20rpx; height: 72rpx; }
.search-input { flex: 1; font-size: 25rpx; height: 72rpx; }
.search-btn { font-size: 25rpx; color: #0aa59c; padding: 10rpx 16rpx; }
.status-tabs { white-space: nowrap; margin-top: 18rpx; }
.status-tab { display: inline-block; font-size: 24rpx; color: #5f7375; background: #fff; padding: 12rpx 22rpx; border-radius: 28rpx; margin-right: 12rpx; }
.status-tab.on { background: #0aa59c; color: #fff; }
.cand-card { background: #fff; border-radius: 16rpx; padding: 26rpx 28rpx; margin-top: 20rpx; }
.cc-head { display: flex; align-items: center; }
.avatar { width: 84rpx; height: 84rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 32rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 84rpx; height: 84rpx; }
.cc-main { margin-left: 20rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 8rpx; }
.cc-name-row { display: flex; align-items: center; justify-content: space-between; gap: 12rpx; }
.cc-name { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.cc-status { font-size: 24rpx; font-weight: 600; flex-shrink: 0; }
.cc-job { margin-top: 16rpx; display: flex; justify-content: space-between; align-items: baseline; gap: 12rpx; flex-wrap: wrap; }
.job-title { font-size: 26rpx; color: #0aa59c; font-weight: 600; }
.cc-greeting { display: block; margin-top: 12rpx; font-size: 25rpx; color: #5f7375; background: #f0f8f8; border-radius: 10rpx; padding: 14rpx 18rpx; line-height: 1.5; }
.cc-foot { margin-top: 18rpx; padding-top: 16rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: space-between; align-items: center; gap: 12rpx; flex-wrap: wrap; }
.cc-actions { display: flex; gap: 10rpx; }
.act { font-size: 23rpx; color: #5f7375; background: #f2f8f8; padding: 8rpx 20rpx; border-radius: 8rpx; }
.act.primary { color: #0aa59c; background: #e8f8f7; }
.act.success { color: #67c23a; background: #f0f9eb; }
.load-more { margin-top: 24rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
</style>
