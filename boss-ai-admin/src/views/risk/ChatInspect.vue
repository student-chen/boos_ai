<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="会话标识/昵称/企业" @keyup.enter="search" /></el-form-item>
        <el-form-item label="用户ID"><el-input v-model="query.userId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="招聘者ID"><el-input v-model="query.recruiterId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="企业ID"><el-input v-model="query.companyId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="被举报">
          <el-select v-model="query.reported" clearable placeholder="全部" style="width: 110px">
            <el-option :value="true" label="是" />
            <el-option :value="false" label="否" />
          </el-select>
        </el-form-item>
        <el-form-item label="最近消息">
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
      <el-table-column prop="id" label="会话ID" width="80" />
      <el-table-column prop="convKey" label="会话标识" min-width="160" show-overflow-tooltip />
      <el-table-column prop="userNickname" label="求职者" width="110" />
      <el-table-column prop="companyName" label="企业" min-width="130" />
      <el-table-column prop="jobId" label="职位ID" width="80" />
      <el-table-column prop="lastMsgPreview" label="最近消息" min-width="180" show-overflow-tooltip />
      <el-table-column label="最近消息时间" width="150"><template #default="{ row }">{{ shortTime(row.lastMsgAt) }}</template></el-table-column>
      <el-table-column label="联系状态" width="90"><template #default="{ row }"><StatusTag :options="opt.contactStatus" :value="row.contactStatus" /></template></el-table-column>
      <el-table-column prop="messageCount" label="消息数" width="80" />
      <el-table-column prop="reportCount" label="举报数" width="80" />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('risk:chat:inspect')" link type="primary" @click="openMessages(row)">查看消息</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="msgVisible" title="聊天记录质检" size="62%">
    <div v-loading="msgLoading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="会话ID">{{ conv?.id }}</el-descriptions-item>
        <el-descriptions-item label="会话标识">{{ conv?.convKey }}</el-descriptions-item>
        <el-descriptions-item label="求职者">{{ conv?.userNickname || '-' }}（ID {{ conv?.userId }}）</el-descriptions-item>
        <el-descriptions-item label="企业">{{ conv?.companyName || '-' }}（ID {{ conv?.companyId }}）</el-descriptions-item>
        <el-descriptions-item label="招聘者ID">{{ conv?.recruiterId }}</el-descriptions-item>
        <el-descriptions-item label="职位ID">{{ conv?.jobId }}</el-descriptions-item>
      </el-descriptions>
      <div class="section-title">消息（{{ messages.length }}）</div>
      <el-table :data="messages" border size="small">
        <el-table-column prop="seq" label="序号" width="70" />
        <el-table-column label="发送方" width="90"><template #default="{ row }"><StatusTag :options="opt.senderRole" :value="row.senderRole" /></template></el-table-column>
        <el-table-column prop="senderId" label="发送者ID" width="90" />
        <el-table-column label="类型" width="90"><template #default="{ row }"><StatusTag :options="opt.msgType" :value="row.msgType" /></template></el-table-column>
        <el-table-column prop="content" label="内容" min-width="220">
          <template #default="{ row }"><span style="white-space: pre-wrap; word-break: break-all">{{ row.content }}</span></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="70" />
        <el-table-column label="时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      </el-table>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.risk.conversations(p))

const msgVisible = ref(false)
const msgLoading = ref(false)
const conv = ref<any>(null)
const messages = ref<any[]>([])

async function openMessages(row: any) {
  msgVisible.value = true
  msgLoading.value = true
  conv.value = row
  messages.value = []
  try {
    const res: any = await adminApi.risk.messages(row.id, { pageSize: 100 })
    conv.value = res?.conversation || row
    messages.value = res?.messages || []
  } finally {
    msgLoading.value = false
  }
}
</script>
