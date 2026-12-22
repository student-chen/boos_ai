<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看招聘数据</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后查看招聘数据</text>
    </view>

    <template v-else>
      <view v-if="loading && !loaded" class="card tip">加载中...</view>

      <template v-else>
        <view class="card hero">
          <view class="hero-head">
            <text class="hero-title">招聘数据概览</text>
            <text class="link" @click="load">刷新</text>
          </view>
          <view class="kpi-grid">
            <view class="kpi">
              <text class="kpi-num">{{ overview.totalView ?? 0 }}</text>
              <text class="kpi-label">职位浏览</text>
            </view>
            <view class="kpi">
              <text class="kpi-num blue">{{ overview.totalChat ?? 0 }}</text>
              <text class="kpi-label">沟通数</text>
            </view>
            <view class="kpi">
              <text class="kpi-num green">{{ overview.totalApply ?? 0 }}</text>
              <text class="kpi-label">收到投递</text>
            </view>
            <view class="kpi">
              <text class="kpi-num orange">{{ overview.totalFavorite ?? 0 }}</text>
              <text class="kpi-label">被收藏</text>
            </view>
          </view>
          <view class="rate-row">
            <text class="rate-item">浏览→沟通 {{ convRate(overview.totalView, overview.totalChat) }}</text>
            <text class="rate-item">浏览→投递 {{ convRate(overview.totalView, overview.totalApply) }}</text>
            <text class="rate-item">沟通→投递 {{ convRate(overview.totalChat, overview.totalApply) }}</text>
          </view>
          <view class="job-counts">
            <text class="jc">全部职位 {{ overview.totalJobs ?? 0 }}</text>
            <text class="jc green">招聘中 {{ overview.onlineCount ?? 0 }}</text>
            <text class="jc orange">待审核 {{ overview.pendingCount ?? 0 }}</text>
            <text class="jc muted-num">已下线 {{ overview.offlineCount ?? 0 }}</text>
          </view>
        </view>

        <view class="card">
          <view class="sec-head">
            <text class="sec-title">投递状态分布</text>
            <text class="muted small">共 {{ appStats.total ?? 0 }} 份 · 今日新增 {{ appStats.todayNew ?? 0 }}</text>
          </view>
          <view v-if="!funnel.length" class="empty">暂无投递数据</view>
          <view v-for="s in funnel" :key="s.status" class="bar-row">
            <text class="bar-label">{{ s.statusText || statusName(s.status) }}</text>
            <view class="bar-track">
              <view class="bar-fill" :style="{ width: barWidth(s.count) }" />
            </view>
            <text class="bar-num">{{ s.count ?? 0 }}</text>
          </view>
        </view>

        <view class="card">
          <view class="sec-head">
            <text class="sec-title">职位数据明细</text>
            <text class="muted small">共 {{ jobs.length }} 个职位</text>
          </view>
          <view v-if="!jobs.length" class="empty">暂无职位，发布职位后可查看数据</view>
          <view v-for="j in jobs" :key="j.id" class="job-row" @click="openStat(j)">
            <view class="job-main">
              <view class="job-title-row">
                <text class="job-title">{{ j.title || '未命名职位' }}</text>
                <text class="job-status" :style="{ color: jobStatusColor(j.status) }">{{ j.statusText || jobStatusText(j.status) }}</text>
              </view>
              <text class="muted small">浏览 {{ j.viewCount ?? 0 }} · 沟通 {{ j.chatCount ?? 0 }} · 投递 {{ j.applyCount ?? 0 }} · 收藏 {{ j.favoriteCount ?? 0 }}</text>
            </view>
            <text class="arrow">›</text>
          </view>
        </view>

        <view class="foot muted small">数据来源：老板 AI 直聘招聘服务实时统计</view>
      </template>

      <view v-if="statVisible" class="mask" @click="statVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">{{ statJob && statJob.title ? statJob.title : '职位数据' }}</text>
          <view v-if="statLoading" class="empty">加载中...</view>
          <template v-else-if="statData">
            <view class="stat-grid">
              <view class="stat-item">
                <text class="stat-num">{{ statData.viewCount ?? 0 }}</text>
                <text class="stat-label">累计浏览</text>
              </view>
              <view class="stat-item">
                <text class="stat-num">{{ statData.todayView ?? 0 }}</text>
                <text class="stat-label">今日浏览</text>
              </view>
              <view class="stat-item">
                <text class="stat-num">{{ statData.chatCount ?? 0 }}</text>
                <text class="stat-label">沟通数</text>
              </view>
              <view class="stat-item">
                <text class="stat-num">{{ statData.applyCount ?? 0 }}</text>
                <text class="stat-label">收到投递</text>
              </view>
              <view class="stat-item">
                <text class="stat-num">{{ statData.favoriteCount ?? 0 }}</text>
                <text class="stat-label">被收藏</text>
              </view>
              <view class="stat-item">
                <text class="stat-num green">{{ statData.applyRate ?? 0 }}%</text>
                <text class="stat-label">浏览→投递转化</text>
              </view>
            </view>
          </template>
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn ghost" @click="statVisible = false">关闭</button>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { recruiterJobApi } from '@/api/job'
import { recruiterApplicationApi } from '@/api/application'
import { jobStatusColor, jobStatusText } from '@/utils/recruiter'

const STATUS_NAMES = ['待处理', '已查看', '沟通中', '面试中', '已录用', '不合适', '已关闭', '已取消']

const store = useUserStore()

const loading = ref(false)
const loaded = ref(false)
const overview = ref<any>({})
const appStats = ref<any>({ list: [], total: 0, todayNew: 0 })
const jobs = ref<any[]>([])

const statVisible = ref(false)
const statLoading = ref(false)
const statData = ref<any>(null)
const statJob = ref<any>(null)

const funnel = computed<any[]>(() => (appStats.value && appStats.value.list) || [])
const funnelMax = computed(() => {
  let m = 0
  for (const s of funnel.value) {
    const c = Number(s.count) || 0
    if (c > m) m = c
  }
  return m
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function noop() {}

function statusName(s: any) {
  return STATUS_NAMES[Number(s)] || '未知'
}

function convRate(a: any, b: any) {
  const x = Number(a) || 0
  const y = Number(b) || 0
  if (x <= 0) return '0%'
  return `${Math.round((y * 100) / x)}%`
}

function barWidth(count: any) {
  const c = Number(count) || 0
  const m = funnelMax.value
  if (m <= 0 || c <= 0) return '0%'
  return `${Math.max(4, Math.round((c * 100) / m))}%`
}

async function load() {
  if (!store.token) return
  loading.value = true
  try {
    const [ov, st, jb] = await Promise.all([
      recruiterJobApi.overview().catch(() => null),
      recruiterApplicationApi.stats().catch(() => null),
      recruiterJobApi.list({ pageNum: 1, pageSize: 50 }).catch(() => null)
    ])
    if (ov) overview.value = ov
    if (st) appStats.value = st
    jobs.value = (jb && jb.list) || []
    loaded.value = true
  } finally {
    loading.value = false
  }
}

async function openStat(j: any) {
  statJob.value = j
  statData.value = null
  statLoading.value = true
  statVisible.value = true
  try {
    statData.value = await recruiterJobApi.stats(String(j.id))
  } catch {
    statVisible.value = false
  } finally {
    statLoading.value = false
  }
}

onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      return
    }
  }
  if (store.me && !store.isRecruiter) return
  load()
})

onPullDownRefresh(async () => {
  if (store.token && store.isRecruiter) await load()
  uni.stopPullDownRefresh()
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
.hero { margin-top: 24rpx; }
.hero-head { display: flex; justify-content: space-between; align-items: center; }
.hero-title { font-size: 32rpx; font-weight: 700; color: #1f2d2f; }
.link { font-size: 25rpx; color: #0aa59c; }
.kpi-grid { margin-top: 24rpx; display: flex; flex-wrap: wrap; }
.kpi { width: 25%; display: flex; flex-direction: column; align-items: center; padding: 10rpx 0; }
.kpi-num { font-size: 38rpx; font-weight: 700; color: #1f2d2f; }
.kpi-num.blue { color: #0aa59c; }
.kpi-num.green { color: #67c23a; }
.kpi-num.orange { color: #e6a23c; }
.kpi-label { margin-top: 6rpx; font-size: 22rpx; color: #8fa2a3; }
.rate-row { margin-top: 20rpx; background: #f0f8f8; border-radius: 12rpx; padding: 16rpx 18rpx; display: flex; flex-wrap: wrap; gap: 10rpx 24rpx; }
.rate-item { font-size: 23rpx; color: #5f7375; }
.job-counts { margin-top: 16rpx; display: flex; flex-wrap: wrap; gap: 10rpx 24rpx; }
.jc { font-size: 24rpx; color: #1f2d2f; }
.jc.green { color: #67c23a; }
.jc.orange { color: #e6a23c; }
.jc.muted-num { color: #8fa2a3; }
.sec-head { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 12rpx; }
.sec-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.empty { font-size: 25rpx; color: #a8abb2; padding: 16rpx 0; }
.bar-row { display: flex; align-items: center; gap: 16rpx; padding: 12rpx 0; }
.bar-label { width: 110rpx; font-size: 24rpx; color: #5f7375; flex-shrink: 0; }
.bar-track { flex: 1; height: 18rpx; background: #edf4f4; border-radius: 9rpx; overflow: hidden; }
.bar-fill { height: 18rpx; background: #0aa59c; border-radius: 9rpx; }
.bar-num { width: 70rpx; text-align: right; font-size: 24rpx; color: #1f2d2f; font-weight: 600; flex-shrink: 0; }
.job-row { display: flex; align-items: center; justify-content: space-between; padding: 20rpx 0; border-bottom: 1rpx solid #edf4f4; }
.job-row:last-child { border-bottom: none; }
.job-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 8rpx; }
.job-title-row { display: flex; align-items: center; gap: 12rpx; flex-wrap: wrap; }
.job-title { font-size: 28rpx; font-weight: 600; color: #1f2d2f; }
.job-status { font-size: 23rpx; flex-shrink: 0; }
.arrow { color: #a9b8b9; font-size: 30rpx; margin-left: 12rpx; }
.foot { text-align: center; padding: 28rpx 0 8rpx; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; display: flex; flex-direction: column; gap: 20rpx; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.stat-grid { display: flex; flex-wrap: wrap; }
.stat-item { width: 33.33%; display: flex; flex-direction: column; align-items: center; padding: 16rpx 0; }
.stat-num { font-size: 34rpx; font-weight: 700; color: #1f2d2f; }
.stat-num.green { color: #67c23a; }
.stat-label { margin-top: 6rpx; font-size: 22rpx; color: #8fa2a3; }
.sheet-foot { display: flex; }
.sheet-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 28rpx; border-radius: 14rpx; margin: 0; }
.sheet-btn.ghost { background: #f2f8f8; color: #5f7375; }
</style>
