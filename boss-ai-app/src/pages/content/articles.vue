<template>
  <view class="page">
    <view class="search-row">
      <input v-model="keyword" class="input search-input" maxlength="50" confirm-type="search" placeholder="搜索文章标题" @confirm="onSearch" />
      <button size="mini" type="primary" @click="onSearch">搜索</button>
    </view>

    <scroll-view scroll-x class="tabs" :show-scrollbar="false">
      <view class="tabs-inner">
        <view v-for="t in ARTICLE_CATEGORIES" :key="t.value" :class="['tab', category === t.value ? 'active' : '']" @click="onCategory(t.value)">{{ t.label }}</view>
      </view>
    </scroll-view>

    <view v-if="loading && !list.length" class="card tip">加载中...</view>
    <view v-else-if="!list.length" class="card tip">
      <text class="tip-title">暂无文章</text>
      <text class="muted small mt8">换个分类或关键词试试</text>
    </view>

    <view v-for="a in list" :key="a.id" class="article-card" @click="goDetail(a.id)">
      <view class="article-main">
        <view class="article-title-row">
          <text v-if="Number(a.isTop) === 1" class="top-tag">置顶</text>
          <text class="article-title">{{ a.title }}</text>
        </view>
        <text v-if="a.summary" class="summary">{{ a.summary }}</text>
        <view class="meta">
          <text v-if="a.category" class="meta-tag">{{ articleCategoryText(a.category) }}</text>
          <text v-if="a.author">{{ a.author }}</text>
          <text>{{ shortTime(a.publishedAt || a.createdAt) }}</text>
          <text>阅读 {{ a.viewCount ?? 0 }}</text>
        </view>
      </view>
      <image v-if="a.coverUrl" :src="a.coverUrl" class="cover" mode="aspectFill" />
    </view>

    <view v-if="list.length && hasMore" class="more-wrap">
      <button size="mini" :loading="loadingMore" :disabled="loadingMore" @click="loadMore">加载更多</button>
    </view>
    <view v-else-if="list.length" class="more-end">没有更多了</view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { contentApi } from '@/api/content'
import { ARTICLE_CATEGORIES, articleCategoryText, shortTime } from '@/utils/content'

const loading = ref(false)
const loadingMore = ref(false)
const category = ref('')
const keyword = ref('')
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)

async function fetchPage(page: number) {
  const res = await contentApi.articles({
    pageNum: page,
    pageSize,
    category: category.value || undefined,
    keyword: keyword.value.trim() || undefined
  })
  const rows = res?.list || []
  total.value = Number(res?.total) || 0
  return rows
}

async function load(reset = true) {
  if (loading.value) return
  loading.value = true
  if (reset) pageNum.value = 1
  try {
    const rows = await fetchPage(pageNum.value)
    list.value = pageNum.value === 1 ? rows : list.value.concat(rows)
    hasMore.value = list.value.length < total.value
  } catch {
    if (pageNum.value === 1) {
      list.value = []
      total.value = 0
      hasMore.value = false
    }
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  if (loadingMore.value || !hasMore.value) return
  loadingMore.value = true
  try {
    pageNum.value += 1
    const rows = await fetchPage(pageNum.value)
    list.value = list.value.concat(rows)
    hasMore.value = list.value.length < total.value
  } catch {
    pageNum.value = Math.max(1, pageNum.value - 1)
  } finally {
    loadingMore.value = false
  }
}

function onSearch() {
  load(true)
}
function onCategory(v: string) {
  if (category.value === v) return
  category.value = v
  load(true)
}
function goDetail(id: any) {
  uni.navigateTo({ url: `/pages/content/article?id=${id}` })
}

onShow(() => {
  load(true)
})
onPullDownRefresh(async () => {
  await load(true)
  uni.stopPullDownRefresh()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.search-row { display: flex; align-items: center; gap: 14rpx; }
.input { background: #fff; border-radius: 12rpx; padding: 16rpx 22rpx; font-size: 27rpx; }
.search-input { flex: 1; }
.search-row button { margin: 0; flex-shrink: 0; }
.tabs { margin-top: 20rpx; white-space: nowrap; }
.tabs-inner { display: inline-flex; gap: 16rpx; }
.tab { padding: 10rpx 28rpx; border-radius: 32rpx; background: #fff; color: #5f7375; font-size: 26rpx; flex-shrink: 0; }
.tab.active { background: #0aa59c; color: #fff; font-weight: 600; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 24rpx; }
.mt8 { margin-top: 10rpx; }
.article-card { margin-top: 20rpx; background: #fff; border-radius: 16rpx; padding: 26rpx 28rpx; display: flex; gap: 20rpx; }
.article-main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.article-title-row { display: flex; align-items: flex-start; gap: 10rpx; }
.top-tag { font-size: 20rpx; color: #f56c6c; background: #fef0f0; padding: 2rpx 10rpx; border-radius: 6rpx; flex-shrink: 0; margin-top: 4rpx; }
.article-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; line-height: 1.45; }
.summary { margin-top: 10rpx; font-size: 25rpx; color: #5f7375; line-height: 1.55; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.meta { margin-top: 14rpx; display: flex; flex-wrap: wrap; gap: 16rpx; font-size: 22rpx; color: #8fa2a3; align-items: center; }
.meta-tag { color: #0aa59c; background: #e8f8f7; padding: 2rpx 10rpx; border-radius: 6rpx; }
.cover { width: 190rpx; height: 130rpx; border-radius: 12rpx; flex-shrink: 0; background: #f2f8f8; }
.more-wrap { margin-top: 28rpx; display: flex; justify-content: center; }
.more-end { margin-top: 28rpx; text-align: center; font-size: 23rpx; color: #a9b8b9; }
</style>
