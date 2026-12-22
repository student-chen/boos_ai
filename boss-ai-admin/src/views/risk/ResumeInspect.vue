<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="简历标题/昵称/编号" @keyup.enter="search" /></el-form-item>
        <el-form-item label="用户ID"><el-input v-model="query.userId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="被举报">
          <el-select v-model="query.hasReport" clearable placeholder="全部" style="width: 110px">
            <el-option :value="true" label="是" />
            <el-option :value="false" label="否" />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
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
      <el-table-column prop="id" label="简历ID" width="75" />
      <el-table-column prop="title" label="简历标题" min-width="140" />
      <el-table-column prop="nickname" label="用户昵称" width="110" />
      <el-table-column prop="userNo" label="用户编号" width="140" />
      <el-table-column label="手机" width="120"><template #default="{ row }">{{ row.phone || row.phoneCipher || '-' }}</template></el-table-column>
      <el-table-column label="实名" width="85"><template #default="{ row }"><StatusTag :options="opt.realNameStatus" :value="row.realNameStatus" /></template></el-table-column>
      <el-table-column label="用户状态" width="85"><template #default="{ row }"><StatusTag :options="opt.userStatus" :value="row.userStatus" /></template></el-table-column>
      <el-table-column prop="completeness" label="完整度" width="75" />
      <el-table-column label="公开" width="75"><template #default="{ row }"><StatusTag :options="opt.resumeOpen" :value="row.isOpen" /></template></el-table-column>
      <el-table-column prop="reportCount" label="举报数" width="75" />
      <el-table-column prop="viewCount" label="浏览数" width="75" />
      <el-table-column label="置顶至" width="150"><template #default="{ row }">{{ shortTime(row.topUntil) }}</template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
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

const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.job.resumeInspect(p))
</script>
