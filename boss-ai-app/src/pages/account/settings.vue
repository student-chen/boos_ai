<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理账号设置</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="loading && !loaded" class="card tip">加载中...</view>

      <template v-else>
        <view class="card">
          <view class="sec-title">隐私设置</view>
          <view class="row">
            <view class="row-main">
              <text class="row-label">隐藏活跃状态</text>
              <text class="row-hint">开启后企业端不显示你的“近期活跃”标识</text>
            </view>
            <switch :checked="Number(form.hideOnline) === 1" color="#0aa59c" @change="onSwitch('hideOnline', $event)" />
          </view>
          <view class="row">
            <view class="row-main">
              <text class="row-label">简历对招聘者可见</text>
              <text class="row-hint">关闭后招聘者无法搜索到你的在线简历</text>
            </view>
            <switch :checked="Number(form.resumeVisibility) === 1" color="#0aa59c" @change="onSwitch('resumeVisibility', $event)" />
          </view>
        </view>

        <view class="card">
          <view class="sec-title">屏蔽企业（{{ blockedList.length }}/500）</view>
          <text class="row-hint">屏蔽后该企业将无法查看你的简历或与你沟通</text>
          <view v-if="blockedList.length" class="blocked-wrap">
            <view v-for="c in blockedList" :key="c.id" class="blocked-tag">
              <text class="blocked-name">{{ c.name }}</text>
              <text class="blocked-x" @click="removeBlocked(c.id)">×</text>
            </view>
          </view>
          <text v-else class="muted small">暂未屏蔽任何企业</text>

          <view class="search-row">
            <input v-model="companyKeyword" class="input search-input" maxlength="50" placeholder="输入企业名称搜索并添加屏蔽" />
            <button size="mini" type="primary" plain :disabled="searching" @click="searchCompany">{{ searching ? '搜索中' : '搜索企业' }}</button>
          </view>
          <view v-if="searchResults.length" class="search-results">
            <view v-for="c in searchResults" :key="c.id" class="search-item">
              <text class="search-name">{{ c.name }}</text>
              <text class="search-act" :class="{ done: isBlocked(c.id) }" @click="addBlocked(c)">{{ isBlocked(c.id) ? '已屏蔽' : '屏蔽' }}</text>
            </view>
          </view>
        </view>

        <view class="card">
          <view class="sec-title">通知偏好</view>
          <view class="row">
            <view class="row-main">
              <text class="row-label">站内消息通知</text>
              <text class="row-hint">沟通消息、面试相关提醒</text>
            </view>
            <switch :checked="Number(form.notifyIm) === 1" color="#0aa59c" @change="onSwitch('notifyIm', $event)" />
          </view>
          <view class="row">
            <view class="row-main">
              <text class="row-label">App 推送通知</text>
              <text class="row-hint">通过系统推送接收新消息与进度提醒</text>
            </view>
            <switch :checked="Number(form.notifyPush) === 1" color="#0aa59c" @change="onSwitch('notifyPush', $event)" />
          </view>
          <view class="row">
            <view class="row-main">
              <text class="row-label">短信通知</text>
              <text class="row-hint">面试邀请、offer 等重要节点短信提醒</text>
            </view>
            <switch :checked="Number(form.notifySms) === 1" color="#0aa59c" @change="onSwitch('notifySms', $event)" />
          </view>
          <view class="row">
            <view class="row-main">
              <text class="row-label">营销活动通知</text>
              <text class="row-hint">会员优惠、活动推荐等信息</text>
            </view>
            <switch :checked="Number(form.notifyMarketing) === 1" color="#0aa59c" @change="onSwitch('notifyMarketing', $event)" />
          </view>
        </view>

        <view class="save-bar">
          <button type="primary" :loading="saving" @click="saveSettings">保存设置</button>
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
import { jobApi } from '@/api/job'

const store = useUserStore()
const loading = ref(false)
const loaded = ref(false)
const saving = ref(false)
const searching = ref(false)
const companyKeyword = ref('')
const searchResults = ref<any[]>([])
const blockedList = ref<{ id: string; name: string }[]>([])
const form = reactive({
  hideOnline: 0,
  resumeVisibility: 1,
  notifyIm: 1,
  notifyPush: 1,
  notifySms: 1,
  notifyMarketing: 0
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function onSwitch(key: keyof typeof form, e: any) {
  ;(form as any)[key] = e?.detail?.value ? 1 : 0
}

function isBlocked(id: any) {
  return blockedList.value.some((x) => x.id === String(id))
}

async function load() {
  if (!store.token) return
  loading.value = true
  try {
    const s = await userApi.getSetting()
    Object.assign(form, {
      hideOnline: s.hideOnline ?? 0,
      resumeVisibility: s.resumeVisibility ?? 1,
      notifyIm: s.notifyIm ?? 1,
      notifyPush: s.notifyPush ?? 1,
      notifySms: s.notifySms ?? 1,
      notifyMarketing: s.notifyMarketing ?? 0
    })
    const ids: any[] = Array.isArray(s.blockedCompanyIds) ? s.blockedCompanyIds : []
    const resolved: { id: string; name: string }[] = []
    for (const id of ids) {
      let name = `企业 #${id}`
      try {
        const c = await jobApi.companyDetail(String(id))
        if (c && c.name) name = c.name
      } catch {
        /* ignore missing company */
      }
      resolved.push({ id: String(id), name })
    }
    blockedList.value = resolved
    loaded.value = true
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function searchCompany() {
  if (searching.value) return
  searching.value = true
  try {
    const res = await userApi.searchCompanies({ keyword: companyKeyword.value.trim(), pageSize: 10 })
    searchResults.value = Array.isArray(res) ? res : []
    if (!searchResults.value.length) {
      uni.showToast({ title: '未找到匹配的已认证企业', icon: 'none' })
    }
  } catch {
    searchResults.value = []
  } finally {
    searching.value = false
  }
}

function addBlocked(c: any) {
  const id = String(c.id)
  if (blockedList.value.some((x) => x.id === id)) return
  if (blockedList.value.length >= 500) {
    uni.showToast({ title: '最多屏蔽 500 家企业', icon: 'none' })
    return
  }
  blockedList.value.push({ id, name: c.name || `企业 #${id}` })
}

function removeBlocked(id: string) {
  blockedList.value = blockedList.value.filter((x) => x.id !== id)
}

async function saveSettings() {
  if (saving.value) return
  saving.value = true
  try {
    const res = await userApi.updateSetting({
      hideOnline: form.hideOnline,
      resumeVisibility: form.resumeVisibility,
      notifyIm: form.notifyIm,
      notifyPush: form.notifyPush,
      notifySms: form.notifySms,
      notifyMarketing: form.notifyMarketing,
      blockedCompanyIds: blockedList.value.map((c) => c.id)
    })
    if (store.me) store.me.setting = res
    uni.showToast({ title: '设置已保存', icon: 'success' })
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 140rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 24rpx; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 8rpx; }
.row { display: flex; align-items: center; justify-content: space-between; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; gap: 20rpx; }
.row:last-child { border-bottom: none; }
.row-main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.row-label { font-size: 28rpx; color: #1f2d2f; }
.row-hint { margin-top: 6rpx; font-size: 22rpx; color: #8fa2a3; line-height: 1.5; }
.blocked-wrap { margin-top: 16rpx; display: flex; flex-wrap: wrap; gap: 12rpx; }
.blocked-tag { display: flex; align-items: center; background: #e8f8f7; border-radius: 8rpx; padding: 6rpx 14rpx; }
.blocked-name { font-size: 24rpx; color: #0aa59c; }
.blocked-x { margin-left: 10rpx; font-size: 30rpx; color: #8fa2a3; line-height: 1; padding: 0 4rpx; }
.search-row { margin-top: 20rpx; display: flex; align-items: center; gap: 14rpx; }
.input { background: #f2f8f8; border-radius: 12rpx; padding: 16rpx 20rpx; font-size: 26rpx; }
.search-input { flex: 1; }
.search-row button { margin: 0; flex-shrink: 0; }
.search-results { margin-top: 14rpx; border: 1rpx solid #e8f0f0; border-radius: 12rpx; padding: 4rpx 20rpx; }
.search-item { display: flex; justify-content: space-between; align-items: center; padding: 16rpx 0; border-bottom: 1rpx solid #edf4f4; }
.search-item:last-child { border-bottom: none; }
.search-name { font-size: 26rpx; color: #1f2d2f; flex: 1; word-break: break-all; }
.search-act { font-size: 25rpx; color: #0aa59c; margin-left: 20rpx; }
.search-act.done { color: #a9b8b9; }
.save-bar { margin-top: 32rpx; }
</style>
