<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后预览简历</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="loading && !data" class="card tip">加载中...</view>

      <template v-else-if="data">
        <view class="card hero">
          <view class="avatar">
            <image v-if="basic.avatar" :src="basic.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ (basic.name || '我')[0] }}</text>
          </view>
          <view class="hero-info">
            <view class="name-row">
              <text class="name">{{ basic.name || '未设置姓名' }}</text>
              <text class="status-tag">{{ jobStatusText(basic.jobStatus) }}</text>
            </view>
            <text class="meta">{{ metaText }}</text>
            <text class="meta">{{ resume.title || '我的简历' }} · 完整度 {{ Number(resume.completeness) || 0 }}%</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">求职意向</text>
          <view v-if="!intentions.length" class="empty">暂未填写求职意向</view>
          <view v-for="it in intentions" :key="it.id" class="intent-row">
            <view class="intent-main">
              <text class="intent-title">{{ it.cityName || cityLabel(it.cityCode) }} · {{ it.categoryName || it.categoryId }}</text>
              <text class="intent-sub">{{ it.salaryText || '面议' }} · {{ jobTypeText(it.jobType) }}</text>
            </view>
            <text v-if="Number(it.isDefault) === 1" class="default-tag">默认</text>
          </view>
        </view>

        <view v-if="basic.advantage" class="card">
          <text class="sec-title">个人优势</text>
          <text class="para">{{ basic.advantage }}</text>
        </view>

        <view v-if="basic.selfIntro" class="card">
          <text class="sec-title">自我介绍</text>
          <text class="para">{{ basic.selfIntro }}</text>
        </view>

        <view class="card">
          <text class="sec-title">工作经历</text>
          <view v-if="!works.length" class="empty">暂未填写工作经历</view>
          <view v-for="w in works" :key="w.id" class="exp-item">
            <view class="exp-head">
              <text class="exp-title">{{ w.companyName }}</text>
              <text class="exp-time">{{ w.startYm }} ~ {{ Number(w.isCurrent) === 1 ? '至今' : w.endYm || '' }}</text>
            </view>
            <text class="exp-sub">{{ w.positionTitle }}<text v-if="w.department"> · {{ w.department }}</text></text>
            <text v-if="w.description" class="para">{{ w.description }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">项目经历</text>
          <view v-if="!projects.length" class="empty">暂未填写项目经历</view>
          <view v-for="p in projects" :key="p.id" class="exp-item">
            <view class="exp-head">
              <text class="exp-title">{{ p.projectName }}</text>
              <text class="exp-time">{{ p.startYm }} ~ {{ p.endYm || '至今' }}</text>
            </view>
            <text v-if="p.roleName" class="exp-sub">{{ p.roleName }}</text>
            <text v-if="p.description" class="para">{{ p.description }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">教育经历</text>
          <view v-if="!educations.length" class="empty">暂未填写教育经历</view>
          <view v-for="e in educations" :key="e.id" class="exp-item">
            <view class="exp-head">
              <text class="exp-title">{{ e.school }}</text>
              <text class="exp-time">{{ e.startYm }} ~ {{ e.endYm || '至今' }}</text>
            </view>
            <text class="exp-sub">{{ e.degreeText || degreeLabel(e.degreeCode) }}<text v-if="e.major"> · {{ e.major }}</text></text>
            <text v-if="e.description" class="para">{{ e.description }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">技能标签</text>
          <view v-if="!skills.length" class="empty">暂未填写技能标签</view>
          <view v-else class="skill-chips">
            <text v-for="s in skills" :key="s.id" class="skill-chip">{{ s.skillName }} · {{ skillLevelText(s.level) }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">附件简历</text>
          <view v-if="!attachments.length" class="empty">暂未上传附件简历</view>
          <view v-for="a in attachments" :key="a.id" class="att-row">
            <text class="att-name">{{ a.fileName }}</text>
            <text v-if="Number(a.isDefault) === 1" class="default-tag">默认</text>
            <text class="muted small">{{ attachmentSizeText(a.fileSize) }}</text>
          </view>
        </view>

        <view class="save-bar">
          <button type="primary" class="save-btn" @click="goBack">返回编辑简历</button>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'
import {
  attachmentSizeText,
  cityLabel,
  degreeLabel,
  genderText,
  jobStatusText,
  jobTypeText,
  skillLevelText,
  workYearsText
} from '@/utils/resume'

const store = useUserStore()
const loading = ref(false)
const data = ref<any>(null)

const resume = computed(() => data.value?.resume || {})
const basic = computed(() => data.value?.basic || {})
const intentions = computed<any[]>(() => data.value?.intentions || [])
const educations = computed<any[]>(() => data.value?.educations || [])
const works = computed<any[]>(() => data.value?.works || [])
const projects = computed<any[]>(() => data.value?.projects || [])
const skills = computed<any[]>(() => data.value?.skills || [])
const attachments = computed<any[]>(() => data.value?.attachments || [])

const metaText = computed(() => {
  const b = basic.value
  return [
    genderText(b.gender),
    b.age ? `${b.age}岁` : '',
    workYearsText(b.workYearsCode),
    degreeLabel(b.highestDegreeCode),
    b.currentCityName || cityLabel(b.currentCityCode)
  ].filter(Boolean).join(' · ')
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goBack() {
  uni.navigateBack()
}

async function load() {
  if (!store.token) return
  loading.value = true
  try {
    data.value = await resumeApi.getMyResume()
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 170rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.hero { display: flex; align-items: center; }
.avatar { width: 112rpx; height: 112rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 44rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 112rpx; height: 112rpx; }
.hero-info { flex: 1; margin-left: 24rpx; min-width: 0; display: flex; flex-direction: column; }
.name-row { display: flex; align-items: center; gap: 14rpx; flex-wrap: wrap; }
.name { font-size: 34rpx; font-weight: 700; color: #1f2d2f; }
.status-tag { font-size: 21rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.meta { margin-top: 8rpx; font-size: 24rpx; color: #8fa2a3; }
.sec-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 14rpx; }
.empty { font-size: 25rpx; color: #a8abb2; padding: 8rpx 0; }
.para { display: block; margin-top: 10rpx; font-size: 26rpx; color: #5f7375; line-height: 1.7; white-space: pre-wrap; }
.intent-row { display: flex; justify-content: space-between; align-items: center; padding: 14rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.intent-row:last-child { border-bottom: none; }
.intent-main { display: flex; flex-direction: column; }
.intent-title { font-size: 27rpx; font-weight: 600; color: #1f2d2f; }
.intent-sub { margin-top: 6rpx; font-size: 24rpx; color: #8fa2a3; }
.default-tag { font-size: 21rpx; color: #67c23a; background: #f0f9eb; padding: 4rpx 14rpx; border-radius: 8rpx; flex-shrink: 0; margin-left: 12rpx; }
.exp-item { padding: 16rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.exp-item:last-child { border-bottom: none; }
.exp-head { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.exp-title { font-size: 28rpx; font-weight: 600; color: #1f2d2f; flex: 1; }
.exp-time { font-size: 23rpx; color: #8fa2a3; flex-shrink: 0; }
.exp-sub { display: block; margin-top: 8rpx; font-size: 25rpx; color: #0aa59c; }
.skill-chips { display: flex; flex-wrap: wrap; gap: 14rpx; }
.skill-chip { font-size: 24rpx; color: #0aa59c; background: #e8f8f7; padding: 8rpx 20rpx; border-radius: 24rpx; }
.att-row { display: flex; align-items: center; gap: 12rpx; padding: 12rpx 0; }
.att-name { font-size: 26rpx; color: #1f2d2f; flex: 1; word-break: break-all; }
.muted { color: #8fa2a3; }
.small { font-size: 23rpx; flex-shrink: 0; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); }
.save-btn { height: 84rpx; line-height: 84rpx; font-size: 30rpx; border-radius: 16rpx; }
</style>
