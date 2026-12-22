<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理招聘者名片</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后维护招聘者名片</text>
    </view>

    <template v-else>
      <view class="card card-hero">
        <view class="avatar">{{ (form.realName || store.me?.nickname || '招')[0] }}</view>
        <view class="hero-info">
          <text class="hero-name">{{ form.realName || store.me?.nickname || '招聘者' }}</text>
          <text class="hero-pos">{{ form.positionTitle || '职位头衔未填写' }}</text>
          <text v-if="companyName" class="hero-company">{{ companyName }} · {{ verifyStatusText(companyVerify) }}</text>
        </view>
      </view>

      <view class="card">
        <view class="sec-head">
          <text class="sec-title">招聘者名片</text>
          <text class="muted small">名片信息将展示在职位与沟通中</text>
        </view>
        <view class="field">
          <text class="field-label">真实姓名 <text class="req">*</text></text>
          <input v-model="form.realName" class="input" maxlength="32" placeholder="2-32 位真实姓名（中文或字母）" />
        </view>
        <view class="field">
          <text class="field-label">职位头衔 <text class="req">*</text></text>
          <input v-model="form.positionTitle" class="input" maxlength="64" placeholder="如：HRBP / 技术招聘负责人" />
        </view>
        <view class="field">
          <text class="field-label">工作邮箱</text>
          <input v-model="form.workEmail" class="input" maxlength="128" placeholder="name@company.com（选填）" />
        </view>
        <button type="primary" class="mt" :loading="saving" :disabled="saving" @click="save">保存名片</button>
      </view>

      <view class="list">
        <view class="item" @click="goCompany"><text>企业信息与认证</text><text class="arrow">›</text></view>
        <view class="item" @click="goAccountSettings"><text>账号设置</text><text class="arrow">›</text></view>
        <view class="item" @click="goSecurity"><text>账号与安全</text><text class="arrow">›</text></view>
        <view class="item" @click="goFeedback"><text>意见反馈</text><text class="arrow">›</text></view>
        <view class="item" @click="goHelp"><text>帮助中心</text><text class="arrow">›</text></view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { userApi } from '@/api/user'
import { verifyStatusText } from '@/utils/recruiter'

const store = useUserStore()
const saving = ref(false)
const form = reactive({ realName: '', positionTitle: '', workEmail: '' })

const companyName = computed(() => store.me?.company?.name || '')
const companyVerify = computed(() => store.me?.company?.verifyStatus ?? 0)

function fillFromMe() {
  const r = store.me?.recruiter
  if (!r) return
  form.realName = r.realName || ''
  form.positionTitle = r.positionTitle || ''
  form.workEmail = r.workEmail || ''
}

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goCompany() {
  uni.navigateTo({ url: '/pages/recruiter/company/index' })
}
function goAccountSettings() {
  uni.navigateTo({ url: '/pages/account/settings' })
}
function goSecurity() {
  uni.navigateTo({ url: '/pages/account/security' })
}
function goFeedback() {
  uni.navigateTo({ url: '/pages/account/feedback' })
}
function goHelp() {
  uni.navigateTo({ url: '/pages/content/help' })
}

function validate() {
  const realName = String(form.realName || '').trim()
  const positionTitle = String(form.positionTitle || '').trim()
  const workEmail = String(form.workEmail || '').trim()
  if (!/^[\u4e00-\u9fa5A-Za-z·]{2,32}$/.test(realName)) {
    return '请填写 2-32 位真实姓名（中文或字母）'
  }
  if (!positionTitle || positionTitle.length > 64) {
    return '请填写职位头衔（不超过 64 字）'
  }
  if (workEmail && (workEmail.length > 128 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(workEmail))) {
    return '工作邮箱格式不正确'
  }
  return ''
}

async function save() {
  if (saving.value) return
  const err = validate()
  if (err) {
    uni.showToast({ title: err, icon: 'none' })
    return
  }
  saving.value = true
  try {
    await userApi.updateRecruiterProfile({
      realName: form.realName.trim(),
      positionTitle: form.positionTitle.trim(),
      workEmail: form.workEmail.trim()
    })
    await store.fetchMe()
    fillFromMe()
    uni.showToast({ title: '名片已保存', icon: 'success' })
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
  }
  fillFromMe()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 26rpx; }
.mt8 { margin-top: 10rpx; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.card-hero { display: flex; align-items: center; margin-top: 0; }
.avatar { width: 110rpx; height: 110rpx; border-radius: 50%; background: #0aa59c; color: #fff; font-size: 44rpx; font-weight: 700; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.hero-info { margin-left: 24rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.hero-name { font-size: 34rpx; font-weight: 700; color: #1f2d2f; }
.hero-pos { margin-top: 8rpx; font-size: 26rpx; color: #5f7375; }
.hero-company { margin-top: 8rpx; font-size: 23rpx; color: #8fa2a3; }
.sec-head { display: flex; justify-content: space-between; align-items: baseline; flex-wrap: wrap; gap: 8rpx; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.field { margin-top: 20rpx; display: flex; flex-direction: column; }
.field-label { font-size: 25rpx; color: #5f7375; margin-bottom: 10rpx; }
.req { color: #f56c6c; }
.input { background: #f2f8f8; border-radius: 12rpx; padding: 18rpx 22rpx; font-size: 27rpx; }
.list { margin-top: 20rpx; background: #fff; border-radius: 16rpx; padding: 0 28rpx; }
.item { display: flex; justify-content: space-between; align-items: center; padding: 28rpx 0; border-bottom: 1rpx solid #edf4f4; font-size: 28rpx; color: #1f2d2f; }
.item:last-child { border-bottom: none; }
.arrow { color: #a9b8b9; font-size: 34rpx; line-height: 1; }
</style>
