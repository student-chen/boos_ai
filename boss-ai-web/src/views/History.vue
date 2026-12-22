<template>
  <div class="page-card">
    <el-card>
      <el-tabs v-model="tab">
        <el-tab-pane label="浏览记录" name="browse">
          <div style="margin-bottom: 12px; text-align: right">
            <el-button size="small" :disabled="hisList.length === 0" @click="clearBrowse">清空浏览记录</el-button>
          </div>
          <div v-loading="hisLoading">
            <el-empty v-if="!hisLoading && hisList.length === 0" description="暂无浏览记录" />
            <div v-for="job in hisList" :key="job.id" class="row" @click="$router.push(`/job/${job.id}`)">
              <div>
                <div>
                  <span class="title">{{ job.title }}</span>
                  <span class="salary">{{ salaryText(job) }}</span>
                  <el-tag v-if="job.expired || (job.status !== undefined && job.status !== 2)" size="small" type="info" style="margin-left: 8px">已失效</el-tag>
                </div>
                <div class="meta">{{ job.companyName }} · {{ cityName(job.cityCode) }} · {{ expText(job.experienceCode) }} · {{ degreeText(job.degreeCode) }}</div>
                <div class="meta" v-if="job.actionAt">浏览于 {{ shortTime(job.actionAt) }}</div>
              </div>
            </div>
            <el-pagination
              v-if="hisTotal > 0"
              background
              layout="prev, pager, next, total"
              :total="hisTotal"
              :page-size="pageSize"
              :current-page="hisPage"
              style="margin-top: 16px; justify-content: flex-end"
              @current-change="(p: number) => { hisPage = p; loadBrowse() }"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="搜索历史" name="search">
          <div style="margin-bottom: 12px; text-align: right">
            <el-button size="small" :disabled="searchList.length === 0" @click="clearSearch">清空搜索历史</el-button>
          </div>
          <div v-loading="searchLoading">
            <el-empty v-if="!searchLoading && searchList.length === 0" description="暂无搜索历史" />
            <div class="kw-wrap">
              <el-tag
                v-for="(h, i) in searchList"
                :key="h.keyword + '-' + i"
                size="large"
                class="kw"
                closable
                @click="goSearch(h.keyword)"
                @close="removeLocal(i)"
              >
                {{ h.keyword }}
                <span class="kw-time" v-if="h.searchedAt">{{ shortTime(h.searchedAt) }}</span>
              </el-tag>
            </div>
            <div class="muted" v-if="searchList.length" style="margin-top: 12px">点击关键词可跳转职位大厅搜索</div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { jobApi, searchApi } from '@/api'
import { cityName, degreeText, expText, salaryText } from '@/utils/job'

const router = useRouter()
const tab = ref<'browse' | 'search'>('browse')

const pageSize = 10
const hisLoading = ref(false)
const hisList = ref<any[]>([])
const hisTotal = ref(0)
const hisPage = ref(1)

const searchLoading = ref(false)
const searchList = ref<any[]>([])

function shortTime(s?: string) {
  return s ? String(s).replace('T', ' ').slice(0, 16) : ''
}

async function loadBrowse() {
  hisLoading.value = true
  try {
    const res = await jobApi.browseHistory({ pageNum: hisPage.value, pageSize })
    hisList.value = (res && res.list) || []
    hisTotal.value = Number((res && res.total) || 0)
  } catch {
    hisList.value = []
    hisTotal.value = 0
  } finally {
    hisLoading.value = false
  }
}
async function loadSearch() {
  searchLoading.value = true
  try {
    const res = await searchApi.history()
    searchList.value = Array.isArray(res) ? res : []
  } catch {
    searchList.value = []
  } finally {
    searchLoading.value = false
  }
}
async function clearBrowse() {
  try {
    await ElMessageBox.confirm('确定清空全部浏览记录？', '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await jobApi.clearBrowseHistory()
    ElMessage.success('浏览记录已清空')
    hisPage.value = 1
    await loadBrowse()
  } catch {
    /* 已 toast */
  }
}
async function clearSearch() {
  try {
    await ElMessageBox.confirm('确定清空全部搜索历史？', '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await searchApi.clearHistory()
    searchList.value = []
    ElMessage.success('搜索历史已清空')
  } catch {
    /* 已 toast */
  }
}
function removeLocal(i: number) {
  searchList.value.splice(i, 1)
}
function goSearch(keyword: string) {
  router.push({ path: '/jobs', query: { keyword } })
}

onMounted(() => {
  loadBrowse()
  loadSearch()
})
watch(tab, (t) => {
  if (t === 'search') loadSearch()
  else loadBrowse()
})
</script>

<style scoped>
.row { display: flex; justify-content: space-between; align-items: center; padding: 14px 4px; border-bottom: 1px solid #edf4f4; cursor: pointer; }
.title { font-weight: 600; font-size: 15px; }
.salary { color: #f56c6c; font-weight: 600; margin-left: 10px; }
.meta { color: #8fa2a3; font-size: 13px; margin-top: 6px; }
.kw-wrap { display: flex; flex-wrap: wrap; gap: 10px; }
.kw { cursor: pointer; }
.kw-time { color: #8fa2a3; font-size: 12px; margin-left: 6px; }
.muted { color: #8fa2a3; font-size: 13px; }
</style>
