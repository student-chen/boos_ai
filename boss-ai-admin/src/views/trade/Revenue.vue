<template>
  <div>
    <el-card>
      <div class="filter-bar">
        <el-form inline @submit.prevent="load">
          <el-form-item label="开始日期"><el-date-picker v-model="query.startDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
          <el-form-item label="结束日期"><el-date-picker v-model="query.endDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
          <el-form-item label="分组">
            <el-select v-model="query.groupBy" style="width: 120px">
              <el-option value="day" label="按日" />
              <el-option value="month" label="按月" />
              <el-option value="package" label="按套餐" />
              <el-option value="channel" label="按渠道" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="loading" @click="load">查询</el-button>
            <el-button :loading="exporting" @click="onExport">导出 Excel</el-button>
          </el-form-item>
        </el-form>
      </div>

      <div class="stat-cards">
        <div class="stat-card"><div class="label">支付总额</div><div class="value">{{ yuanUnit(report?.totalPaidAmount) }}</div></div>
        <div class="stat-card"><div class="label">支付订单数</div><div class="value">{{ report?.totalOrders ?? 0 }}</div></div>
        <div class="stat-card"><div class="label">退款总额</div><div class="value">{{ yuanUnit(report?.totalRefundAmount) }}</div></div>
        <div class="stat-card"><div class="label">退款笔数</div><div class="value">{{ report?.totalRefunds ?? 0 }}</div></div>
      </div>
      <div class="muted mb8">统计区间：{{ report?.startDate || query.startDate }} ~ {{ report?.endDate || query.endDate }}</div>

      <el-table :data="report?.rows || []" v-loading="loading" border size="small">
        <el-table-column prop="label" label="分组/日期" min-width="140" />
        <el-table-column prop="orderCount" label="订单数" width="110" />
        <el-table-column label="支付金额"><template #default="{ row }">{{ yuanUnit(row.paidAmount) }}（{{ row.paidAmount }} 分）</template></el-table-column>
        <el-table-column label="退款金额"><template #default="{ row }">{{ yuanUnit(row.refundAmount) }}（{{ row.refundAmount }} 分）</template></el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { saveBlobResponse } from '@/api/http'
import { yuanUnit } from '@/utils/format'

function fmtDate(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

const end = new Date()
const start = new Date()
start.setDate(start.getDate() - 29)

const loading = ref(false)
const exporting = ref(false)
const query = reactive<any>({ startDate: fmtDate(start), endDate: fmtDate(end), groupBy: 'day' })
const report = ref<any>(null)

async function load() {
  if (!query.startDate || !query.endDate) {
    ElMessage.warning('请选择日期范围')
    return
  }
  loading.value = true
  try {
    report.value = await adminApi.trade.revenue({ startDate: query.startDate, endDate: query.endDate, groupBy: query.groupBy })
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
    const res: any = await adminApi.trade.revenueExport({ startDate: query.startDate, endDate: query.endDate, groupBy: query.groupBy })
    saveBlobResponse(res, `收入报表_${query.startDate}_${query.endDate}.xlsx`)
    ElMessage.success('已导出')
  } finally {
    exporting.value = false
  }
}

onMounted(load)
</script>
