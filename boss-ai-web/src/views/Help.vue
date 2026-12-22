<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <h2 style="margin: 0 0 12px">帮助中心</h2>
      <el-input v-model="keyword" placeholder="输入关键词筛选常见问题" clearable style="max-width: 360px; margin-bottom: 12px" />
      <el-tabs v-if="groups.length" v-model="activeGroup">
        <el-tab-pane v-for="g in groups" :key="g.key" :label="g.label" :name="g.key">
          <el-empty v-if="g.items.length === 0" description="暂无相关问题" :image-size="60" />
          <el-collapse v-else>
            <el-collapse-item v-for="f in g.items" :key="f.id" :title="f.question" :name="String(f.id)">
              <div class="answer">{{ f.answer }}</div>
            </el-collapse-item>
          </el-collapse>
        </el-tab-pane>
      </el-tabs>
      <el-empty v-else-if="!loading" description="暂无常见问题" />
      <div class="more">
        <span class="muted">没有找到答案？</span>
        <el-button link type="primary" @click="$router.push('/me/feedback')">提交意见反馈</el-button>
        <el-button link type="primary" @click="$router.push('/articles')">查看职场资讯</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { contentApi } from '@/api'

const loading = ref(false)
const faqs = ref<any[]>([])
const keyword = ref('')
const activeGroup = ref('all')

const CATEGORY: Record<string, string> = { job: '求职与沟通', company: '企业认证与招聘', pay: '支付与会员', account: '账号与安全', other: '其他' }

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return faqs.value
  return faqs.value.filter((f) => String(f.question || '').toLowerCase().includes(kw) || String(f.answer || '').toLowerCase().includes(kw))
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
  map.forEach((items, key) => out.push({ key, label: CATEGORY[key] || key, items }))
  return out
})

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
onMounted(load)
</script>

<style scoped>
.answer { white-space: pre-wrap; line-height: 1.8; color: #5f7375; }
.more { margin-top: 20px; display: flex; align-items: center; gap: 8px; }
.muted { color: #8fa2a3; font-size: 13px; }
</style>
