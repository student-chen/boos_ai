<template>
  <div class="page-card">
    <el-card>
      <div class="search-bar">
        <el-input v-model="query.keyword" placeholder="搜索职位 / 公司 / 分类" clearable style="width: 260px" @keyup.enter="search" />
        <el-select v-model="query.cityCode" placeholder="城市" clearable style="width: 130px" @change="search">
          <el-option v-for="c in cities" :key="c.code" :label="c.name" :value="c.code" />
        </el-select>
        <el-select v-model="query.categoryId" placeholder="职位分类" clearable filterable style="width: 190px" @change="search">
          <el-option-group v-for="g in categories" :key="g.id" :label="g.name">
            <el-option v-for="c in g.children || []" :key="c.id" :label="c.name" :value="c.id" />
          </el-option-group>
        </el-select>
        <el-select v-model="query.pubTime" placeholder="发布时间" clearable style="width: 120px" @change="search">
          <el-option label="24小时内" value="1d" />
          <el-option label="3天内" value="3d" />
          <el-option label="7天内" value="7d" />
          <el-option label="30天内" value="30d" />
        </el-select>
        <el-select v-model="query.sort" style="width: 130px" @change="search">
          <el-option label="综合排序" value="" />
          <el-option label="最新发布" value="latest" />
          <el-option label="薪资最高" value="salary" />
        </el-select>
        <el-button type="primary" @click="search">搜索</el-button>
      </div>
      <div v-if="keywords.length" class="keywords">
        <span>热门：</span>
        <el-tag v-for="k in keywords" :key="k" size="small" class="kw" @click="quickSearch(k)">{{ k }}</el-tag>
      </div>
      <div v-if="history.length" class="keywords">
        <span>最近搜索：</span>
        <el-tag v-for="h in history" :key="h.keyword" size="small" type="info" class="kw" @click="quickSearch(h.keyword)">{{ h.keyword }}</el-tag>
        <el-link type="info" :underline="false" style="font-size: 12px" @click="clearHistory">清空</el-link>
      </div>

      <div v-if="hasAgg" class="agg">
        <div v-if="agg.cities?.length" class="agg-row">
          <span class="agg-label">城市：</span>
          <el-tag
            v-for="c in agg.cities"
            :key="c.code"
            size="small"
            :effect="query.cityCode === c.code ? 'dark' : 'plain'"
            class="kw"
            @click="pickCity(c.code)"
          >{{ c.name }} ({{ c.count }})</el-tag>
        </div>
        <div v-if="agg.salaryRanges?.length" class="agg-row">
          <span class="agg-label">薪资：</span>
          <el-tag
            v-for="s in agg.salaryRanges"
            :key="s.label"
            size="small"
            :effect="query.salaryBand === s.label ? 'dark' : 'plain'"
            class="kw"
            @click="pickSalary(s.label)"
          >{{ s.label }} ({{ s.count }})</el-tag>
        </div>
        <div v-if="agg.experiences?.length" class="agg-row">
          <span class="agg-label">经验：</span>
          <el-tag
            v-for="e in agg.experiences"
            :key="e.code"
            size="small"
            :effect="query.experienceCode === e.code ? 'dark' : 'plain'"
            class="kw"
            @click="pickExperience(e.code)"
          >{{ e.label }} ({{ e.count }})</el-tag>
        </div>
      </div>

      <div v-loading="loading">
        <el-empty v-if="!loading && list.length === 0" description="暂无符合条件的职位" />
        <div v-for="job in list" :key="job.jobId" class="job-card" @click="goDetail(job.jobId)">
          <div class="job-main">
            <div class="job-logo">{{ (job.company?.name || '企').slice(0, 1) }}</div>
            <div class="job-body">
              <div class="job-head">
                <div class="job-title-wrap">
                  <span class="job-title" v-html="job.highlight?.title || job.title" />
                  <span class="salary">{{ job.salaryText }}</span>
                </div>
                <el-button
                  :type="favIds.has(job.jobId) ? 'warning' : 'default'"
                  size="small"
                  plain
                  @click.stop="toggleFavorite(job)"
                >{{ favIds.has(job.jobId) ? '已收藏' : '收藏' }}</el-button>
              </div>
              <div class="job-meta">
                <span>{{ job.cityName || cityText(job.cityCode) }}</span>
                <span v-if="job.districtName">{{ job.districtName }}</span>
                <span v-if="job.businessArea">{{ job.businessArea }}</span>
                <span>{{ job.experienceText }}</span>
                <span>{{ job.degreeText }}</span>
                <span>{{ jobTypeText(job.jobType) }}</span>
                <span v-if="job.distanceKm != null">{{ job.distanceKm }}km</span>
              </div>
              <div class="company-line">
                <span class="company">{{ job.company?.name }}</span>
                <span v-if="job.categoryName" class="cat">{{ job.categoryName }}</span>
                <span v-if="job.recruiter?.name" class="recruiter">
                  {{ job.recruiter.name }}<template v-if="job.recruiter.title"> · {{ job.recruiter.title }}</template>
                  <em v-if="job.recruiter.online" class="online">在线</em>
                </span>
                <span class="time">{{ job.recruiter?.activeText || '' }}</span>
              </div>
              <div v-if="job.tags?.length || job.benefits?.length" class="benefits">
                <el-tag v-for="t in job.tags" :key="'t' + t" size="small" type="warning" effect="light">{{ t }}</el-tag>
                <el-tag v-for="b in job.benefits" :key="b" size="small" type="info" effect="plain">{{ b }}</el-tag>
              </div>
            </div>
          </div>
        </div>
      </div>

      <el-pagination
        v-if="total > 0"
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="query.pageSize"
        :current-page="query.pageNum"
        style="margin-top: 16px; justify-content: flex-end"
        @current-change="onPage"
      />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { jobApi, searchApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { cities, jobTypeText, cityName } from '@/utils/job'

const router = useRouter()
const route = useRoute()
const store = useUserStore()

const query = reactive({
  keyword: (route.query.keyword as string) || '',
  cityCode: (route.query.cityCode as string) || '',
  categoryId: (route.query.categoryId as string) || undefined,
  pubTime: '',
  sort: '',
  salaryBand: '',
  experienceCode: '',
  pageNum: 1,
  pageSize: 10
})
const categories = ref<any[]>([])
const keywords = ref<string[]>([])
const history = ref<any[]>([])
const favIds = ref<Set<string>>(new Set())
const list = ref<any[]>([])
const total = ref(0)
const agg = ref<any>({})
const loading = ref(false)
const hasAgg = computed(() => {
  const a = agg.value || {}
  return !!(a.cities?.length || a.salaryRanges?.length || a.experiences?.length)
})

function cityText(code: string) {
  return cityName(code) + (code && !cities.some((c) => c.code === code) ? `（${code}）` : '')
}

function bandParams(band: string) {
  switch (band) {
    case '10K以下': return { salaryMax: 10000 }
    case '10-20K': return { salaryMin: 10000, salaryMax: 20000 }
    case '20-30K': return { salaryMin: 20000, salaryMax: 30000 }
    case '30-50K': return { salaryMin: 30000, salaryMax: 50000 }
    case '50K以上': return { salaryMin: 50000 }
    default: return {}
  }
}

async function load() {
  loading.value = true
  try {
    const params: any = {
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
    if (query.keyword) params.keyword = query.keyword
    if (query.cityCode) params.cityCode = query.cityCode
    if (query.categoryId) params.categoryId = query.categoryId
    if (query.pubTime) params.pubTime = query.pubTime
    if (query.sort) params.sort = query.sort
    if (query.experienceCode) params.experienceCodes = query.experienceCode
    Object.assign(params, bandParams(query.salaryBand))
    const res = await searchApi.jobs(params)
    list.value = res.list || []
    total.value = Number(res.total) || 0
    agg.value = res.aggregations || {}
    await loadMyHistory()
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}
async function loadMyHistory() {
  if (!store.isLogin) {
    history.value = []
    return
  }
  searchApi.history().then((r) => (history.value = r || [])).catch(() => {})
}
async function clearHistory() {
  try {
    await searchApi.clearHistory()
    history.value = []
  } catch {
    /* 已 toast */
  }
}
async function loadFavIds() {
  if (!store.isLogin) {
    favIds.value = new Set()
    return
  }
  jobApi.favoriteIds().then((r) => (favIds.value = new Set(r || []))).catch(() => {})
}

function search() {
  query.pageNum = 1
  load()
}
function quickSearch(k: string) {
  query.keyword = k
  search()
}
function pickCity(code: string) {
  query.cityCode = query.cityCode === code ? '' : code
  search()
}
function pickSalary(label: string) {
  query.salaryBand = query.salaryBand === label ? '' : label
  search()
}
function pickExperience(code: string) {
  query.experienceCode = query.experienceCode === code ? '' : code
  search()
}
function onPage(p: number) {
  query.pageNum = p
  load()
}
function goDetail(id: string) {
  router.push(`/job/${id}`)
}
async function toggleFavorite(job: any) {
  if (!store.isLogin) {
    ElMessage.warning('请先登录后再收藏')
    await router.push({path: '/login', query: {redirect: route.fullPath}})
    return
  }
  try {
    const id = String(job.jobId)
    if (favIds.value.has(id)) {
      await jobApi.unfavorite(id)
      favIds.value.delete(id)
      favIds.value = new Set(favIds.value)
      ElMessage.success('已取消收藏')
    } else {
      await jobApi.favorite(id)
      favIds.value.add(id)
      favIds.value = new Set(favIds.value)
      ElMessage.success('收藏成功')
    }
  } catch {
    /* 已 toast */
  }
}

onMounted(async () => {
  jobApi.categories().then((r) => (categories.value = r || [])).catch(() => {})
  searchApi.hotWords().then((r) => {
    keywords.value = r || []
    if (!keywords.value.length) jobApi.recommendKeywords().then((k) => (keywords.value = k || [])).catch(() => {})
  }).catch(() => {
    jobApi.recommendKeywords().then((k) => (keywords.value = k || [])).catch(() => {})
  })
  await loadFavIds()
  await load()
})
</script>

<style scoped>
.search-bar {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  padding: 12px;
  margin-bottom: 4px;
  border-radius: 14px;
  background: #f5fafa;
  border: 1px solid #e8f2f2;
}
.keywords { margin-top: 12px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; color: #8fa2a3; font-size: 13px; }
.kw { cursor: pointer; }
.agg { margin-top: 12px; padding: 12px 14px; background: #f3f9f9; border: 1px solid #e9f3f3; border-radius: 12px; display: flex; flex-direction: column; gap: 8px; }
.agg-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 13px; }
.agg-label { color: #7d9294; font-weight: 500; }
.job-card {
  border: 1px solid #e8f1f1;
  border-radius: 16px;
  padding: 18px 20px;
  margin-top: 14px;
  background: #fff;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}
.job-card:hover {
  transform: translateY(-1px);
  border-color: #a9ded9;
  box-shadow: 0 12px 28px rgba(10, 165, 156, 0.1);
}
.job-main { display: flex; align-items: flex-start; gap: 16px; }
.job-logo {
  width: 52px;
  height: 52px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: linear-gradient(135deg, #e8f8f7 0%, #d5f1ef 100%);
  color: #07857f;
  font-size: 21px;
  font-weight: 800;
}
.job-body { flex: 1; min-width: 0; }
.job-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.job-title-wrap { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 12px; min-width: 0; }
.job-title { font-size: 17px; font-weight: 700; color: #143336; }
.job-title :deep(em) { color: #0aa59c; font-style: normal; }
.salary { color: #e88012; font-size: 17px; font-weight: 800; }
.job-meta { margin-top: 10px; color: #5f7375; font-size: 13px; display: flex; gap: 8px 14px; flex-wrap: wrap; }
.company-line { margin-top: 10px; font-size: 13px; color: #1f2d2f; display: flex; gap: 8px 14px; align-items: center; flex-wrap: wrap; }
.company { font-weight: 600; color: #274446; }
.cat { color: #07857f; background: #eefaf9; padding: 2px 9px; border-radius: 6px; font-size: 12px; }
.recruiter { color: #5f7375; }
.online { color: #16a36a; font-style: normal; margin-left: 4px; font-size: 12px; font-weight: 600; }
.time { color: #a9b8b9; font-size: 12px; }
.benefits { margin-top: 12px; display: flex; gap: 6px; flex-wrap: wrap; }
@media (max-width: 640px) {
  .job-card { padding: 14px; }
  .job-logo { width: 42px; height: 42px; border-radius: 12px; font-size: 17px; }
  .job-main { gap: 12px; }
}
</style>
