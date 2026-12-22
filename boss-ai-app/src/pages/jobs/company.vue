<template>
  <view class="page">
    <view v-if="loading && !company" class="card tip">加载中...</view>
    <view v-else-if="!company" class="card tip">
      <text class="tip-title">企业不存在或已下线</text>
      <button size="mini" class="mt" @click="goBack">返回</button>
    </view>

    <template v-else>
      <view class="hero">
        <view class="hero-top">
          <view class="logo">
            <image v-if="company.logo" :src="company.logo" class="logo-img" mode="aspectFill" />
            <text v-else>{{ (company.shortName || company.name || '企')[0] }}</text>
          </view>
          <view class="hero-info">
            <text class="c-name">{{ company.name }}</text>
            <view class="hero-meta">
              <text v-if="company.shortName" class="c-short">{{ company.shortName }}</text>
              <text class="verify-tag" :style="{ color: verifyStatusColor(company.verifyStatus), borderColor: verifyStatusColor(company.verifyStatus) }">{{ verifyStatusText(company.verifyStatus) }}</text>
            </view>
          </view>
        </view>
        <view class="chips">
          <text v-if="industryName(company.industryCode)" class="chip">{{ industryName(company.industryCode) }}</text>
          <text v-if="scaleName(company.scaleCode)" class="chip">{{ scaleName(company.scaleCode) }}</text>
          <text v-if="stageName(company.stageCode)" class="chip">{{ stageName(company.stageCode) }}</text>
          <text v-if="cityName(company.cityCode)" class="chip">{{ cityName(company.cityCode) }}</text>
        </view>
      </view>

      <view class="card">
        <view class="sec-title">公司简介</view>
        <text class="intro">{{ company.intro || '暂无简介' }}</text>
        <view v-if="company.address" class="addr-row">
          <text class="muted small">公司地址：{{ company.address }}</text>
        </view>
      </view>

      <view v-if="company.benefits && company.benefits.length" class="card">
        <view class="sec-title">福利待遇</view>
        <view class="tags">
          <text v-for="b in company.benefits" :key="b" class="tag">{{ b }}</text>
        </view>
      </view>

      <view v-if="company.photoUrls && company.photoUrls.length" class="card">
        <view class="sec-title">公司相册</view>
        <scroll-view scroll-x class="photos" :show-scrollbar="false">
          <view class="photos-inner">
            <image v-for="(p, i) in company.photoUrls" :key="i" :src="p" class="photo" mode="aspectFill" @click="previewPhoto(i)" />
          </view>
        </scroll-view>
      </view>

      <view class="job-head">
        <text class="sec-title">在招职位（{{ total }}）</text>
      </view>

      <view v-if="jobsLoading && !jobs.length" class="card tip">加载中...</view>
      <view v-else-if="!jobs.length" class="card tip">
        <text class="tip-title">暂无在招职位</text>
        <text class="muted small mt8">关注该企业，稍后再来看看</text>
      </view>

      <view v-for="j in jobs" :key="j.id" class="job-card" @click="goJob(j.id)">
        <view class="job-row1">
          <text class="job-title">{{ j.title }}</text>
          <text class="job-salary">{{ salaryText(j) }}</text>
        </view>
        <view class="job-meta">
          <text v-if="cityName(j.cityCode)">{{ cityName(j.cityCode) }}</text>
          <text>{{ expText(j.experienceCode) }}</text>
          <text>{{ degreeText(j.degreeCode) }}</text>
          <text v-if="j.businessArea">{{ j.businessArea }}</text>
        </view>
        <view v-if="j.benefits && j.benefits.length" class="tags mt12">
          <text v-for="b in j.benefits" :key="b" class="tag small-tag">{{ b }}</text>
        </view>
      </view>

      <view v-if="jobs.length && hasMore" class="more-wrap">
        <button size="mini" :loading="loadingMore" :disabled="loadingMore" @click="loadMore">加载更多职位</button>
      </view>
      <view v-else-if="jobs.length" class="more-end">没有更多职位了</view>

      <view class="report-row">
        <text class="report-link" @click="goReport">举报该企业信息不实 ›</text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad, onPullDownRefresh } from '@dcloudio/uni-app'
import { jobApi, salaryText, expText, degreeText, cityName } from '@/api/job'
import { industryName, scaleName, stageName } from '@/utils/content'
import { verifyStatusColor, verifyStatusText } from '@/utils/recruiter'

const companyId = ref('')
const company = ref<any>(null)
const loading = ref(false)
const jobs = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const jobsLoading = ref(false)
const loadingMore = ref(false)

async function loadCompany() {
  if (!companyId.value) return
  loading.value = true
  try {
    company.value = await jobApi.companyDetail(companyId.value)
  } catch {
    company.value = null
  } finally {
    loading.value = false
  }
}

async function fetchJobs(page: number) {
  const res = await jobApi.companyJobs(companyId.value, { pageNum: page, pageSize })
  const rows = res?.list || []
  total.value = Number(res?.total) || 0
  return rows
}

async function loadJobs(reset = true) {
  if (!companyId.value) return
  jobsLoading.value = true
  if (reset) pageNum.value = 1
  try {
    const rows = await fetchJobs(pageNum.value)
    jobs.value = pageNum.value === 1 ? rows : jobs.value.concat(rows)
    hasMore.value = jobs.value.length < total.value
  } catch {
    if (pageNum.value === 1) {
      jobs.value = []
      total.value = 0
      hasMore.value = false
    }
  } finally {
    jobsLoading.value = false
  }
}

async function loadMore() {
  if (loadingMore.value || !hasMore.value) return
  loadingMore.value = true
  try {
    pageNum.value += 1
    const rows = await fetchJobs(pageNum.value)
    jobs.value = jobs.value.concat(rows)
    hasMore.value = jobs.value.length < total.value
  } catch {
    pageNum.value = Math.max(1, pageNum.value - 1)
  } finally {
    loadingMore.value = false
  }
}

function previewPhoto(i: number) {
  uni.previewImage({ urls: company.value?.photoUrls || [], current: i })
}
function goJob(id: any) {
  uni.navigateTo({ url: `/pages/jobs/detail?id=${id}` })
}
function goReport() {
  const name = company.value?.name || ''
  uni.navigateTo({ url: `/pages/content/report?targetType=2&targetId=${companyId.value}&title=${encodeURIComponent(name)}` })
}
function goBack() {
  const pages = getCurrentPages()
  if (pages && pages.length > 1) uni.navigateBack()
  else uni.switchTab({ url: '/pages/index/index' })
}

onLoad((options: any) => {
  companyId.value = String(options?.id || '')
  if (companyId.value) {
    loadCompany()
    loadJobs(true)
  }
})

onPullDownRefresh(async () => {
  await Promise.all([loadCompany(), loadJobs(true)])
  uni.stopPullDownRefresh()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 56rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 26rpx; }
.mt8 { margin-top: 10rpx; }
.mt12 { margin-top: 12rpx; }
.muted { color: #8fa2a3; }
.small { font-size: 24rpx; line-height: 1.6; }
.hero { background: #0aa59c; color: #fff; border-radius: 16rpx; padding: 32rpx; }
.hero-top { display: flex; align-items: center; }
.logo { width: 104rpx; height: 104rpx; border-radius: 20rpx; background: rgba(255, 255, 255, 0.22); display: flex; align-items: center; justify-content: center; font-size: 42rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.logo-img { width: 104rpx; height: 104rpx; }
.hero-info { margin-left: 22rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.c-name { font-size: 36rpx; font-weight: 700; }
.hero-meta { margin-top: 10rpx; display: flex; align-items: center; gap: 14rpx; flex-wrap: wrap; }
.c-short { font-size: 23rpx; color: rgba(255, 255, 255, 0.88); }
.verify-tag { font-size: 21rpx; background: #fff; padding: 2rpx 14rpx; border-radius: 8rpx; border: 1rpx solid #fff; }
.chips { margin-top: 22rpx; display: flex; flex-wrap: wrap; gap: 12rpx; }
.chip { font-size: 23rpx; background: rgba(255, 255, 255, 0.2); color: #fff; padding: 6rpx 18rpx; border-radius: 24rpx; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.intro { display: block; margin-top: 14rpx; font-size: 27rpx; color: #5f7375; line-height: 1.7; white-space: pre-wrap; }
.addr-row { margin-top: 16rpx; padding-top: 16rpx; border-top: 1rpx solid #edf4f4; }
.tags { margin-top: 14rpx; display: flex; flex-wrap: wrap; gap: 12rpx; }
.tag { font-size: 24rpx; color: #0aa59c; background: #e8f8f7; padding: 6rpx 18rpx; border-radius: 8rpx; }
.small-tag { font-size: 22rpx; padding: 4rpx 14rpx; }
.photos { margin-top: 16rpx; white-space: nowrap; }
.photos-inner { display: inline-flex; gap: 14rpx; }
.photo { width: 260rpx; height: 180rpx; border-radius: 12rpx; background: #f2f8f8; flex-shrink: 0; }
.job-head { margin-top: 32rpx; display: flex; justify-content: space-between; align-items: baseline; }
.job-card { margin-top: 18rpx; background: #fff; border-radius: 16rpx; padding: 26rpx 28rpx; }
.job-row1 { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.job-title { flex: 1; font-size: 31rpx; font-weight: 600; color: #1f2d2f; }
.job-salary { font-size: 29rpx; color: #f56c6c; font-weight: 700; flex-shrink: 0; }
.job-meta { margin-top: 14rpx; display: flex; flex-wrap: wrap; gap: 16rpx; font-size: 25rpx; color: #5f7375; }
.more-wrap { margin-top: 28rpx; display: flex; justify-content: center; }
.more-end { margin-top: 28rpx; text-align: center; font-size: 23rpx; color: #a9b8b9; }
.report-row { margin-top: 32rpx; text-align: center; }
.report-link { font-size: 24rpx; color: #8fa2a3; }
</style>
