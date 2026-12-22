<template>
  <view class="page">
    <view class="card brand">
      <view class="logo">
        <text class="logo-text">BOSS</text>
      </view>
      <text class="app-name">BOSS AI 直聘</text>
      <text class="app-ver">当前版本 v{{ currentVersion }}</text>
      <text class="app-slogan">让招聘与求职更高效、更可信</text>
    </view>

    <view class="list">
      <view class="item" @click="goDoc('agreement')"><text>用户服务协议</text><text class="arrow">›</text></view>
      <view class="item" @click="goDoc('privacy')"><text>隐私政策</text><text class="arrow">›</text></view>
      <view class="item" @click="goHelp"><text>帮助中心</text><text class="arrow">›</text></view>
      <view class="item" @click="goFeedback"><text>意见反馈</text><text class="arrow">›</text></view>
      <view class="item" @click="goArticles"><text>职场资讯</text><text class="arrow">›</text></view>
    </view>

    <view class="card">
      <view class="sec-title">检查更新</view>
      <text class="muted small">当前版本 v{{ currentVersion }}（{{ platformText }}）</text>
      <button type="primary" plain size="mini" class="mt" :loading="checking" @click="checkUpdate">检查最新版本</button>
      <view v-if="updateMsg" class="update-box">
        <text class="update-text">{{ updateMsg }}</text>
        <template v-if="latest && latest.downloadUrl">
          <text class="muted small mt8">下载地址：{{ latest.downloadUrl }}</text>
          <button size="mini" type="primary" class="mt8" @click="copyUrl">复制下载地址</button>
        </template>
      </view>
    </view>

    <view class="card">
      <view class="sec-title">关于我们</view>
      <text class="muted small block">BOSS AI 直聘是一款面向求职者与招聘者的智能招聘平台，提供职位搜索与推荐、在线简历、即时沟通、简历投递、面试管理、企业认证与团队协作等服务。</text>
      <view class="contact-row"><text class="muted small">客服邮箱</text><text class="small">support@boss-ai.local</text></view>
      <view class="contact-row"><text class="muted small">服务时间</text><text class="small">工作日 9:00 - 18:00</text></view>
    </view>

    <view class="footer">
      <text class="footer-text">© 2026 BOSS AI 直聘 · 保留所有权利</text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { contentApi } from '@/api/content'

const currentVersion = ref('1.0.0')
const currentCode = 1
const checking = ref(false)
const updateMsg = ref('')
const latest = ref<any>(null)
const platform = ref('android')

const platformText = ref('Android')

function initPlatform() {
  try {
    const info = (uni as any).getSystemInfoSync ? (uni as any).getSystemInfoSync() : {}
    const sys = String(info.platform || '').toLowerCase()
    if (sys === 'ios') {
      platform.value = 'ios'
      platformText.value = 'iOS'
    } else if (sys === 'android') {
      platform.value = 'android'
      platformText.value = 'Android'
    } else {
      platform.value = 'android'
      platformText.value = 'Android / H5'
    }
  } catch {
    /* ignore */
  }
}

async function checkUpdate() {
  if (checking.value) return
  checking.value = true
  updateMsg.value = ''
  latest.value = null
  try {
    const res = await contentApi.latestVersion({ platform: platform.value, versionCode: currentCode })
    if (!res || (!res.versionName && !res.latestVersionCode)) {
      updateMsg.value = '已是最新版本'
      return
    }
    if (res.hasUpdate === false) {
      updateMsg.value = `已是最新版本（最新版本号 ${res.latestVersionCode}）`
      return
    }
    latest.value = res
    const parts = [`发现新版本 v${res.versionName || ''}`]
    if (res.versionCode) parts.push(`版本号 ${res.versionCode}`)
    if (Number(res.forceUpdate) === 1) parts.push('强制更新')
    updateMsg.value = parts.join(' · ')
  } catch {
    /* 已 toast */
  } finally {
    checking.value = false
  }
}

function copyUrl() {
  const url = latest.value?.downloadUrl
  if (!url) return
  uni.setClipboardData({
    data: String(url),
    success: () => uni.showToast({ title: '已复制下载地址', icon: 'none' })
  })
}

function goDoc(type: string) {
  uni.navigateTo({ url: `/pages/account/doc?type=${type}` })
}
function goHelp() {
  uni.navigateTo({ url: '/pages/content/help' })
}
function goFeedback() {
  uni.navigateTo({ url: '/pages/account/feedback' })
}
function goArticles() {
  uni.navigateTo({ url: '/pages/content/articles' })
}

onShow(() => {
  initPlatform()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.brand { display: flex; flex-direction: column; align-items: center; padding: 48rpx 28rpx; }
.logo { width: 120rpx; height: 120rpx; border-radius: 28rpx; background: #0aa59c; display: flex; align-items: center; justify-content: center; }
.logo-text { color: #fff; font-size: 30rpx; font-weight: 700; letter-spacing: 1rpx; }
.app-name { margin-top: 20rpx; font-size: 34rpx; font-weight: 700; color: #1f2d2f; }
.app-ver { margin-top: 8rpx; font-size: 24rpx; color: #8fa2a3; }
.app-slogan { margin-top: 14rpx; font-size: 24rpx; color: #5f7375; }
.list { margin-top: 20rpx; background: #fff; border-radius: 16rpx; padding: 0 28rpx; }
.item { display: flex; justify-content: space-between; align-items: center; padding: 28rpx 0; border-bottom: 1rpx solid #edf4f4; font-size: 28rpx; color: #1f2d2f; }
.item:last-child { border-bottom: none; }
.arrow { color: #a9b8b9; font-size: 34rpx; line-height: 1; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 4rpx; }
.muted { color: #8fa2a3; }
.small { font-size: 24rpx; line-height: 1.7; }
.block { display: block; margin-top: 12rpx; }
.mt { margin-top: 22rpx; }
.mt8 { margin-top: 12rpx; }
.update-box { margin-top: 20rpx; background: #f2f8f8; border-radius: 12rpx; padding: 18rpx 20rpx; display: flex; flex-direction: column; }
.update-text { font-size: 26rpx; color: #1f2d2f; line-height: 1.6; }
.contact-row { margin-top: 18rpx; display: flex; justify-content: space-between; align-items: center; padding-top: 18rpx; border-top: 1rpx solid #edf4f4; }
.footer { margin-top: 36rpx; text-align: center; }
.footer-text { font-size: 22rpx; color: #a9b8b9; }
</style>
