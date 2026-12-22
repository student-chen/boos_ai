<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后进入招聘者工作台</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后查看工作台</text>
    </view>

    <template v-else>
      <view v-if="loading && !overview" class="card tip">加载中...</view>

      <template v-else>
        <view class="hero">
          <view class="hero-top">
            <view class="hero-logo">
              <image v-if="company.logo" :src="company.logo" class="logo-img" mode="aspectFill" />
              <text v-else>{{ (company.shortName || company.name || '企')[0] }}</text>
            </view>
            <view class="hero-info">
              <text class="company-name">{{ company.name || '尚未绑定企业' }}</text>
              <view class="hero-meta">
                <text class="verify-tag" :style="{ color: verifyStatusColor(company.verifyStatus), borderColor: verifyStatusColor(company.verifyStatus) }">
                  {{ verifyStatusText(company.verifyStatus) }}
                </text>
                <text class="muted small">{{ recruiterText }}</text>
              </view>
            </view>
          </view>
          <view v-if="Number(company.verifyStatus) !== 2" class="verify-tip" @click="goCompanyProfile">
            <text class="small">{{ verifyTip }} · 点击前往认证 ›</text>
          </view>
        </view>

        <view v-if="loading && overview" class="card stats-card">
          <text class="muted small">刷新中...</text>
        </view>
        <view v-else class="stats-card card">
          <view class="stats-head">
            <text class="sec-title">招聘概览</text>
            <text class="muted small">在线职位 {{ quota.onlineCount || 0 }}/{{ quota.onlineLimit || 0 }} · 今日刷新剩 {{ quota.refreshRemaining ?? 0 }}/{{ quota.refreshDaily ?? 0 }}</text>
          </view>
          <view class="stat-grid">
            <view class="stat" @click="goJobs('')">
              <text class="stat-num">{{ overview.totalJobs ?? 0 }}</text>
              <text class="stat-label">全部职位</text>
            </view>
            <view class="stat" @click="goJobs('2')">
              <text class="stat-num green">{{ overview.onlineCount ?? 0 }}</text>
              <text class="stat-label">招聘中</text>
            </view>
            <view class="stat" @click="goJobs('1')">
              <text class="stat-num orange">{{ overview.pendingCount ?? 0 }}</text>
              <text class="stat-label">待审核</text>
            </view>
            <view class="stat" @click="goJobs('4')">
              <text class="stat-num muted-num">{{ overview.offlineCount ?? 0 }}</text>
              <text class="stat-label">已下线</text>
            </view>
            <view class="stat">
              <text class="stat-num">{{ overview.totalView ?? 0 }}</text>
              <text class="stat-label">累计浏览</text>
            </view>
            <view class="stat">
              <text class="stat-num">{{ overview.totalChat ?? 0 }}</text>
              <text class="stat-label">沟通数</text>
            </view>
            <view class="stat">
              <text class="stat-num blue">{{ overview.totalApply ?? 0 }}</text>
              <text class="stat-label">收到投递</text>
            </view>
            <view class="stat">
              <text class="stat-num">{{ overview.totalFavorite ?? 0 }}</text>
              <text class="stat-label">被收藏</text>
            </view>
          </view>
        </view>

        <view class="quick-grid">
          <view class="quick" @click="goJobs('')">
            <text class="quick-title">职位管理</text>
            <text class="quick-desc">发布 / 上下线 / 刷新</text>
          </view>
          <view class="quick" @click="goCandidates">
            <text class="quick-title">候选人</text>
            <text class="quick-desc">{{ pendingTotal > 0 ? pendingTotal + ' 份待处理投递' : '投递筛选与跟进' }}</text>
          </view>
          <view class="quick" @click="goInterviews">
            <text class="quick-title">面试管理</text>
            <text class="quick-desc">{{ pendingIvTotal > 0 ? pendingIvTotal + ' 场待确认面试' : '发起 / 改期 / 反馈' }}</text>
          </view>
          <view class="quick" @click="goJobCreate">
            <text class="quick-title">发布职位</text>
            <text class="quick-desc">新建并提交审核</text>
          </view>
          <view class="quick" @click="goTalent">
            <text class="quick-title">人才搜索</text>
            <text class="quick-desc">关键词 / 城市 / 高级筛选</text>
          </view>
          <view class="quick" @click="goTalentRecommend">
            <text class="quick-title">推荐人才</text>
            <text class="quick-desc">按在线职位智能匹配</text>
          </view>
          <view class="quick" @click="goRecruitFavorites">
            <text class="quick-title">候选人收藏</text>
            <text class="quick-desc">备注标签 · 重点跟进</text>
          </view>
          <view class="quick" @click="goTeam">
            <text class="quick-title">企业团队</text>
            <text class="quick-desc">成员 / 角色 / 管理员</text>
          </view>
          <view class="quick" @click="goAnalytics">
            <text class="quick-title">招聘数据</text>
            <text class="quick-desc">漏斗 · 职位转化</text>
          </view>
          <view class="quick" @click="goDevice">
            <text class="quick-title">推送设备</text>
            <text class="quick-desc">设备注册 / 解绑</text>
          </view>
          <view class="quick" @click="goCompanyProfile">
            <text class="quick-title">企业信息与认证</text>
            <text class="quick-desc">{{ verifyStatusText(company.verifyStatus) }} · 资料维护</text>
          </view>
          <view class="quick" @click="goRecruiterCard">
            <text class="quick-title">招聘者名片</text>
            <text class="quick-desc">姓名 / 头衔 / 邮箱</text>
          </view>
          <view class="quick" @click="goFeed">
            <text class="quick-title">意见反馈</text>
            <text class="quick-desc">问题与建议</text>
          </view>
        </view>

        <view class="card list-card">
          <view class="list-head">
            <text class="sec-title">待处理投递</text>
            <text class="more-link" @click="goCandidates">查看全部 ›</text>
          </view>
          <view v-if="!pendingApps.length" class="empty-row">
            <text class="muted small">暂无待处理的新投递</text>
          </view>
          <view v-for="a in pendingApps" :key="a.id" class="row" @click="openCandidate(a)">
            <view class="row-main">
              <view class="row-head">
                <text class="row-title">{{ a.candidate?.nickname || a.candidate?.name || '候选人' }}</text>
                <text class="row-sub">{{ a.job?.title || '职位' }}</text>
              </view>
              <text class="muted small">{{ a.candidate?.workYearsText || '' }}{{ a.candidate?.degreeText ? ' · ' + a.candidate.degreeText : '' }} · 投递于 {{ shortTime(a.appliedAt) }}</text>
            </view>
            <text class="arrow">›</text>
          </view>
        </view>

        <view class="card list-card">
          <view class="list-head">
            <text class="sec-title">待确认面试</text>
            <text class="more-link" @click="goInterviews">查看全部 ›</text>
          </view>
          <view v-if="!pendingIvs.length" class="empty-row">
            <text class="muted small">暂无待确认的面试安排</text>
          </view>
          <view v-for="iv in pendingIvs" :key="iv.id" class="row" @click="openInterview(iv)">
            <view class="row-main">
              <view class="row-head">
                <text class="row-title">{{ iv.candidate?.nickname || '候选人' }} · {{ iv.jobTitle || '面试' }}</text>
              </view>
              <text class="muted small">{{ shortTime(iv.startTime) }} · {{ iv.interviewTypeText || interviewTypeText(iv.interviewType) }} · 第 {{ iv.round }} 轮</text>
            </view>
            <text class="arrow">›</text>
          </view>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { recruiterJobApi } from '@/api/job'
import { recruiterApplicationApi } from '@/api/application'
import { shortTime, interviewTypeText } from '@/utils/progress'
import { verifyStatusColor, verifyStatusText } from '@/utils/recruiter'

const store = useUserStore()

const loading = ref(false)
const overview = ref<any>(null)
const quota = ref<any>({})
const pendingApps = ref<any[]>([])
const pendingIvs = ref<any[]>([])
const pendingTotal = ref(0)
const pendingIvTotal = ref(0)

const company = computed(() => store.me?.company || {})
const recruiterText = computed(() => {
  const r = store.me?.recruiter
  const parts = [r?.realName, r?.positionTitle].filter(Boolean)
  if (parts.length) return parts.join(' · ')
  return store.me?.nickname || ''
})
const verifyTip = computed(() => {
  switch (Number(company.value.verifyStatus)) {
    case 0: return '企业尚未提交认证，认证后可获得更多曝光'
    case 1: return '企业认证审核中，请耐心等待'
    case 3: return company.value.verifyRemark ? `认证被驳回：${company.value.verifyRemark}` : '企业认证被驳回，请修改资料后重新提交'
    default: return ''
  }
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goJobs(status: string) {
  uni.navigateTo({ url: `/pages/recruiter/jobs/index${status ? '?status=' + status : ''}` })
}
function goJobCreate() {
  uni.navigateTo({ url: '/pages/recruiter/jobs/edit' })
}
function goCandidates() {
  uni.navigateTo({ url: '/pages/recruiter/candidates/index' })
}
function goInterviews() {
  uni.navigateTo({ url: '/pages/recruiter/interviews/index' })
}
function openCandidate(a: any) {
  uni.navigateTo({ url: `/pages/recruiter/candidates/detail?id=${a.applicationId || a.id}` })
}
function openInterview(iv: any) {
  uni.navigateTo({ url: `/pages/recruiter/interviews/detail?id=${iv.interviewId || iv.id}` })
}
function goTalent() {
  uni.navigateTo({ url: '/pages/recruiter/talent/index' })
}
function goTalentRecommend() {
  uni.navigateTo({ url: '/pages/recruiter/talent/index?tab=recommend' })
}
function goRecruitFavorites() {
  uni.navigateTo({ url: '/pages/recruiter/favorites/index' })
}
function goTeam() {
  uni.navigateTo({ url: '/pages/recruiter/team/index' })
}
function goAnalytics() {
  uni.navigateTo({ url: '/pages/recruiter/analytics/index' })
}
function goDevice() {
  uni.navigateTo({ url: '/pages/notification/device' })
}
function goCompanyProfile() {
  uni.navigateTo({ url: '/pages/recruiter/company/index' })
}
function goRecruiterCard() {
  uni.navigateTo({ url: '/pages/recruiter/settings' })
}
function goFeed() {
  uni.navigateTo({ url: '/pages/account/feedback' })
}

async function load() {
  if (!store.token) return
  loading.value = true
  try {
    if (!store.me) {
      try {
        await store.fetchMe()
      } catch {
        /* ignore */
      }
    }
    if (!store.isRecruiter) return
    const [ov, qu, appRes, ivRes] = await Promise.all([
      recruiterJobApi.overview().catch(() => null),
      recruiterJobApi.quota().catch(() => null),
      recruiterApplicationApi.applications({ status: 0, pageNum: 1, pageSize: 3 }).catch(() => null),
      recruiterApplicationApi.interviews({ status: 0, pageNum: 1, pageSize: 3 }).catch(() => null)
    ])
    if (ov) overview.value = ov
    if (qu) quota.value = qu || {}
    pendingApps.value = appRes?.list || []
    pendingTotal.value = Number(appRes?.total) || 0
    pendingIvs.value = ivRes?.list || []
    pendingIvTotal.value = Number(ivRes?.total) || 0
  } finally {
    loading.value = false
  }
}

onShow(() => {
  load()
})

onPullDownRefresh(async () => {
  await load()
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
.hero { background: #0aa59c; color: #fff; border-radius: 16rpx; padding: 32rpx; margin-top: 24rpx; }
.hero-top { display: flex; align-items: center; }
.hero-logo { width: 96rpx; height: 96rpx; border-radius: 20rpx; background: rgba(255, 255, 255, 0.22); display: flex; align-items: center; justify-content: center; font-size: 40rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.logo-img { width: 96rpx; height: 96rpx; }
.hero-info { margin-left: 22rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.company-name { font-size: 34rpx; font-weight: 700; }
.hero-meta { margin-top: 12rpx; display: flex; align-items: center; gap: 14rpx; flex-wrap: wrap; }
.verify-tag { font-size: 21rpx; background: #fff; padding: 2rpx 14rpx; border-radius: 8rpx; border: 1rpx solid #fff; }
.hero .muted { color: rgba(255, 255, 255, 0.85); }
.verify-tip { margin-top: 18rpx; background: rgba(255, 255, 255, 0.18); border-radius: 10rpx; padding: 14rpx 18rpx; color: #fff; }
.stats-card { margin-top: 20rpx; }
.stats-head { display: flex; justify-content: space-between; align-items: baseline; flex-wrap: wrap; gap: 10rpx; }
.sec-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.stat-grid { margin-top: 20rpx; display: flex; flex-wrap: wrap; }
.stat { width: 25%; box-sizing: border-box; padding: 14rpx 4rpx; display: flex; flex-direction: column; align-items: center; }
.stat-num { font-size: 36rpx; font-weight: 700; color: #1f2d2f; }
.stat-num.green { color: #67c23a; }
.stat-num.orange { color: #e6a23c; }
.stat-num.blue { color: #0aa59c; }
.stat-num.muted-num { color: #8fa2a3; }
.stat-label { margin-top: 6rpx; font-size: 22rpx; color: #8fa2a3; }
.quick-grid { margin-top: 20rpx; display: flex; flex-wrap: wrap; justify-content: space-between; }
.quick { width: 49%; box-sizing: border-box; background: #fff; border-radius: 16rpx; padding: 26rpx 24rpx; margin-bottom: 16rpx; display: flex; flex-direction: column; }
.quick-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.quick-desc { margin-top: 10rpx; font-size: 22rpx; color: #8fa2a3; }
.list-card { margin-top: 8rpx; }
.list-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8rpx; }
.more-link { font-size: 24rpx; color: #0aa59c; }
.empty-row { padding: 24rpx 0 8rpx; }
.row { display: flex; align-items: center; justify-content: space-between; padding: 20rpx 0; border-bottom: 1rpx solid #edf4f4; }
.row:last-child { border-bottom: none; }
.row-main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.row-head { display: flex; align-items: center; gap: 12rpx; flex-wrap: wrap; }
.row-title { font-size: 28rpx; font-weight: 600; color: #1f2d2f; }
.row-sub { font-size: 23rpx; color: #0aa59c; }
.arrow { color: #a9b8b9; font-size: 30rpx; margin-left: 12rpx; }
</style>
