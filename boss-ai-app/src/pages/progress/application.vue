<template>
  <view class="page" :class="{ 'has-bar': !!detail && Number(detail.status) === 0 }">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看求职进展</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>
    <view v-else-if="loading && !detail" class="card tip">加载中...</view>

    <template v-else-if="detail">
      <view class="card job-card" @click="goJob">
        <view class="row1">
          <text class="title">{{ (detail.job && detail.job.title) || '职位已下架' }}</text>
          <text class="salary">{{ (detail.job && detail.job.salaryText) || '面议' }}</text>
        </view>
        <text class="muted">{{ (detail.company && detail.company.name) || '—' }} · {{ (detail.job && detail.job.cityName) || '' }}</text>
      </view>

      <view class="card">
        <view class="status-row">
          <text class="status-big" :style="{ color: appStatusColor(detail.status) }">{{ detail.statusText || appStatusText(detail.status) }}</text>
          <text class="ac-no">编号 {{ detail.applicationNo }}</text>
        </view>
        <view class="kv"><text class="k">投递时间</text><text class="v">{{ shortTime(detail.appliedAt) }}</text></view>
        <view class="kv"><text class="k">投递来源</text><text class="v">{{ detail.sourceText || '—' }}</text></view>
        <view v-if="detail.viewedAt" class="kv"><text class="k">查看时间</text><text class="v">{{ shortTime(detail.viewedAt) }}</text></view>
        <view v-if="detail.recruiter" class="kv">
          <text class="k">招聘者</text>
          <text class="v">{{ detail.recruiter.name }} {{ detail.recruiter.positionTitle || '' }}</text>
        </view>
        <view v-if="detail.greeting" class="greeting">
          <text class="k">打招呼语</text>
          <text class="greet-text">{{ detail.greeting }}</text>
        </view>
      </view>

      <view class="card">
        <view class="section-title">状态时间线</view>
        <view v-for="(t, i) in detail.timeline || []" :key="i" class="tl-item">
          <view class="tl-dot" :style="{ background: appStatusColor(t.status != null ? t.status : t.toStatus) }" />
          <view class="tl-body">
            <view class="tl-head">
              <text class="tl-status">{{ t.statusText || appStatusText(t.status != null ? t.status : t.toStatus) }}</text>
              <text class="tl-time">{{ shortTime(t.createdAt) }}</text>
            </view>
            <text class="tl-remark">{{ t.operatorRoleText || '' }}{{ t.remark ? ' · ' + t.remark : '' }}</text>
          </view>
        </view>
      </view>

      <view v-if="(detail.interviews || []).length" class="card">
        <view class="section-title">面试记录</view>
        <view v-for="iv in detail.interviews" :key="iv.id" class="iv-item" @click="openInterview(iv)">
          <view class="iv-main">
            <text class="iv-title">第 {{ iv.round }} 轮 · {{ iv.interviewTypeText || interviewTypeText(iv.interviewType) }}</text>
            <text class="iv-time">{{ shortTime(iv.startTime) }}（{{ iv.durationMin }} 分钟）</text>
            <text class="iv-addr">{{ iv.address || iv.meetingUrl || '面试地点待沟通' }}</text>
          </view>
          <text class="iv-status" :style="{ color: ivStatusColor(iv.status) }">{{ iv.statusText || ivStatusText(iv.status) }}</text>
        </view>
      </view>

      <view v-if="Number(detail.status) === 0" class="bottom-actions">
        <button class="btn" type="warn" plain :loading="withdrawing" @click="onWithdraw">撤回投递</button>
        <button class="btn" type="primary" @click="goJob">查看职位</button>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { applicationApi } from '@/api/application'
import { appStatusColor, appStatusText, ivStatusColor, ivStatusText, interviewTypeText, shortTime } from '@/utils/progress'

const store = useUserStore()
const detail = ref<any>(null)
const loading = ref(false)
const withdrawing = ref(false)
let id = ''

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function goJob() {
  const jid = detail.value && detail.value.job && detail.value.job.id
  if (jid) uni.navigateTo({ url: `/pages/jobs/detail?id=${jid}` })
}

function openInterview(iv: any) {
  uni.navigateTo({ url: `/pages/progress/interview?id=${iv.id}` })
}

async function load() {
  if (!store.token || !id) return
  loading.value = true
  try {
    detail.value = await applicationApi.myApplicationDetail(id)
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

function onWithdraw() {
  if (withdrawing.value) return
  uni.showModal({
    title: '撤回投递',
    content: '确定撤回该投递？仅未查看且 24 小时内的投递可撤回。',
    confirmText: '确认撤回',
    cancelText: '再想想',
    success: async (res: any) => {
      if (!res.confirm) return
      withdrawing.value = true
      try {
        await applicationApi.withdraw(id)
        uni.showToast({ title: '已撤回', icon: 'none' })
        await load()
      } catch {
        /* 已 toast */
      } finally {
        withdrawing.value = false
      }
    }
  })
}

onLoad((q: any) => {
  id = String((q && q.id) || '')
})

onShow(() => {
  load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.page.has-bar { padding-bottom: 180rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-bottom: 20rpx; }
.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.job-card .row1 { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 32rpx; font-weight: 700; flex: 1; margin-right: 16rpx; }
.salary { color: #f56c6c; font-weight: 700; font-size: 28rpx; flex-shrink: 0; }
.muted { display: block; margin-top: 10rpx; color: #8fa2a3; font-size: 24rpx; }
.status-row { display: flex; justify-content: space-between; align-items: center; padding-bottom: 16rpx; border-bottom: 1rpx solid #edf4f4; }
.status-big { font-size: 34rpx; font-weight: 700; }
.ac-no { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 22rpx; color: #8fa2a3; }
.kv { display: flex; justify-content: space-between; align-items: flex-start; padding: 18rpx 0; border-bottom: 1rpx solid #f2f8f8; font-size: 26rpx; }
.kv:last-child { border-bottom: none; }
.k { color: #8fa2a3; flex-shrink: 0; margin-right: 20rpx; }
.v { color: #1f2d2f; text-align: right; word-break: break-all; }
.greeting { padding-top: 18rpx; display: flex; flex-direction: column; font-size: 26rpx; }
.greet-text { margin-top: 12rpx; color: #1f2d2f; line-height: 1.65; white-space: pre-wrap; word-break: break-word; background: #f2f8f8; border-radius: 12rpx; padding: 18rpx 20rpx; }
.section-title { font-size: 29rpx; font-weight: 600; margin-bottom: 16rpx; }
.tl-item { display: flex; align-items: flex-start; padding: 14rpx 0; }
.tl-dot { width: 16rpx; height: 16rpx; border-radius: 50%; margin-top: 10rpx; margin-right: 18rpx; flex-shrink: 0; }
.tl-body { flex: 1; border-bottom: 1rpx solid #f2f8f8; padding-bottom: 16rpx; }
.tl-item:last-child .tl-body { border-bottom: none; padding-bottom: 0; }
.tl-head { display: flex; justify-content: space-between; align-items: center; }
.tl-status { font-size: 27rpx; font-weight: 600; color: #1f2d2f; }
.tl-time { font-size: 22rpx; color: #8fa2a3; }
.tl-remark { display: block; margin-top: 8rpx; font-size: 24rpx; color: #5f7375; line-height: 1.5; }
.iv-item { display: flex; justify-content: space-between; align-items: center; padding: 20rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.iv-item:last-child { border-bottom: none; padding-bottom: 0; }
.iv-main { flex: 1; margin-right: 16rpx; display: flex; flex-direction: column; }
.iv-title { font-size: 27rpx; font-weight: 600; }
.iv-time { margin-top: 6rpx; font-size: 24rpx; color: #5f7375; }
.iv-addr { margin-top: 4rpx; font-size: 22rpx; color: #8fa2a3; }
.iv-status { font-size: 25rpx; font-weight: 600; flex-shrink: 0; }
.bottom-actions { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx calc(20rpx + env(safe-area-inset-bottom)); display: flex; gap: 16rpx; box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05); }
.bottom-actions .btn { flex: 1; margin: 0; font-size: 28rpx; }
</style>
