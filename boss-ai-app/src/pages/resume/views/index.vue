<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看谁看过我</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="!loading && !list.length" class="card tip">
        <text class="tip-title">暂无人查看你的简历</text>
        <text class="muted small mt8">完善简历并保持公开，可被更多招聘者发现</text>
      </view>

      <view v-for="(v, i) in list" :key="i" class="view-card">
        <view class="vc-head">
          <text class="vc-name">{{ v.viewerName || '招聘者' }}</text>
          <text class="vc-time">{{ shortTime(v.createdAt) }}</text>
        </view>
        <text class="vc-company">{{ v.companyName || '未知企业' }}</text>
        <view class="vc-foot">
          <text class="tag">{{ v.viewTypeText || '查看了简历' }}</text>
          <text class="muted small">{{ v.jobTitle || '' }}</text>
        </view>
      </view>

      <view v-if="list.length" class="load-more">
        <text v-if="loadingMore">加载中...</text>
        <text v-else-if="hasMore" class="more-link" @click="loadMore">加载更多</text>
        <text v-else class="muted">没有更多了</text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'
import { shortTime } from '@/utils/resume'

const store = useUserStore()
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

async function load(reset: boolean) {
  if (!store.token) return
  if (reset) {
    if (loading.value) return
    loading.value = true
    pageNum.value = 1
  } else {
    if (loadingMore.value || !hasMore.value) return
    loadingMore.value = true
  }
  try {
    const r = await resumeApi.views({ pageNum: pageNum.value, pageSize })
    const rows = r?.list || []
    list.value = reset ? rows : list.value.concat(rows)
    total.value = Number(r?.total) || 0
    hasMore.value = !!r?.hasMore && list.value.length < total.value
  } catch {
    if (reset) list.value = []
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

function loadMore() {
  if (!hasMore.value || loadingMore.value) return
  pageNum.value += 1
  load(false)
}

onShow(() => {
  if (store.token) load(true)
})

onPullDownRefresh(async () => {
  if (store.token) await load(true)
  uni.stopPullDownRefresh()
})

onReachBottom(() => {
  loadMore()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.mt { margin-top: 28rpx; }
.mt8 { margin-top: 10rpx; }
.view-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.vc-head { display: flex; justify-content: space-between; align-items: center; }
.vc-name { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.vc-time { font-size: 23rpx; color: #8fa2a3; flex-shrink: 0; }
.vc-company { display: block; margin-top: 10rpx; font-size: 26rpx; color: #5f7375; }
.vc-foot { margin-top: 16rpx; display: flex; align-items: center; justify-content: space-between; gap: 12rpx; }
.tag { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.load-more { margin-top: 28rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
</style>
