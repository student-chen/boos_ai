<template>
  <view class="page">
    <view v-if="loading && !article" class="card tip">加载中...</view>
    <view v-else-if="!article" class="card tip">
      <text class="tip-title">文章不存在或已下线</text>
      <button size="mini" class="mt" @click="goBack">返回</button>
    </view>

    <template v-else>
      <view class="card">
        <text class="title">{{ article.title }}</text>
        <view class="meta">
          <text v-if="article.category" class="meta-tag">{{ articleCategoryText(article.category) }}</text>
          <text v-if="article.author">{{ article.author }}</text>
          <text v-if="article.publishedAt || article.createdAt">{{ shortTime(article.publishedAt || article.createdAt) }}</text>
          <text>阅读 {{ article.viewCount ?? 0 }}</text>
        </view>
        <image v-if="article.coverUrl" :src="article.coverUrl" class="cover" mode="aspectFill" />
        <view class="content">
          <rich-text v-if="safeContent" :nodes="safeContent" />
          <text v-else class="muted">暂无正文内容</text>
        </view>
      </view>

      <view class="action-row">
        <button size="mini" plain @click="goArticles">更多资讯</button>
        <button size="mini" primary @click="goBack">返回上一页</button>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { contentApi } from '@/api/content'
import { articleCategoryText, sanitizeHtml, shortTime } from '@/utils/content'

const id = ref('')
const loading = ref(false)
const article = ref<any>(null)
const safeContent = computed(() => sanitizeHtml(article.value?.content || ''))

async function load() {
  if (!id.value) return
  loading.value = true
  try {
    article.value = await contentApi.articleDetail(id.value)
    if (article.value?.title) {
      uni.setNavigationBarTitle({ title: String(article.value.title).slice(0, 16) })
    }
  } catch {
    article.value = null
  } finally {
    loading.value = false
  }
}

function goBack() {
  const pages = getCurrentPages()
  if (pages && pages.length > 1) {
    uni.navigateBack()
  } else {
    uni.navigateTo({ url: '/pages/content/articles' })
  }
}
function goArticles() {
  uni.navigateTo({ url: '/pages/content/articles' })
}

onLoad((options: any) => {
  id.value = String(options?.id || '')
  load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 32rpx 28rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.muted { color: #8fa2a3; font-size: 26rpx; }
.title { display: block; font-size: 36rpx; font-weight: 700; color: #1f2d2f; line-height: 1.45; }
.meta { margin-top: 16rpx; display: flex; flex-wrap: wrap; gap: 16rpx; font-size: 23rpx; color: #8fa2a3; align-items: center; }
.meta-tag { color: #0aa59c; background: #e8f8f7; padding: 2rpx 12rpx; border-radius: 6rpx; }
.cover { margin-top: 22rpx; width: 100%; height: 340rpx; border-radius: 12rpx; background: #f2f8f8; }
.content { margin-top: 24rpx; padding-top: 24rpx; border-top: 1rpx solid #edf4f4; font-size: 29rpx; color: #1f2d2f; line-height: 1.85; word-break: break-word; }
.action-row { margin-top: 28rpx; display: flex; gap: 16rpx; }
.action-row button { flex: 1; margin: 0; }
</style>
