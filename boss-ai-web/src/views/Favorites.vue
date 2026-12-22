<template>
  <div class="page-card">
    <el-card>
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="我的收藏" name="favorites">
          <div v-loading="loading">
            <el-empty v-if="!loading && favorites.length === 0" description="还没有收藏职位" />
            <div v-for="job in favorites" :key="job.id" class="row" @click="goDetail(job.id)">
              <div>
                <div>
                  <span class="title">{{ job.title }}</span>
                  <span class="salary">{{ salaryText(job) }}</span>
                  <el-tag v-if="job.expired" size="small" type="info" style="margin-left: 8px">已过期</el-tag>
                  <el-tag v-else-if="job.status !== 2" size="small" type="info" style="margin-left: 8px">已下架</el-tag>
                </div>
                <div class="meta">{{ job.companyName }} · {{ cityName(job.cityCode) }} · {{ expText(job.experienceCode) }} · {{ degreeText(job.degreeCode) }}</div>
              </div>
              <el-button size="small" @click.stop="removeFavorite(job)">取消收藏</el-button>
            </div>
            <el-pagination v-if="favTotal > 0" background layout="prev, pager, next, total" :total="favTotal" :page-size="pageSize" :current-page="favPage" style="margin-top: 16px; justify-content: flex-end" @current-change="(p:number) => { favPage = p; loadFavorites() }" />
          </div>
        </el-tab-pane>
        <el-tab-pane label="浏览历史" name="history">
          <div style="margin-bottom: 12px; text-align: right">
            <el-button size="small" :disabled="history.length === 0" @click="clearHistory">清空历史</el-button>
          </div>
          <div v-loading="loading">
            <el-empty v-if="!loading && history.length === 0" description="暂无浏览记录" />
            <div v-for="job in history" :key="job.id" class="row" @click="goDetail(job.id)">
              <div>
                <div>
                  <span class="title">{{ job.title }}</span>
                  <span class="salary">{{ salaryText(job) }}</span>
                </div>
                <div class="meta">{{ job.companyName }} · {{ cityName(job.cityCode) }} · 浏览于 {{ (job.actionAt || '').replace('T', ' ').slice(0, 16) }}</div>
              </div>
            </div>
            <el-pagination v-if="hisTotal > 0" background layout="prev, pager, next, total" :total="hisTotal" :page-size="pageSize" :current-page="hisPage" style="margin-top: 16px; justify-content: flex-end" @current-change="(p:number) => { hisPage = p; loadHistory() }" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { jobApi } from '@/api'
import { cityName, degreeText, expText, salaryText } from '@/utils/job'

const router = useRouter()
const tab = ref<'favorites' | 'history'>('favorites')
const loading = ref(false)
const pageSize = 10
const favorites = ref<any[]>([])
const favTotal = ref(0)
const favPage = ref(1)
const history = ref<any[]>([])
const hisTotal = ref(0)
const hisPage = ref(1)

async function loadFavorites() {
  loading.value = true
  try {
    const res = await jobApi.favorites({ pageNum: favPage.value, pageSize })
    favorites.value = res.list || []
    favTotal.value = Number(res.total) || 0
  } finally {
    loading.value = false
  }
}
async function loadHistory() {
  loading.value = true
  try {
    const res = await jobApi.browseHistory({ pageNum: hisPage.value, pageSize })
    history.value = res.list || []
    hisTotal.value = Number(res.total) || 0
  } finally {
    loading.value = false
  }
}
function onTab() {
  tab.value === 'favorites' ? loadFavorites() : loadHistory()
}
async function removeFavorite(job: any) {
  try {
    await jobApi.unfavorite(job.id)
    ElMessage.success('已取消收藏')
    await loadFavorites()
  } catch {
    /* 已 toast */
  }
}
async function clearHistory() {
  try {
    await ElMessageBox.confirm('确定清空全部浏览历史？', '提示', { type: 'warning' })
  } catch {
    return
  }
  await jobApi.clearBrowseHistory()
  ElMessage.success('已清空')
  hisPage.value = 1
  await loadHistory()
}
function goDetail(id: string) {
  router.push(`/job/${id}`)
}
onMounted(loadFavorites)
</script>

<style scoped>
.row { display: flex; justify-content: space-between; align-items: center; padding: 14px 4px; border-bottom: 1px solid #edf4f4; cursor: pointer; }
.title { font-weight: 600; font-size: 15px; }
.salary { color: #f56c6c; font-weight: 600; margin-left: 10px; }
.meta { color: #8fa2a3; font-size: 13px; margin-top: 6px; }
</style>
