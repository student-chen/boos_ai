<template>
  <div class="page-card">
    <el-card style="margin-bottom: 16px">
      <div class="stat-row">
        <div class="stat"><div class="num">{{ overview.onlineCount ?? '-' }} / {{ overview.onlineLimit ?? '-' }}</div><div class="lbl">在线职位 / 上限</div></div>
        <div class="stat"><div class="num">{{ overview.pendingCount ?? 0 }}</div><div class="lbl">待审核</div></div>
        <div class="stat"><div class="num">{{ overview.totalView ?? 0 }}</div><div class="lbl">累计浏览</div></div>
        <div class="stat"><div class="num">{{ overview.totalFavorite ?? 0 }}</div><div class="lbl">累计收藏</div></div>
        <div class="stat"><div class="num">{{ overview.totalApply ?? 0 }}</div><div class="lbl">累计投递</div></div>
        <div class="stat"><div class="num">{{ quota.canRefreshFree ? '可用' : '已用完' }}</div><div class="lbl">今日免费刷新（已用 {{ quota.refreshUsedToday ?? 0 }} 次）</div></div>
      </div>
    </el-card>

    <el-card>
      <div class="toolbar">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="search">
          <el-option v-for="(txt, key) in statusMap" :key="key" :label="txt" :value="Number(key)" />
        </el-select>
        <el-select v-model="query.scope" style="width: 130px" @change="search">
          <el-option label="我发布的" value="mine" />
          <el-option label="全公司" value="company" />
        </el-select>
        <el-select v-model="query.categoryId" placeholder="全部分类" clearable filterable style="width: 180px" @change="search">
          <el-option-group v-for="g in categories" :key="g.id" :label="g.name">
            <el-option v-for="c in g.children || []" :key="c.id" :label="c.name" :value="c.id" />
          </el-option-group>
        </el-select>
        <el-input v-model="query.keyword" placeholder="职位名称" clearable style="width: 200px" @keyup.enter="search" />
        <el-button @click="search">查询</el-button>
        <div style="flex: 1" />
        <el-button type="primary" @click="$router.push('/recruiter/jobs/new')">发布职位</el-button>
      </div>

      <el-table :data="list" v-loading="loading" style="margin-top: 14px">
        <el-table-column label="职位" min-width="200">
          <template #default="{ row }">
            <div style="font-weight: 600">{{ row.title }}</div>
            <div style="color: #8fa2a3; font-size: 12px">{{ row.categoryName }} · {{ row.jobNo }}</div>
          </template>
        </el-table-column>
        <el-table-column label="薪资" width="140">
          <template #default="{ row }">{{ salaryText(row) }}</template>
        </el-table-column>
        <el-table-column label="城市" width="90">
          <template #default="{ row }">{{ cityName(row.cityCode) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="jobStatusTag(row.status)" size="small">{{ row.expired && row.status === 2 ? '已过期' : jobStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="浏览/收藏/投递" width="130">
          <template #default="{ row }">{{ row.viewCount }} / {{ row.favoriteCount }} / {{ row.applyCount }}</template>
        </el-table-column>
        <el-table-column label="刷新时间" width="150">
          <template #default="{ row }">{{ (row.refreshAt || row.updatedAt || '').replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="300" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status !== 5" link type="primary" size="small" @click="$router.push(`/recruiter/jobs/${row.id}/edit`)">编辑</el-button>
            <el-button v-if="[0, 3, 4, 6].includes(row.status)" link type="success" size="small" @click="doAction(row, 'submit', row.status === 0 ? '提交审核' : '重新提交审核')">{{ row.status === 0 ? '提交审核' : '重新提交审核' }}</el-button>
            <el-button v-if="row.status === 2" link type="warning" size="small" @click="doAction(row, 'refresh', '刷新')">刷新</el-button>
            <el-button v-if="row.status === 2" link type="info" size="small" @click="doAction(row, 'offline', '下线')">下线</el-button>
            <el-button v-if="[1, 2, 4].includes(row.status)" link type="info" size="small" @click="doAction(row, 'close', '关闭')">关闭</el-button>
            <el-button link size="small" type="primary" @click="$router.push(`/recruiter/jobs/${row.id}`)">数据详情</el-button>
            <el-button link size="small" @click="doAction(row, 'copy', '复制')">复制</el-button>
            <el-button v-if="[0, 5].includes(row.status)" link type="danger" size="small" @click="removeJob(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination v-if="total > 0" background layout="prev, pager, next, total" :total="total" :page-size="query.pageSize" :current-page="query.pageNum" style="margin-top: 16px; justify-content: flex-end" @current-change="(p:number) => { query.pageNum = p; load() }" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { jobApi } from '@/api'
import { cityName, jobStatusTag, jobStatusText, salaryText } from '@/utils/job'

const statusMap: Record<number, string> = { 0: '草稿', 1: '待审核', 2: '招聘中', 3: '审核驳回', 4: '已下线', 5: '已关闭', 6: '已过期' }

const query = reactive<any>({ status: undefined, scope: 'mine', categoryId: undefined, keyword: '', pageNum: 1, pageSize: 10 })
const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const categories = ref<any[]>([])
const overview = ref<any>({})
const quota = ref<any>({})

async function load() {
  loading.value = true
  try {
    const params: any = { ...query }
    if (params.status === undefined || params.status === null || params.status === '') delete params.status
    if (!params.categoryId) delete params.categoryId
    if (!params.keyword) delete params.keyword
    const res = await jobApi.recruiterJobs(params)
    list.value = res.list || []
    total.value = Number(res.total) || 0
  } finally {
    loading.value = false
  }
}
async function loadStats() {
  const [ov, q] = await Promise.all([jobApi.overview(), jobApi.quota()])
  overview.value = ov || {}
  quota.value = q || {}
}
function search() {
  query.pageNum = 1
  load()
}
async function doAction(row: any, action: string, label: string) {
  try {
    await ElMessageBox.confirm(`确定对「${row.title}」执行${label}操作？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await jobApi.action(row.id, action)
    ElMessage.success(`${label}成功`)
    await load()
    await loadStats()
  } catch {
    /* 已 toast */
  }
}
async function removeJob(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.title}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await jobApi.deleteJob(row.id)
  ElMessage.success('已删除')
  await load()
  await loadStats()
}

onMounted(() => {
  jobApi.categories().then((r) => (categories.value = r || [])).catch(() => {})
  load()
  loadStats()
})
</script>

<style scoped>
.stat-row { display: grid; grid-template-columns: repeat(6, 1fr); gap: 12px; }
.stat { background: #f2f8f8; border-radius: 8px; padding: 14px; text-align: center; }
.num { font-size: 20px; font-weight: 700; color: #1f2d2f; }
.lbl { font-size: 12px; color: #8fa2a3; margin-top: 6px; }
.toolbar { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; }
</style>
