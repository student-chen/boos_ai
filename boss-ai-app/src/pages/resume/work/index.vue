<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理工作经历</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="top-bar">
        <text class="top-title">工作经历（{{ list.length }}/20）</text>
        <view class="add-btn" :class="{ disabled: list.length >= 20 }" @click="openAdd">＋ 新增工作经历</view>
      </view>

      <view v-if="loading && !data" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">暂无工作经历</text>
        <text class="muted small mt8">补充公司、职位与工作内容，突出你的经验</text>
        <button type="primary" size="mini" class="mt" @click="openAdd">新增工作经历</button>
      </view>

      <view v-for="w in list" :key="w.id" class="item-card">
        <view class="ic-head">
          <text class="ic-title">{{ w.companyName }}</text>
          <text class="time">{{ w.startYm }} ~ {{ Number(w.isCurrent) === 1 ? '至今' : w.endYm || '' }}</text>
        </view>
        <view class="ic-meta">
          <text class="tag">{{ w.positionTitle }}</text>
          <text v-if="w.department" class="muted">{{ w.department }}</text>
        </view>
        <text v-if="w.description" class="desc">{{ w.description }}</text>
        <view class="ic-actions">
          <text class="act primary" @click="openEdit(w)">编辑</text>
          <text class="act danger" @click="remove(w)">删除</text>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'

const store = useUserStore()
const loading = ref(false)
const data = ref<any>(null)
const list = computed<any[]>(() => data.value?.works || [])

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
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

function openAdd() {
  if (list.value.length >= 20) {
    uni.showToast({ title: '最多添加 20 条工作经历', icon: 'none' })
    return
  }
  uni.navigateTo({ url: '/pages/resume/work/edit' })
}
function openEdit(w: any) {
  uni.navigateTo({ url: `/pages/resume/work/edit?id=${w.id}` })
}

function remove(w: any) {
  uni.showModal({
    title: '删除工作经历',
    content: `确定删除「${w.companyName}」这条工作经历？`,
    confirmText: '删除',
    confirmColor: '#f56c6c',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        const r = await resumeApi.deleteWork(String(w.id))
        if (r) data.value = r
        else await load()
        uni.showToast({ title: '已删除', icon: 'success' })
      } catch {
        /* 已 toast */
      }
    }
  })
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 25rpx; }
.small { font-size: 24rpx; }
.mt { margin-top: 28rpx; }
.mt8 { margin-top: 10rpx; }
.top-bar { display: flex; justify-content: space-between; align-items: center; }
.top-title { font-size: 32rpx; font-weight: 700; }
.add-btn { font-size: 26rpx; color: #0aa59c; padding: 10rpx 22rpx; background: #e8f8f7; border-radius: 32rpx; font-weight: 600; }
.add-btn.disabled { color: #a9b8b9; background: #f4f4f5; }
.item-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.ic-head { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.ic-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; flex: 1; }
.time { font-size: 24rpx; color: #8fa2a3; flex-shrink: 0; }
.ic-meta { margin-top: 14rpx; display: flex; gap: 14rpx; align-items: center; flex-wrap: wrap; }
.tag { font-size: 23rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 16rpx; border-radius: 8rpx; }
.desc { display: block; margin-top: 14rpx; font-size: 26rpx; color: #5f7375; line-height: 1.6; }
.ic-actions { margin-top: 20rpx; padding-top: 18rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: flex-end; }
.act { margin-left: 36rpx; font-size: 26rpx; }
.act.primary { color: #0aa59c; font-weight: 600; }
.act.danger { color: #f56c6c; }
</style>
