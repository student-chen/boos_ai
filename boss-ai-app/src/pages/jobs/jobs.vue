<template>
  <view class="page">
    <view class="search-bar">
      <input v-model="keyword" class="search-input" placeholder="搜索职位 / 公司" confirm-type="search" @confirm="search" />
      <button size="mini" type="primary" @click="search">搜索</button>
    </view>

    <view v-for="job in list" :key="job.id" class="card" @click="goDetail(job.id)">
      <view class="row1">
        <text class="title">{{ job.title }}</text>
        <text class="salary">{{ salaryText(job) }}</text>
      </view>
      <view class="meta">
        <text>{{ cityName(job.cityCode) }}</text>
        <text v-if="job.businessArea">{{ job.businessArea }}</text>
        <text>{{ expText(job.experienceCode) }}</text>
        <text>{{ degreeText(job.degreeCode) }}</text>
      </view>
      <view class="company">{{ job.companyName }}</view>
      <view v-if="job.benefits && job.benefits.length" class="benefits">
        <text v-for="b in job.benefits" :key="b" class="tag">{{ b }}</text>
      </view>
    </view>

    <view v-if="!loading && list.length === 0" class="empty">暂无符合条件的职位</view>
    <view v-if="list.length > 0" class="footer">{{ hasMore ? '上拉加载更多' : '没有更多了' }}</view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onReachBottom, onLoad, onPullDownRefresh } from '@dcloudio/uni-app'
import { jobApi, salaryText, expText, degreeText, cityName } from '@/api/job'

const keyword = ref('')
const categoryId = ref('')
const list = ref<any[]>([])
const pageNum = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const hasMore = ref(true)

async function load(reset = false) {
  if (loading.value) return
  if (reset) {
    pageNum.value = 1
    hasMore.value = true
  }
  if (!hasMore.value) return
  loading.value = true
  try {
    const params: any = { pageNum: pageNum.value, pageSize }
    if (keyword.value) params.keyword = keyword.value
    if (categoryId.value) params.categoryId = categoryId.value
    const res = await jobApi.jobs(params)
    const rows = res.list || []
    list.value = reset ? rows : list.value.concat(rows)
    total.value = Number(res.total) || 0
    hasMore.value = list.value.length < total.value
    if (hasMore.value) pageNum.value++
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}
function search() {
  categoryId.value = ''
  load(true)
}
function goDetail(id: string) {
  uni.navigateTo({ url: `/pages/jobs/detail?id=${id}` })
}
function decodeOption(v: any) {
  if (v === undefined || v === null) return ''
  const s = String(v)
  try {
    return decodeURIComponent(s)
  } catch {
    return s
  }
}
onLoad((options: any) => {
  const q = options || {}
  keyword.value = decodeOption(q.keyword)
  categoryId.value = decodeOption(q.categoryId)
  load(true)
})
onReachBottom(() => load(false))
onPullDownRefresh(async () => {
  await load(true)
  uni.stopPullDownRefresh()
})
</script>

<style scoped>
.page { padding: 24rpx; min-height: 100vh; background: #f2f6f7; }
.search-bar { display: flex; align-items: center; gap: 16rpx; margin-bottom: 22rpx; }
.search-input {
  flex: 1;
  height: 76rpx;
  line-height: 76rpx;
  background: #fff;
  border: 1rpx solid #edf4f4;
  border-radius: 999rpx;
  padding: 0 30rpx;
  font-size: 27rpx;
  box-shadow: 0 8rpx 22rpx rgba(9, 58, 62, 0.04);
}
.card {
  background: #fff;
  border: 1rpx solid #edf4f4;
  border-radius: 24rpx;
  padding: 28rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 10rpx 28rpx rgba(9, 58, 62, 0.05);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}
.card:active { transform: scale(0.99); box-shadow: 0 6rpx 16rpx rgba(9, 58, 62, 0.06); }
.row1 { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.title { font-size: 32rpx; font-weight: 700; color: #143336; }
.salary { color: #e88012; font-weight: 800; font-size: 29rpx; flex-shrink: 0; }
.meta { margin-top: 12rpx; color: #5f7375; font-size: 24rpx; display: flex; gap: 8rpx 16rpx; flex-wrap: wrap; }
.company { margin-top: 12rpx; color: #1f2d2f; font-size: 26rpx; font-weight: 500; }
.benefits { margin-top: 14rpx; display: flex; gap: 10rpx; flex-wrap: wrap; }
.tag { background: #edf7f7; color: #07857f; font-size: 22rpx; padding: 5rpx 16rpx; border-radius: 999rpx; }
.empty { text-align: center; color: #8fa2a3; padding: 80rpx 0; font-size: 26rpx; }
.footer { text-align: center; color: #a9b8b9; font-size: 24rpx; padding: 20rpx 0 40rpx; }
</style>
