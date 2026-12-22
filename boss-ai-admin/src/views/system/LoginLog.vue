<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="账号"><el-input v-model="query.username" clearable style="width: 130px" /></el-form-item>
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
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="账号" width="120" />
      <el-table-column prop="ip" label="IP" width="130" />
      <el-table-column prop="ua" label="User-Agent" min-width="220" show-overflow-tooltip />
      <el-table-column label="结果" width="80"><template #default="{ row }"><StatusTag :options="opt.logStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="msg" label="信息" min-width="160" show-overflow-tooltip />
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

const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.system.loginLogs(p))
</script>
