<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template v-if="article">
        <el-button link type="primary" @click="$router.back()">← 返回列表</el-button>
        <h2 class="title">{{ article.title }}</h2>
        <div class="meta">
          <span v-if="article.category">{{ categoryText(article.category) }}</span>
          <span v-if="article.author">{{ article.author }}</span>
          <span v-if="article.publishedAt || article.createdAt">{{ shortTime(article.publishedAt || article.createdAt) }}</span>
          <span>阅读 {{ article.viewCount ?? 0 }}</span>
        </div>
        <el-divider />
        <el-image v-if="article.coverUrl" :src="article.coverUrl" fit="cover" class="cover" />
        <div class="content" v-html="article.content || ''"></div>
      </template>
      <el-empty v-else-if="!loading" description="文章不存在或已下线" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { contentApi } from '@/api'

const route = useRoute()
const id = String(route.params.id || '')
const loading = ref(false)
const article = ref<any>(null)

const CATEGORY: Record<string, string> = { news: '资讯', guide: '求职指南', policy: '政策解读' }
function categoryText(c: string) {
  return CATEGORY[c] || c
}
function shortTime(s?: string) {
  return s ? String(s).replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    article.value = await contentApi.articleDetail(id)
  } catch {
    article.value = null
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<style scoped>
.title { margin: 14px 0 8px; }
.meta { color: #8fa2a3; font-size: 13px; display: flex; gap: 14px; flex-wrap: wrap; }
.cover { width: 100%; max-height: 320px; border-radius: 8px; margin-bottom: 16px; }
.content { line-height: 1.9; font-size: 15px; color: #1f2d2f; word-break: break-word; }
.content :deep(img) { max-width: 100%; }
.content :deep(h1), .content :deep(h2), .content :deep(h3) { margin: 18px 0 10px; }
.content :deep(p) { margin: 10px 0; }
</style>
