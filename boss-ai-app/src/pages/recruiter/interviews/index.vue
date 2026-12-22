<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理面试</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
    </view>

    <template v-else>
      <view class="filter-row">
        <picker mode="selector" :range="jobLabels" :value="jobIdx" @change="onJobChange">
          <view class="job-pick">
            <text class="job-pick-text">{{ jobLabels[jobIdx] }}</text>
            <text class="arrow">▾</text>
          </view>
        </picker>
        <text class="total-text">共 {{ total }} 场面试</text>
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
        <text class="muted small mt8">可在候选人详情页发起面试</text>
      </view>

      <view v-for="iv in list" :key="iv.id" class="iv-card" @click="openDetail(iv)">
        <view class="ic-head">
          <text class="ic-title">{{ iv.candidate?.nickname || '候选人' }} · {{ iv.jobTitle || '面试' }}</text>
          <text class="ic-status" :style="{ color: ivStatusColor(iv.status) }">{{ iv.statusText || ivStatusText(iv.status) }}</text>
        </view>
        <view class="ic-meta">
          <text class="tag">{{ iv.interviewTypeText || interviewTypeText(iv.interviewType) }}</text>
          <text class="tag">第 {{ iv.round }} 轮</text>
          <text class="muted small">{{ iv.companyName || '' }}</text>
        </view>
        <view class="ic-time">
          <text class="time-text">{{ shortTime(iv.startTime) }}</text>
          <text class="muted small">{{ iv.durationMin }} 分钟</text>
        </view>
        <text class="ic-addr">{{ iv.address || iv.meetingUrl || '面试地点待沟通' }}</text>
        <view class="ic-contact">
          <text class="muted small">联系人：{{ iv.contactName || '-' }} {{ iv.contactPhone || '' }}</text>
          <text class="muted small">求职进展：{{ iv.applicationStatusText || appStatusText(iv.applicationStatus) }}</text>
        </view>
        <view v-if="(iv.feedbacks || []).length" class="fb-box">
          <text v-for="f in iv.feedbacks" :key="f.id" class="fb-line">面试反馈：{{ f.interviewerName || '面试官' }} · {{ f.resultText || fbResultText(f.result) }}<text v-if="f.rating"> · {{ f.rating }} 星</text></text>
        </view>
        <view class="ic-foot">
          <text class="muted small">{{ iv.interviewNo }}</text>
          <view class="ic-actions">
            <text class="act" @click.stop="openDetail(iv)">详情</text>
            <text v-if="[0, 1, 3].includes(Number(iv.status))" class="act primary" @click.stop="goEdit(iv)">改期</text>
            <text v-if="Number(iv.status) === 1" class="act success" @click.stop="onComplete(iv)">完成</text>
            <text v-if="![4, 5].includes(Number(iv.status))" class="act warn" @click.stop="openCancel(iv)">取消</text>
            <text v-if="Number(iv.status) !== 4 && !hasMyFeedback(iv)" class="act primary" @click.stop="goFeedback(iv)">反馈</text>
          </view>
        </view>
      </view>

      <view v-if="list.length" class="load-more">
        <text v-if="loadingMore">加载中...</text>
        <text v-else-if="hasMore" class="more-link" @click="loadMore">加载更多</text>
        <text v-else class="muted">没有更多了</text>
      </view>

      <view v-if="cancelVisible" class="mask" @click="cancelVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">取消面试</text>
          <text class="muted small">取消后求职进展将回到沟通中，候选人会收到通知</text>
          <input v-model="cancelReason" class="sheet-input" maxlength="255" placeholder="取消原因（选填）" />
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn" :disabled="cancelling" @click="cancelVisible = false">再想想</button>
            <button size="mini" type="warn" class="sheet-btn" :disabled="cancelling" @click="doCancel">{{ cancelling ? '取消中...' : '确认取消' }}</button>
          </view>
        </view>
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
import {
  IV_STATUS_TABS,
  appStatusText,
  ivStatusColor,
  ivStatusText,
  interviewTypeText,
  shortTime
} from '@/utils/progress'
import { fbResultText } from '@/utils/recruiter'

const store = useUserStore()

const statusFilter = ref('')
const jobFilter = ref('')
const jobOptions = ref<any[]>([])
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)

const cancelVisible = ref(false)
const cancelReason = ref('')
const cancelling = ref(false)
const cancelTarget = ref<any>(null)

const jobLabels = computed(() => ['全部职位', ...jobOptions.value.map((j) => j.title)])
const jobIdx = computed(() => {
  if (!jobFilter.value) return 0
  const i = jobOptions.value.findIndex((j) => String(j.id) === String(jobFilter.value))
  return i < 0 ? 0 : i + 1
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function noop() {}
function openDetail(iv: any) {
  uni.navigateTo({ url: `/pages/recruiter/interviews/detail?id=${iv.id}` })
}
function goEdit(iv: any) {
  uni.navigateTo({ url: `/pages/recruiter/interviews/edit?id=${iv.id}` })
}
function goFeedback(iv: any) {
  uni.navigateTo({ url: `/pages/recruiter/interviews/detail?id=${iv.id}&fb=1` })
}

function myRecruiterId() {
  return store.me?.recruiter?.id != null ? String(store.me.recruiter.id) : ''
}
function hasMyFeedback(iv: any) {
  const rid = myRecruiterId()
  if (!rid) return false
  return (iv.feedbacks || []).some((f: any) => String(f.interviewerId) === rid)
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
    const r = await recruiterApplicationApi.interviews(params)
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

function onJobChange(e: any) {
  const i = Number(e.detail.value)
  jobFilter.value = i <= 0 ? '' : String(jobOptions.value[i - 1]?.id || '')
  load(true)
}

function onComplete(iv: any) {
  uni.showModal({
    title: '完成面试',
    content: `确认将「${iv.candidate?.nickname || '候选人'}」第 ${iv.round} 轮面试标记为已完成？`,
    confirmText: '确认完成',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await recruiterApplicationApi.completeInterview(String(iv.id))
        uni.showToast({ title: '已标记完成', icon: 'success' })
        await load(true)
      } catch {
        /* toast 已提示 */
      }
    }
  })
}

function openCancel(iv: any) {
  cancelTarget.value = iv
  cancelReason.value = ''
  cancelVisible.value = true
}

async function doCancel() {
  if (cancelling.value || !cancelTarget.value) return
  cancelling.value = true
  try {
    await recruiterApplicationApi.cancelInterview(String(cancelTarget.value.id), { reason: cancelReason.value.trim() || undefined })
    cancelVisible.value = false
    uni.showToast({ title: '面试已取消', icon: 'success' })
    await load(true)
  } catch {
    /* toast 已提示 */
  } finally {
    cancelling.value = false
  }
}

onLoad((query: any) => {
  if (query && query.status != null && query.status !== '') statusFilter.value = String(query.status)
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
  if (first) loadJobs()
  await load(true)
  if (!first) loadJobs()
})

onPullDownRefresh(async () => {
  await load(true)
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
.mt8 { margin-top: 10rpx; }
.filter-row { display: flex; align-items: center; justify-content: space-between; gap: 14rpx; }
.job-pick { background: #fff; border-radius: 14rpx; padding: 0 20rpx; height: 72rpx; display: flex; align-items: center; max-width: 420rpx; }
.job-pick-text { font-size: 25rpx; color: #1f2d2f; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.arrow { color: #8fa2a3; font-size: 22rpx; margin-left: 8rpx; }
.total-text { font-size: 23rpx; color: #8fa2a3; }
.status-tabs { white-space: nowrap; margin-top: 18rpx; }
.status-tab { display: inline-block; font-size: 24rpx; color: #5f7375; background: #fff; padding: 12rpx 22rpx; border-radius: 28rpx; margin-right: 12rpx; }
.status-tab.on { background: #0aa59c; color: #fff; }
.iv-card { background: #fff; border-radius: 16rpx; padding: 26rpx 28rpx; margin-top: 20rpx; }
.ic-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 14rpx; }
.ic-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; flex: 1; }
.ic-status { font-size: 24rpx; font-weight: 600; flex-shrink: 0; }
.ic-meta { margin-top: 12rpx; display: flex; align-items: center; gap: 10rpx; flex-wrap: wrap; }
.tag { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.ic-time { margin-top: 14rpx; display: flex; justify-content: space-between; align-items: baseline; }
.time-text { font-size: 28rpx; font-weight: 600; color: #1f2d2f; }
.ic-addr { display: block; margin-top: 8rpx; font-size: 25rpx; color: #5f7375; word-break: break-all; }
.ic-contact { margin-top: 10rpx; display: flex; flex-direction: column; gap: 4rpx; }
.fb-box { margin-top: 12rpx; background: #f0f8f8; border-radius: 10rpx; padding: 12rpx 16rpx; display: flex; flex-direction: column; gap: 6rpx; }
.fb-line { font-size: 23rpx; color: #5f7375; }
.ic-foot { margin-top: 16rpx; padding-top: 14rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: space-between; align-items: center; gap: 10rpx; flex-wrap: wrap; }
.ic-actions { display: flex; gap: 8rpx; flex-wrap: wrap; }
.act { font-size: 23rpx; color: #5f7375; background: #f2f8f8; padding: 8rpx 18rpx; border-radius: 8rpx; }
.act.primary { color: #0aa59c; background: #e8f8f7; }
.act.success { color: #67c23a; background: #f0f9eb; }
.act.warn { color: #f56c6c; background: #fef0f0; }
.load-more { margin-top: 24rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; display: flex; flex-direction: column; gap: 20rpx; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.sheet-input { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 16rpx 20rpx; font-size: 27rpx; height: 76rpx; }
.sheet-foot { display: flex; justify-content: flex-end; gap: 16rpx; }
.sheet-btn { margin: 0; }
</style>
