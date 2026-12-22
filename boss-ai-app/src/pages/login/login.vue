<template>
  <view class="login-page">
    <view class="hero">
      <view class="hero-glow glow-a"></view>
      <view class="hero-glow glow-b"></view>
      <view class="hero-top">
        <view class="brand-logo"><text class="logo-letter">B</text></view>
        <view class="brand-text">
          <text class="brand-name">BOSS AI 直聘</text>
          <text class="brand-slogan">智能招聘 · 直聊机会</text>
        </view>
      </view>
      <view class="hero-main">
        <view class="hero-badge">
          <view class="badge-dot"></view>
          <text>AI 智能招聘平台</text>
        </view>
        <text class="hero-title">好工作，直接聊</text>
        <text class="hero-desc">智能匹配心仪职位，和招聘者实时沟通</text>
      </view>
      <view class="hero-chips">
        <text class="hero-chip">智能推荐</text>
        <text class="hero-chip">直聊 HR</text>
        <text class="hero-chip">进度追踪</text>
      </view>
    </view>

    <view class="form-card">
      <view class="mode-tabs">
        <view
          v-for="t in tabs"
          :key="t.key"
          :class="['mode-tab', mode === t.key ? 'active' : '']"
          @click="mode = t.key"
        >
          <text>{{ t.label }}</text>
          <view v-if="mode === t.key" class="tab-line"></view>
        </view>
      </view>

      <view class="form">
        <view class="field">
          <view class="field-label"><text>手机号</text></view>
          <view class="input-box">
            <text class="input-prefix">+86</text>
            <input v-model="form.phone" class="input" type="number" maxlength="11" placeholder="请输入手机号" />
          </view>
        </view>

        <view v-if="mode !== 'password'" class="field">
          <view class="field-label"><text>验证码</text></view>
          <view class="code-row">
            <view class="input-box code-box">
              <input v-model="form.code" class="input" type="number" maxlength="6" placeholder="6 位验证码" />
            </view>
            <button
              :class="['code-btn', countdown > 0 ? 'is-disabled' : '']"
              size="mini"
              :disabled="countdown > 0"
              @click="onSendSms"
            >
              {{ countdown > 0 ? countdown + 's' : '获取验证码' }}
            </button>
          </view>
        </view>

        <view v-if="mode === 'password' || mode === 'register'" class="field">
          <view class="field-label"><text>密码</text></view>
          <view class="input-box">
            <input
              v-model="form.password"
              class="input"
              :password="!showPwd"
              placeholder="8-20 位，含字母和数字"
            />
            <text class="input-action" @click="showPwd = !showPwd">{{ showPwd ? '隐藏' : '显示' }}</text>
          </view>
        </view>

        <view v-if="mode === 'register'" class="field">
          <view class="field-label">
            <text>昵称</text>
            <text class="optional">选填</text>
          </view>
          <view class="input-box">
            <input v-model="form.nickname" class="input" maxlength="32" placeholder="怎么称呼你" />
          </view>
        </view>

        <view v-if="mode === 'register'" class="role-section">
          <view class="field-label"><text>我的身份</text></view>
          <view class="role-row">
            <view
              :class="['role', form.roleIntent === 'seeker' ? 'role-active' : '']"
              @click="form.roleIntent = 'seeker'"
            >
              <view class="role-badge">求</view>
              <view class="role-info">
                <text class="role-title">我是求职者</text>
                <text class="role-sub">找好工作，直接聊 HR</text>
              </view>
              <view class="role-check"><text v-if="form.roleIntent === 'seeker'" class="role-tick">✓</text></view>
            </view>
            <view
              :class="['role', form.roleIntent === 'recruiter' ? 'role-active' : '']"
              @click="form.roleIntent = 'recruiter'"
            >
              <view class="role-badge recruit">招</view>
              <view class="role-info">
                <text class="role-title">我是招聘者</text>
                <text class="role-sub">发职位，高效招人才</text>
              </view>
              <view class="role-check"><text v-if="form.roleIntent === 'recruiter'" class="role-tick">✓</text></view>
            </view>
          </view>
        </view>

        <text v-if="mockCode" class="mock">本地 Mock 验证码：{{ mockCode }}</text>

        <view class="agree-row">
          <view class="agree-check" @click="agreed = !agreed">
            <view :class="['checkbox', agreed ? 'checked' : '']"><text v-if="agreed" class="check-mark">✓</text></view>
            <text class="agree-text">我已阅读并同意</text>
          </view>
          <text class="agree-link" @click="goDoc('agreement')">《用户服务协议》</text>
          <text class="agree-text">和</text>
          <text class="agree-link" @click="goDoc('privacy')">《隐私政策》</text>
        </view>

        <button type="primary" class="submit" :loading="loading" @click="onSubmit">{{ submitText }}</button>
        <text class="safe-tip">安全招聘 · 真实职位 · 隐私保护</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useUserStore } from '@/stores/user'
import { authApi } from '@/api/auth'

const store = useUserStore()
const tabs = [
  { key: 'password', label: '密码登录' },
  { key: 'sms', label: '验证码登录' },
  { key: 'register', label: '注册' }
] as const
const mode = ref<'password' | 'sms' | 'register'>('sms')
const loading = ref(false)
const countdown = ref(0)
const mockCode = ref('')
const agreed = ref(false)
const showPwd = ref(false)
let timer: any = null

const form = reactive({ phone: '', code: '', password: '', nickname: '', roleIntent: 'seeker' })
const submitText = computed(() => (mode.value === 'register' ? '注册并登录' : '立即登录'))
const phoneRe = /^1[3-9]\d{9}$/

async function onSendSms() {
  if (!phoneRe.test(form.phone)) {
    await uni.showToast({title: '请输入正确的手机号', icon: 'none'})
    return
  }
  try {
    const res = await authApi.sendSms({ phone: form.phone, scene: mode.value === 'register' ? 'register' : 'login' })
    mockCode.value = res.mockCode ? (res.mockCode === '888888' ? '888888（万能验证码）' : res.mockCode) : ''
    countdown.value = 60
    timer && clearInterval(timer)
    timer = setInterval(() => {
      countdown.value--
      if (countdown.value <= 0) clearInterval(timer)
    }, 1000)
    await uni.showToast({title: '验证码已发送', icon: 'none'})
  } catch {
    /* 已 toast */
  }
}

function goDoc(type: string) {
  uni.navigateTo({ url: `/pages/account/doc?type=${type}` })
}

async function onSubmit() {
  if (!phoneRe.test(form.phone)) {
    uni.showToast({ title: '请输入正确的手机号', icon: 'none' })
    return
  }
  if (!agreed.value) {
    uni.showToast({ title: '请先阅读并勾选同意《用户服务协议》和《隐私政策》', icon: 'none' })
    return
  }
  loading.value = true
  try {
    if (mode.value === 'password') {
      await store.loginPassword(form.phone, form.password)
    } else if (mode.value === 'sms') {
      await store.loginSms(form.phone, form.code)
    } else {
      await store.register({
        phone: form.phone,
        code: form.code,
        password: form.password || undefined,
        nickname: form.nickname || undefined,
        roleIntent: form.roleIntent
      })
    }
    uni.showToast({ title: mode.value === 'register' ? '注册成功' : '登录成功', icon: 'success' })
    setTimeout(() => {
      uni.switchTab({
        url: '/pages/index/index',
        fail: () => {
          uni.reLaunch({ url: '/pages/index/index' })
        }
      })
    }, 400)
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  padding-bottom: 40rpx;
  box-sizing: border-box;
  background: #f2f8f8;
  color: #173638;
  font-family: 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

.hero {
  position: relative;
  overflow: hidden;
  padding: 48rpx 40rpx 108rpx;
  background: linear-gradient(155deg, #062f37 0%, #0a4f56 46%, #0b9a92 100%);
  box-sizing: border-box;
}
.hero-glow {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.glow-a {
  width: 440rpx;
  height: 440rpx;
  top: -180rpx;
  right: -150rpx;
  background: radial-gradient(circle, rgba(72, 225, 210, 0.38) 0%, rgba(72, 225, 210, 0) 70%);
}
.glow-b {
  width: 380rpx;
  height: 380rpx;
  left: -170rpx;
  bottom: -190rpx;
  background: radial-gradient(circle, rgba(255, 183, 77, 0.2) 0%, rgba(255, 183, 77, 0) 70%);
}
.hero-top,
.hero-main,
.hero-chips {
  position: relative;
  z-index: 1;
}
.hero-top {
  display: flex;
  align-items: center;
}
.brand-logo {
  width: 88rpx;
  height: 88rpx;
  border-radius: 26rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  box-shadow: 0 16rpx 36rpx rgba(2, 24, 28, 0.35), inset 0 2rpx 0 rgba(255, 255, 255, 0.35);
  flex-shrink: 0;
}
.logo-letter {
  color: #ffffff;
  font-size: 46rpx;
  font-weight: 800;
  font-style: italic;
  line-height: 1;
}
.brand-text {
  margin-left: 22rpx;
  display: flex;
  flex-direction: column;
}
.brand-name {
  color: #ffffff;
  font-size: 34rpx;
  font-weight: 700;
  letter-spacing: 1rpx;
  line-height: 1.3;
}
.brand-slogan {
  margin-top: 4rpx;
  color: rgba(255, 255, 255, 0.66);
  font-size: 21rpx;
  letter-spacing: 2rpx;
  line-height: 1.4;
}

.hero-main {
  margin-top: 44rpx;
  display: flex;
  flex-direction: column;
}
.hero-badge {
  align-self: flex-start;
  display: flex;
  align-items: center;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  border: 2rpx solid rgba(255, 255, 255, 0.18);
  background: rgba(255, 255, 255, 0.09);
  color: #9cf0e7;
  font-size: 21rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
  line-height: 1.2;
}
.badge-dot {
  width: 10rpx;
  height: 10rpx;
  margin-right: 12rpx;
  border-radius: 50%;
  background: #5ef0df;
  box-shadow: 0 0 0 6rpx rgba(94, 240, 223, 0.16);
}
.hero-title {
  display: block;
  margin-top: 24rpx;
  color: #ffffff;
  font-size: 56rpx;
  font-weight: 800;
  letter-spacing: 2rpx;
  line-height: 1.25;
}
.hero-desc {
  display: block;
  margin-top: 14rpx;
  color: rgba(255, 255, 255, 0.76);
  font-size: 25rpx;
  line-height: 1.6;
}
.hero-chips {
  margin-top: 28rpx;
  display: flex;
  flex-wrap: wrap;
}
.hero-chip {
  margin-right: 14rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.13);
  border: 2rpx solid rgba(255, 255, 255, 0.16);
  color: rgba(255, 255, 255, 0.92);
  font-size: 22rpx;
  line-height: 1.2;
}

.form-card {
  position: relative;
  z-index: 2;
  margin: -56rpx 28rpx 0;
  padding: 32rpx 32rpx 40rpx;
  border-radius: 36rpx;
  background: #ffffff;
  box-shadow: 0 24rpx 60rpx rgba(7, 59, 67, 0.14);
  box-sizing: border-box;
}
.mode-tabs {
  display: flex;
  align-items: center;
  border-bottom: 2rpx solid #eef4f4;
}
.mode-tab {
  position: relative;
  flex: 1;
  padding: 8rpx 0 24rpx;
  text-align: center;
  color: #829495;
  font-size: 28rpx;
  font-weight: 500;
  line-height: 1.4;
}
.mode-tab.active {
  color: #0a7f79;
  font-size: 30rpx;
  font-weight: 700;
}
.tab-line {
  position: absolute;
  left: 50%;
  bottom: -2rpx;
  width: 44rpx;
  height: 6rpx;
  border-radius: 6rpx;
  background: linear-gradient(90deg, #2bd2c4, #0a9f96);
  transform: translateX(-50%);
}

.form {
  padding-top: 8rpx;
}
.field {
  margin-top: 26rpx;
}
.field-label {
  display: flex;
  align-items: center;
  margin-bottom: 12rpx;
  color: #476163;
  font-size: 24rpx;
  font-weight: 600;
  line-height: 1.4;
}
.optional {
  margin-left: 10rpx;
  color: #9db0b1;
  font-size: 21rpx;
  font-weight: 400;
}
.input-box {
  display: flex;
  align-items: center;
  height: 92rpx;
  padding: 0 24rpx;
  border-radius: 20rpx;
  border: 2rpx solid #e2efef;
  background: #f5fafa;
  box-sizing: border-box;
}
.input-prefix {
  margin-right: 18rpx;
  padding-right: 18rpx;
  border-right: 2rpx solid #d9e8e8;
  color: #0b6f6b;
  font-size: 27rpx;
  font-weight: 700;
  line-height: 1.2;
  flex-shrink: 0;
}
.input {
  flex: 1;
  min-width: 0;
  height: 86rpx;
  color: #173537;
  font-size: 28rpx;
  line-height: 86rpx;
}
.input-action {
  margin-left: 16rpx;
  color: #0a9c94;
  font-size: 24rpx;
  font-weight: 600;
  line-height: 1.2;
  flex-shrink: 0;
}

.code-row {
  display: flex;
  align-items: center;
}
.code-box {
  flex: 1;
  min-width: 0;
}
.code-btn {
  flex-shrink: 0;
  width: auto;
  height: 92rpx;
  margin: 0 0 0 16rpx;
  padding: 0 24rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 20rpx;
  border: 2rpx solid #c9ebe7;
  background: #ecf9f7;
  color: #078f88;
  font-size: 24rpx;
  font-weight: 700;
  line-height: 1;
  white-space: nowrap;
}
.code-btn::after,
.submit::after {
  border: none;
}
.code-btn.is-disabled {
  background: #f3f8f8;
  border-color: #e4efef;
  color: #a5b6b6;
}

.role-section {
  margin-top: 26rpx;
}
.role-row {
  display: flex;
  flex-direction: column;
}
.role {
  display: flex;
  align-items: center;
  margin-bottom: 16rpx;
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  border: 2rpx solid #e2efef;
  background: #f8fbfb;
  box-sizing: border-box;
  transition: all 0.2s ease;
}
.role:last-child {
  margin-bottom: 0;
}
.role-active {
  border-color: #0aa59c;
  background: #effbfa;
  box-shadow: 0 8rpx 20rpx rgba(10, 165, 156, 0.1);
}
.role-badge {
  width: 64rpx;
  height: 64rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #e0f6f3;
  color: #078c85;
  font-size: 28rpx;
  font-weight: 700;
  line-height: 1;
  flex-shrink: 0;
}
.role-badge.recruit {
  background: #fff0dc;
  color: #cf7a0a;
}
.role-info {
  flex: 1;
  min-width: 0;
  margin-left: 18rpx;
  display: flex;
  flex-direction: column;
}
.role-title {
  color: #173638;
  font-size: 27rpx;
  font-weight: 700;
  line-height: 1.35;
}
.role-sub {
  margin-top: 4rpx;
  color: #879b9c;
  font-size: 22rpx;
  line-height: 1.35;
}
.role-check {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  border: 2rpx solid #c8dcdc;
  background: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  flex-shrink: 0;
}
.role-active .role-check {
  border-color: #0aa59c;
  background: #0aa59c;
}
.role-tick {
  color: #ffffff;
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1;
}

.mock {
  display: block;
  margin-top: 24rpx;
  padding: 16rpx 20rpx;
  border-radius: 16rpx;
  border: 2rpx solid #cdeeda;
  background: #effaf5;
  color: #178a5a;
  font-size: 24rpx;
  line-height: 1.5;
}

.agree-row {
  margin-top: 28rpx;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  font-size: 23rpx;
  line-height: 1.6;
}
.agree-check {
  display: flex;
  align-items: center;
}
.checkbox {
  width: 32rpx;
  height: 32rpx;
  margin-right: 10rpx;
  border-radius: 8rpx;
  border: 2rpx solid #c5d6d6;
  background: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  flex-shrink: 0;
}
.checkbox.checked {
  border-color: #0aa59c;
  background: #0aa59c;
}
.check-mark {
  color: #ffffff;
  font-size: 20rpx;
  font-weight: 700;
  line-height: 1;
}
.agree-text {
  color: #8c9d9e;
}
.agree-link {
  color: #078f88;
  font-weight: 500;
}

.submit {
  width: 100%;
  height: 96rpx;
  margin: 30rpx 0 0;
  padding: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: 24rpx;
  background: linear-gradient(135deg, #12b5aa 0%, #078f88 100%) !important;
  color: #ffffff !important;
  font-size: 31rpx;
  font-weight: 700;
  letter-spacing: 2rpx;
  line-height: 1;
  box-shadow: 0 16rpx 32rpx rgba(10, 165, 156, 0.28);
}
.safe-tip {
  display: block;
  margin-top: 24rpx;
  text-align: center;
  color: #9cafb0;
  font-size: 21rpx;
  letter-spacing: 1rpx;
  line-height: 1.5;
}
</style>
