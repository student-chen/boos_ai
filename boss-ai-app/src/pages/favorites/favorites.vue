<template>
  <view class="page">
    <view class="tabs">
      <view :class="['tab', tab === 'favorites' ? 'active' : '']" @click="switchTab('favorites')">我的收藏</view>
      <view :class="['tab', tab === 'history' ? 'active' : '']" @click="switchTab('history')">浏览历史</view>
      <view v-if="tab === 'history' && history.length" class="clear" @click="clearHistory">清空</view>
    </view>

    <view v-for="job in (tab === 'favorites' ? favorites : history)" :key="job.id" class="card" @click="goDetail(job.id)">
      <view class="row1">
        <text class="title">{{ job.title }}</text>
        <text class="salary">{{ salaryText(job) }}</text>
      </view>
      <view class="meta">{{ job.companyName }} · {{ cityName(job.cityCode) }}</view>
      <view v-if="tab === 'favorites'" class="ops">
        <text v-if="job.expired || job.status !== 2" class="badge">已下架/过期</text>
        <button size="mini" @click.stop="removeFavorite(job)">取消收藏</button>
      </view>
    </view>

    <view v-if="!loading && (tab === 'favorites' ? favorites : history).length === 0" class="empty">
      {{ tab === 'favorites' ? '还没有收藏职位' : '暂无浏览记录' }}
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { jobApi, salaryText, cityName } from '@/api/job'

const tab = ref<'favorites' | 'history'>('favorites')
const favorites = ref<any[]>([])
const history = ref<any[]>([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    if (tab.value === 'favorites') {
      const res = await jobApi.favorites({ pageNum: 1, pageSize: 50 })
      favorites.value = res.list || []
    } else {
      const res = await jobApi.browseHistory({ pageNum: 1, pageSize: 50 })
      history.value = res.list || []
    }
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}
function switchTab(t: 'favorites' | 'history') {
  tab.value = t
  load()
}
async function removeFavorite(job: any) {
  try {
    await jobApi.unfavorite(job.id)
    favorites.value = favorites.value.filter((j) => j.id !== job.id)
    uni.showToast({ title: '已取消收藏', icon: 'none' })
  } catch {
    /* 已 toast */
  }
}
async function clearHistory() {
  try {
    await jobApi.clearBrowseHistory()
    history.value = []
    uni.showToast({ title: '已清空', icon: 'none' })
  } catch {
    /* 已 toast */
  }
}
function goDetail(id: string) {
  uni.navigateTo({ url: `/pages/jobs/detail?id=${id}` })
}
onShow(load)
</script>

<style scoped>
.page { padding: 24rpx; }
.tabs { display: flex; align-items: center; gap: 36rpx; background: #fff; border-radius: 16rpx; padding: 0 28rpx; margin-bottom: 20rpx; }
.tab { padding: 24rpx 0; color: #5f7375; font-size: 28rpx; border-bottom: 4rpx solid transparent; }
.tab.active { color: #0aa59c; border-bottom-color: #0aa59c; font-weight: 600; }
.clear { margin-left: auto; color: #8fa2a3; font-size: 24rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-bottom: 20rpx; }
.row1 { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 30rpx; font-weight: 600; }
.salary { color: #f56c6c; font-weight: 600; font-size: 26rpx; }
.meta { margin-top: 10rpx; color: #8fa2a3; font-size: 24rpx; }
.ops { margin-top: 14rpx; display: flex; align-items: center; justify-content: space-between; }
.badge { color: #8fa2a3; font-size: 22rpx; }
.empty { text-align: center; color: #8fa2a3; padding: 100rpx 0; font-size: 26rpx; }
</style>
