<template>
  <div class="page-card">
    <el-card>
      <div class="head">
        <h2 style="margin: 0">职场资讯</h2>
        <div class="filters">
          <el-select v-model="category" placeholder="全部分类" clearable style="width: 150px" @change="onSearch">
            <el-option label="全部" value="" />
            <el-option label="资讯" value="news" />
            <el-option label="求职指南" value="guide" />
            <el-option label="政策解读" value="policy" />
          </el-select>
          <el-input v-model="keyword" placeholder="搜索文章标题" clearable style="width: 220px" @keyup.enter="onSearch" @clear="onSearch" />
          <el-button type="primary" @click="onSearch">搜索</el-button>
        </div>
      </div>

      <div v-loading="loading">
        <el-empty v-if="!loading && list.length === 0" description="暂无文章" />
        <div v-for="a in list" :key="a.id" class="article-row" @click="goDetail(a.id)">
          <div class="article-main">
            <div class="article-title">
              <el-tag v-if="a.isTop === 1" size="small" type="danger">置顶</el-tag>
              <span>{{ a.title }}</span>
            </div>
            <div class="summary">{{ a.summary || '' }}</div>
            <div class="meta">
              <span v-if="a.category">{{ categoryText(a.category) }}</span>
              <span v-if="a.author">{{ a.author }}</span>
              <span>{{ shortTime(a.publishedAt || a.createdAt) }}</span>
              <span>阅读 {{ a.viewCount ?? 0 }}</span>
            </div>
          </div>
          <el-image v-if="a.coverUrl" :src="a.coverUrl" fit="cover" class="cover" />
        </div>
        <el-pagination
          v-if="total > 0"
          background
          layout="prev, pager, next, total"
          :total="total"
          :page-size="pageSize"
          :current-page="page"
          style="margin-top: 16px; justify-content: flex-end"
          @current-change="onPage"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { contentApi } from '@/api'

const router = useRouter()
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const category = ref('')
const keyword = ref('')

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
    const res = await contentApi.articles({
      pageNum: page.value,
      pageSize,
      category: category.value || undefined,
      keyword: keyword.value.trim() || undefined
    })
    list.value = (res && res.list) || []
    total.value = Number((res && res.total) || 0)
  } catch {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}
function onSearch() {
  page.value = 1
  load()
}
function onPage(p: number) {
  page.value = p
  load()
}
function goDetail(id: string) {
  router.push(`/articles/${id}`)
}
onMounted(load)
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }
.filters { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.article-row { display: flex; gap: 16px; justify-content: space-between; padding: 16px 4px; border-bottom: 1px solid #edf4f4; cursor: pointer; }
.article-main { flex: 1; min-width: 0; }
.article-title { font-size: 16px; font-weight: 600; display: flex; align-items: center; gap: 8px; }
.summary { color: #5f7375; font-size: 13px; margin-top: 6px; line-height: 1.6; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.meta { color: #8fa2a3; font-size: 12px; margin-top: 8px; display: flex; gap: 14px; flex-wrap: wrap; }
.cover { width: 150px; height: 96px; border-radius: 8px; flex-shrink: 0; }
</style>
