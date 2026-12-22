<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后进行实名认证</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="Number(store.me?.realNameStatus) === 1" class="card done-card">
        <view class="done-badge">✓</view>
        <text class="done-title">已完成实名认证</text>
        <text class="muted small mt8">实名信息仅用于身份核验与账号安全，不会对外展示</text>
        <view class="info-row">
          <text class="muted">认证状态</text>
          <text class="ok-text">已实名</text>
        </view>
      </view>

      <template v-else>
        <view class="notice">
          <text class="notice-text">实名认证有助于提升账号可信度与招聘方信任。请填写与身份证一致的真实姓名和 18 位身份证号，提交后立即生效，同一身份证仅可绑定一个账号。</text>
        </view>

        <view class="card">
          <view class="sec-title">实名信息</view>
          <view class="field">
            <text class="field-label">真实姓名</text>
            <input v-model="form.realName" class="input" maxlength="32" placeholder="请输入真实姓名（2-32 位中文或字母）" />
          </view>
          <view class="field">
            <text class="field-label">身份证号</text>
            <input v-model="form.idCard" class="input" maxlength="18" placeholder="请输入 18 位身份证号" />
          </view>
          <text v-if="error" class="error">{{ error }}</text>
          <button type="primary" class="mt" :loading="loading" :disabled="loading" @click="submit">提交认证</button>
        </view>

        <view class="card tips-card">
          <view class="sec-title">温馨提示</view>
          <text class="tip-line">· 姓名须为 2-32 位中文或字母，可包含间隔号“·”</text>
          <text class="tip-line">· 身份证号末位可为数字或字母 X</text>
          <text class="tip-line">· 若提示身份证已绑定其他账号，请先联系客服处理</text>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { userApi } from '@/api/user'

const store = useUserStore()
const loading = ref(false)
const error = ref('')
const form = reactive({ realName: '', idCard: '' })

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function validate() {
  const realName = String(form.realName || '').trim()
  const idCard = String(form.idCard || '').trim()
  if (!/^[\u4e00-\u9fa5A-Za-z·]{2,32}$/.test(realName)) {
    return '姓名须为 2-32 位中文或字母'
  }
  if (!/^\d{17}[\dXx]$/.test(idCard)) {
    return '请输入正确的 18 位身份证号'
  }
  return ''
}

async function submit() {
  if (loading.value) return
  error.value = validate()
  if (error.value) {
    uni.showToast({ title: error.value, icon: 'none' })
    return
  }
  loading.value = true
  try {
    await userApi.submitRealName({ realName: form.realName.trim(), idCard: form.idCard.trim() })
    uni.showToast({ title: '实名认证成功', icon: 'success' })
    await store.fetchMe()
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

onShow(async () => {
  if (store.token && !store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
  }
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.mt8 { margin-top: 10rpx; }
.muted { color: #8fa2a3; font-size: 26rpx; }
.small { font-size: 24rpx; }
.notice { margin-top: 8rpx; background: #fdf6ec; border-radius: 12rpx; padding: 20rpx 22rpx; }
.notice-text { font-size: 24rpx; color: #b88230; line-height: 1.6; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 8rpx; }
.field { margin-top: 20rpx; display: flex; flex-direction: column; }
.field-label { font-size: 25rpx; color: #5f7375; margin-bottom: 10rpx; }
.input { background: #f2f8f8; border-radius: 12rpx; padding: 20rpx 22rpx; font-size: 28rpx; }
.error { display: block; margin-top: 16rpx; font-size: 24rpx; color: #f56c6c; }
.tips-card { margin-top: 20rpx; }
.tip-line { display: block; margin-top: 12rpx; font-size: 24rpx; color: #8fa2a3; line-height: 1.6; }
.done-card { display: flex; flex-direction: column; align-items: center; padding: 56rpx 32rpx; margin-top: 8rpx; }
.done-badge { width: 110rpx; height: 110rpx; border-radius: 50%; background: #f0f9eb; color: #67c23a; font-size: 56rpx; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.done-title { margin-top: 22rpx; font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.info-row { margin-top: 32rpx; width: 100%; display: flex; justify-content: space-between; padding-top: 24rpx; border-top: 1rpx solid #edf4f4; font-size: 27rpx; }
.ok-text { color: #67c23a; font-weight: 600; }
</style>
