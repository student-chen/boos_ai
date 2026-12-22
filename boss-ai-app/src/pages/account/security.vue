<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理账号安全</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="card">
        <view class="sec-title">账号与安全</view>
        <view class="row">
          <text class="row-label">登录手机号</text>
          <text class="muted">{{ store.me?.phone || '-' }}</text>
        </view>
        <view class="row">
          <text class="row-label">实名认证</text>
          <view class="row-right">
            <text v-if="Number(store.me?.realNameStatus) === 1" class="tag ok">已实名认证</text>
            <template v-else>
              <text class="tag">未实名</text>
              <text class="act" @click="goRealName">去实名 ›</text>
            </template>
          </view>
        </view>
      </view>

      <view class="card">
        <view class="sec-title">修改登录密码</view>
        <input v-model="pwd.oldPassword" class="input" password maxlength="32" placeholder="请输入原密码" />
        <input v-model="pwd.newPassword" class="input" password maxlength="32" placeholder="新密码：8-20 位，需含字母和数字" />
        <input v-model="pwd.confirm" class="input" password maxlength="32" placeholder="请再次输入新密码" />
        <button type="primary" :loading="pwdLoading" @click="submitPwd">确认修改</button>
      </view>

      <view class="card">
        <view class="sec-title">注销账号</view>
        <template v-if="canceling">
          <view class="warn-box">
            <text class="warn-text">注销申请已提交，将于 {{ store.me?.cancelEffectiveAt || '' }} 正式生效（7 天冷静期）。</text>
            <text class="warn-sub">冷静期内可撤销申请；生效后账号将无法登录，请谨慎操作。</text>
          </view>
          <button type="primary" plain :loading="cancelLoading" class="mt" @click="onRevokeCancel">撤销注销申请</button>
        </template>
        <template v-else>
          <text class="muted small">提交注销申请后有 7 天冷静期，可随时撤销；冷静期结束后账号将被注销且无法登录。</text>
          <button type="warn" plain :loading="cancelLoading" class="mt" @click="onApplyCancel">申请注销账号</button>
        </template>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { authApi } from '@/api/auth'
import { userApi } from '@/api/user'

const store = useUserStore()
const pwdLoading = ref(false)
const cancelLoading = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const canceling = computed(() => !!(store.me && store.me.cancelApplyAt && store.me.cancelEffectiveAt))

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goRealName() {
  uni.navigateTo({ url: '/pages/account/realname' })
}

async function loadMe() {
  if (!store.token) return
  try {
    await store.fetchMe()
  } catch {
    /* ignore */
  }
}

async function submitPwd() {
  if (pwdLoading.value) return
  if (!pwd.oldPassword) {
    uni.showToast({ title: '请输入原密码', icon: 'none' })
    return
  }
  const np = String(pwd.newPassword || '')
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,20}$/.test(np)) {
    uni.showToast({ title: '新密码需为 8-20 位，且同时包含字母和数字', icon: 'none' })
    return
  }
  if (np !== pwd.confirm) {
    uni.showToast({ title: '两次输入的新密码不一致', icon: 'none' })
    return
  }
  pwdLoading.value = true
  try {
    await authApi.changePassword({ oldPassword: pwd.oldPassword, newPassword: np })
    pwd.oldPassword = ''
    pwd.newPassword = ''
    pwd.confirm = ''
    uni.showToast({ title: '密码修改成功', icon: 'success' })
  } catch {
    /* 已 toast */
  } finally {
    pwdLoading.value = false
  }
}

function onApplyCancel() {
  uni.showModal({
    title: '申请注销账号',
    content: '申请注销后进入 7 天冷静期，期间可撤销；冷静期结束后账号将无法登录。确认提交注销申请？',
    confirmText: '确认申请',
    confirmColor: '#e6a23c',
    success: async (res: any) => {
      if (!res.confirm) return
      if (cancelLoading.value) return
      cancelLoading.value = true
      try {
        await userApi.applyCancel()
        uni.showToast({ title: '注销申请已提交，7 天内可撤销', icon: 'none' })
        await store.fetchMe()
      } catch {
        /* 已 toast */
      } finally {
        cancelLoading.value = false
      }
    }
  })
}

async function onRevokeCancel() {
  if (cancelLoading.value) return
  cancelLoading.value = true
  try {
    await userApi.revokeCancel()
    uni.showToast({ title: '已撤销注销申请', icon: 'success' })
    await store.fetchMe()
  } catch {
    /* 已 toast */
  } finally {
    cancelLoading.value = false
  }
}

onShow(() => {
  loadMe()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 24rpx; }
.muted { color: #8fa2a3; font-size: 26rpx; }
.small { font-size: 24rpx; line-height: 1.6; display: block; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 12rpx; }
.row { display: flex; justify-content: space-between; align-items: center; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; }
.row:last-child { border-bottom: none; }
.row-label { font-size: 28rpx; color: #1f2d2f; }
.row-right { display: flex; align-items: center; gap: 14rpx; }
.tag { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 8rpx; background: #f4f4f5; color: #8fa2a3; }
.tag.ok { background: #f0f9eb; color: #67c23a; }
.act { font-size: 26rpx; color: #0aa59c; }
.input { background: #f2f8f8; border-radius: 12rpx; padding: 20rpx 22rpx; margin-top: 18rpx; font-size: 27rpx; }
.warn-box { background: #fdf6ec; border-radius: 12rpx; padding: 20rpx 22rpx; display: flex; flex-direction: column; }
.warn-text { font-size: 26rpx; color: #b88230; line-height: 1.6; }
.warn-sub { margin-top: 8rpx; font-size: 23rpx; color: #b88230; opacity: 0.85; line-height: 1.6; }
</style>
