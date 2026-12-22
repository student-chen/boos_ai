<template>
  <div>
    <el-card>
      <div class="filter-bar">
        <el-form inline @submit.prevent="load">
          <el-form-item label="开始日期"><el-date-picker v-model="query.startDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
          <el-form-item label="结束日期"><el-date-picker v-model="query.endDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
          <el-form-item label="指标">
            <el-select v-model="selectedMetrics" multiple collapse-tags placeholder="全部指标" style="width: 280px">
              <el-option v-for="m in metricOptions" :key="m.key" :value="m.key" :label="m.name" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="loading" @click="load">查询</el-button>
            <el-button v-if="store.hasPerm('stat:export')" :loading="exporting" @click="onExport">导出 Excel</el-button>
          </el-form-item>
        </el-form>
      </div>

      <div class="muted mb8">
        当前区间：{{ data?.startDate || '-' }} ~ {{ data?.endDate || '-' }}；对比区间：{{ data?.prevStartDate || '-' }} ~ {{ data?.prevEndDate || '-' }}
      </div>
      <div class="stat-cards">
        <div v-for="m in data?.metrics || []" :key="m.key" class="stat-card">
          <div class="label">{{ m.name }}</div>
          <div class="value">{{ formatMetric(m.key, m.value) }}</div>
          <div class="sub">
            上期 {{ formatMetric(m.key, m.previous) }} ·
            <span :style="{ color: Number(m.change) >= 0 ? '#67c23a' : '#f56c6c' }">
              {{ Number(m.change) >= 0 ? '+' : '' }}{{ m.change ?? 0 }}
              <template v-if="m.growthRate !== null && m.growthRate !== undefined">（{{ Number(m.growthRate).toFixed(2) }}%）</template>
            </span>
          </div>
        </div>
      </div>
    </el-card>

    <el-card class="mt12">
      <template #header><span class="page-title">每日明细</span></template>
      <el-table :data="data?.series || []" v-loading="loading" border size="small" max-height="420">
        <el-table-column prop="date" label="日期" width="110" fixed />
        <el-table-column prop="newUsers" label="新增用户" />
        <el-table-column prop="newJobs" label="新增职位" />
        <el-table-column prop="applications" label="投递数" />
        <el-table-column prop="conversations" label="会话数" />
        <el-table-column label="支付金额"><template #default="{ row }">{{ yuanUnit(row.paidAmount) }}</template></el-table-column>
        <el-table-column prop="orderCount" label="支付订单" />
      </el-table>
    </el-card>

    <el-card class="mt12">
      <template #header><span class="page-title">离线统计表（sys_stat_daily）</span></template>
      <div class="filter-bar">
        <el-form inline @submit.prevent="loadDaily">
          <el-form-item label="指标"><el-input v-model="daily.metricKey" clearable placeholder="如 newUsers" style="width: 150px" /></el-form-item>
          <el-form-item>
            <el-button type="primary" size="small" @click="loadDaily">查询</el-button>
          </el-form-item>
        </el-form>
      </div>
      <el-table :data="dailyList" v-loading="dailyLoading" border size="small">
        <el-table-column prop="statDate" label="统计日期" width="130" />
        <el-table-column prop="metricKey" label="指标键" width="160" />
        <el-table-column prop="metricValue" label="指标值" />
        <el-table-column prop="updatedAt" label="更新时间" width="170" />
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="daily.pageNum" v-model:page-size="daily.pageSize" :total="dailyTotal"
          layout="total, prev, pager, next" @current-change="loadDaily" />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { saveBlobResponse } from '@/api/http'
import { useAdminStore } from '@/stores/admin'
import { yuanUnit } from '@/utils/format'

function fmtDate(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

const metricOptions = [
  { key: 'newUsers', name: '新增用户' },
  { key: 'newJobs', name: '新增职位' },
  { key: 'applications', name: '投递数' },
  { key: 'conversations', name: '会话数' },
  { key: 'paidAmount', name: '支付金额' },
  { key: 'orderCount', name: '支付订单' }
]

const store = useAdminStore()
const end = new Date()
const start = new Date()
start.setDate(start.getDate() - 6)

const loading = ref(false)
const exporting = ref(false)
const query = reactive<any>({ startDate: fmtDate(start), endDate: fmtDate(end) })
const selectedMetrics = ref<string[]>([])
const data = ref<any>(null)

function formatMetric(key: string, v: any): string {
  if (key === 'paidAmount') return yuanUnit(v)
  return String(v ?? 0)
}

async function load() {
  if (!query.startDate || !query.endDate) {
    ElMessage.warning('请选择日期范围')
    return
  }
  loading.value = true
  try {
    const params: any = { startDate: query.startDate, endDate: query.endDate }
    if (selectedMetrics.value.length) params.metrics = selectedMetrics.value.join(',')
    data.value = await adminApi.stat.dashboard(params)
  } finally {
    loading.value = false
  }
}

async function onExport() {
  if (!query.startDate || !query.endDate) {
    ElMessage.warning('请选择日期范围')
    return
  }
  exporting.value = true
  try {
    const params: any = { startDate: query.startDate, endDate: query.endDate }
    if (selectedMetrics.value.length) params.metrics = selectedMetrics.value.join(',')
    const res: any = await adminApi.stat.export(params)
    saveBlobResponse(res, `数据看板_${query.startDate}_${query.endDate}.xlsx`)
    ElMessage.success('已导出')
  } finally {
    exporting.value = false
  }
}

const daily = reactive<any>({ startDate: query.startDate, endDate: query.endDate, metricKey: '', pageNum: 1, pageSize: 10 })
const dailyList = ref<any[]>([])
const dailyTotal = ref(0)
const dailyLoading = ref(false)
async function loadDaily() {
  daily.startDate = query.startDate
  daily.endDate = query.endDate
  dailyLoading.value = true
  try {
    const res: any = await adminApi.stat.daily(daily)
    dailyList.value = (res && res.list) || []
    dailyTotal.value = Number((res && res.total) || 0)
  } finally {
    dailyLoading.value = false
  }
}

onMounted(() => {
  load()
  loadDaily()
})
</script>
