<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="操作人"><el-input v-model="query.adminName" clearable style="width: 120px" /></el-form-item>
        <el-form-item label="模块"><el-input v-model="query.module" clearable placeholder="如 user / trade" style="width: 120px" /></el-form-item>
        <el-form-item label="结果">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 100px">
            <el-option v-for="o in opt.logStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="时间">
          <el-date-picker v-model="query.startDate" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
          <span style="margin: 0 4px">-</span>
          <el-date-picker v-model="query.endDate" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar"><span class="muted">共 {{ total }} 条</span></div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column type="expand">
        <template #default="{ row }">
          <div style="padding: 8px 16px">
            <div class="section-title" style="margin-top: 0">参数</div>
            <pre class="pre-box">{{ row.params || '-' }}</pre>
            <div class="section-title">异常信息</div>
            <pre class="pre-box">{{ row.errorMsg || '-' }}</pre>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="adminName" label="操作人" width="100" />
      <el-table-column prop="module" label="模块" width="90" />
      <el-table-column prop="action" label="动作" width="150" />
      <el-table-column prop="method" label="方法" width="80" />
      <el-table-column prop="requestUri" label="请求路径" min-width="190" show-overflow-tooltip />
      <el-table-column prop="ip" label="IP" width="120" />
      <el-table-column prop="durationMs" label="耗时(ms)" width="85" />
      <el-table-column label="结果" width="75"><template #default="{ row }"><StatusTag :options="opt.logStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>
</template>

<script setup lang="ts">
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.system.operationLogs(p))
</script>
