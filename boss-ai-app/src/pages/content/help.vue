<template>
  <view class="page">
    <view class="search-row">
      <input v-model="keyword" class="input search-input" maxlength="50" confirm-type="search" placeholder="输入关键词筛选常见问题" />
      <text v-if="keyword" class="clear-btn" @click="keyword = ''">清空</text>
    </view>

    <scroll-view scroll-x class="tabs" :show-scrollbar="false">
      <view class="tabs-inner">
        <view v-for="g in groups" :key="g.key" :class="['tab', activeGroup === g.key ? 'active' : '']" @click="activeGroup = g.key">{{ g.label }}（{{ g.items.length }}）</view>
      </view>
    </scroll-view>

    <view v-if="loading && !faqs.length" class="card tip">加载中...</view>
    <view v-else-if="!faqs.length" class="card tip">
      <text class="tip-title">暂无常见问题</text>
      <text class="muted small mt8">平台已配置的问题将展示在这里</text>
    </view>
    <view v-else-if="!activeItems.length" class="card tip">
      <text class="tip-title">未找到相关问题</text>
      <text class="muted small mt8">换一个关键词试试，或直接提交意见反馈</text>
    </view>

    <view v-for="f in activeItems" :key="f.id" class="faq-card">
      <view class="faq-head" @click="toggle(f.id)">
        <text class="faq-q">{{ f.question }}</text>
        <text class="faq-arrow">{{ expanded === String(f.id) ? '−' : '+' }}</text>
      </view>
      <view v-if="expanded === String(f.id)" class="faq-body">
        <text class="faq-a">{{ f.answer }}</text>
      </view>
    </view>

    <view class="more-card">
      <text class="muted small">没有找到答案？</text>
      <view class="more-btns">
        <button size="mini" type="primary" plain @click="goFeedback">提交意见反馈</button>
        <button size="mini" plain @click="goArticles">查看职场资讯</button>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { contentApi } from '@/api/content'
import { FAQ_CATEGORIES } from '@/utils/content'

const loading = ref(false)
const faqs = ref<any[]>([])
const keyword = ref('')
const activeGroup = ref('all')
const expanded = ref('')

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return faqs.value
  return faqs.value.filter((f) =>
    String(f.question || '').toLowerCase().includes(kw) || String(f.answer || '').toLowerCase().includes(kw)
  )
})

const groups = computed(() => {
  const map = new Map<string, any[]>()
  for (const f of filtered.value) {
    const c = f.category || 'other'
    if (!map.has(c)) map.set(c, [])
    map.get(c)!.push(f)
  }
  const out: { key: string; label: string; items: any[] }[] = []
  if (filtered.value.length) out.push({ key: 'all', label: '全部', items: filtered.value })
  map.forEach((items, key) => out.push({ key, label: FAQ_CATEGORIES[key] || key, items }))
  return out
})

const activeItems = computed(() => {
  const g = groups.value.find((x) => x.key === activeGroup.value)
  return g ? g.items : groups.value.length ? groups.value[0].items : []
})

function toggle(id: any) {
  const key = String(id)
  expanded.value = expanded.value === key ? '' : key
}

async function load() {
  loading.value = true
  try {
    const res = await contentApi.faqs()
    faqs.value = Array.isArray(res) ? res : []
  } catch {
    faqs.value = []
  } finally {
    loading.value = false
  }
}

function goFeedback() {
  uni.navigateTo({ url: '/pages/account/feedback' })
}
function goArticles() {
  uni.navigateTo({ url: '/pages/content/articles' })
}

onShow(() => {
  load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.search-row { display: flex; align-items: center; gap: 14rpx; }
.input { flex: 1; background: #fff; border-radius: 12rpx; padding: 18rpx 22rpx; font-size: 27rpx; }
.clear-btn { font-size: 25rpx; color: #0aa59c; padding: 0 8rpx; }
.tabs { margin-top: 20rpx; white-space: nowrap; }
.tabs-inner { display: inline-flex; gap: 16rpx; }
.tab { padding: 10rpx 28rpx; border-radius: 32rpx; background: #fff; color: #5f7375; font-size: 25rpx; flex-shrink: 0; }
.tab.active { background: #0aa59c; color: #fff; font-weight: 600; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 24rpx; }
.mt8 { margin-top: 10rpx; }
.faq-card { background: #fff; border-radius: 16rpx; padding: 0 28rpx; margin-top: 18rpx; }
.faq-head { display: flex; justify-content: space-between; align-items: center; padding: 26rpx 0; gap: 20rpx; }
.faq-q { flex: 1; font-size: 28rpx; font-weight: 600; color: #1f2d2f; line-height: 1.5; }
.faq-arrow { font-size: 36rpx; color: #8fa2a3; line-height: 1; flex-shrink: 0; }
.faq-body { padding: 0 0 26rpx; border-top: 1rpx solid #edf4f4; }
.faq-a { display: block; padding-top: 20rpx; font-size: 26rpx; color: #5f7375; line-height: 1.75; white-space: pre-wrap; }
.more-card { margin-top: 28rpx; background: #fff; border-radius: 16rpx; padding: 28rpx; display: flex; flex-direction: column; align-items: center; }
.more-btns { margin-top: 18rpx; display: flex; gap: 16rpx; }
.more-btns button { margin: 0; }
</style>
