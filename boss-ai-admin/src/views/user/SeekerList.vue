<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="昵称/手机/编号" @keyup.enter="search" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.userStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="实名">
          <el-select v-model="query.realNameStatus" clearable placeholder="全部">
            <el-option v-for="o in opt.realNameStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="城市"><el-input v-model="query.cityCode" clearable placeholder="城市编码" style="width: 110px" /></el-form-item>
        <el-form-item label="注册时间">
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
    <div class="toolbar">
      <span class="muted">共 {{ total }} 条</span>
      <el-button v-if="store.hasPerm('user:seeker:export')" :loading="exporting" @click="onExport">导出 Excel</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="userNo" label="用户编号" width="150" />
      <el-table-column prop="nickname" label="昵称" min-width="110" />
      <el-table-column prop="phone" label="手机" width="120" />
      <el-table-column label="性别" width="70"><template #default="{ row }"><StatusTag :options="opt.gender" :value="row.gender" /></template></el-table-column>
      <el-table-column label="实名" width="90"><template #default="{ row }"><StatusTag :options="opt.realNameStatus" :value="row.realNameStatus" /></template></el-table-column>
      <el-table-column label="状态" width="80"><template #default="{ row }"><StatusTag :options="opt.userStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="cityCode" label="城市" width="80" />
      <el-table-column prop="jobStatus" label="求职状态" width="90" />
      <el-table-column label="注册时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('user:seeker:detail')" link type="primary" @click="openDetail(row.id)">详情</el-button>
          <el-button v-if="store.hasPerm('user:seeker:status')" link type="warning" @click="openStatus(row)">改状态</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="求职者详情" size="60%">
    <div v-if="detail" v-loading="detailLoading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="ID">{{ detail.user?.id }}</el-descriptions-item>
        <el-descriptions-item label="用户编号">{{ detail.user?.userNo }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ detail.user?.nickname }}</el-descriptions-item>
        <el-descriptions-item label="手机">{{ detail.user?.phone }}</el-descriptions-item>
        <el-descriptions-item label="性别"><StatusTag :options="opt.gender" :value="detail.user?.gender" /></el-descriptions-item>
        <el-descriptions-item label="实名"><StatusTag :options="opt.realNameStatus" :value="detail.user?.realNameStatus" /></el-descriptions-item>
        <el-descriptions-item label="状态"><StatusTag :options="opt.userStatus" :value="detail.user?.status" /></el-descriptions-item>
        <el-descriptions-item label="封禁至">{{ detail.user?.banUntil || '-' }}</el-descriptions-item>
        <el-descriptions-item label="注册渠道">{{ detail.user?.registerChannel || '-' }}</el-descriptions-item>
        <el-descriptions-item label="注册时间">{{ detail.user?.createdAt }}</el-descriptions-item>
        <el-descriptions-item label="最近登录">{{ detail.user?.lastLoginAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="最近活跃">{{ detail.user?.lastActiveAt || '-' }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">统计</div>
      <el-descriptions :column="4" border size="small">
        <el-descriptions-item label="投递数">{{ detail.stats?.applicationCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="会话数">{{ detail.stats?.conversationCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="被举报数">{{ detail.stats?.reportCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="处罚数">{{ detail.stats?.punishmentCount ?? 0 }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">求职资料</div>
      <pre class="pre-box">{{ JSON.stringify(detail.profile || {}, null, 2) }}</pre>

      <div class="section-title">简历（{{ (detail.resumes || []).length }}）</div>
      <el-table :data="detail.resumes || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="120" />
        <el-table-column prop="completeness" label="完整度" width="80" />
        <el-table-column label="公开" width="80"><template #default="{ row }"><StatusTag :options="opt.resumeOpen" :value="row.isOpen" /></template></el-table-column>
        <el-table-column prop="topUntil" label="置顶至" width="150" />
        <el-table-column prop="updatedAt" label="更新时间" width="150" />
      </el-table>

      <div class="section-title">处罚记录（{{ (detail.punishments || []).length }}）</div>
      <el-table :data="detail.punishments || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="类型" width="90"><template #default="{ row }"><StatusTag :options="opt.punishType" :value="row.punishType" /></template></el-table-column>
        <el-table-column prop="reason" label="原因" min-width="150" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.punishStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="startAt" label="开始时间" width="150" />
        <el-table-column prop="endAt" label="结束时间" width="150" />
      </el-table>
    </div>
  </el-drawer>

  <el-drawer append-to-body v-model="statusVisible" title="修改求职者状态" size="440px">
    <el-form label-width="90px">
      <el-form-item label="状态">
        <el-select v-model="statusForm.status" style="width: 100%">
          <el-option v-for="o in opt.userStatus" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="Number(statusForm.status) === 1" label="封禁至">
        <el-date-picker v-model="statusForm.banUntil" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="留空表示永久" style="width: 100%" />
      </el-form-item>
      <el-form-item label="原因"><el-input v-model="statusForm.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="statusVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitStatus">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { saveBlobResponse } from '@/api/http'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.user.seekers(p))

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

async function openDetail(id: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await adminApi.user.seekerDetail(id)
  } finally {
    detailLoading.value = false
  }
}

const statusVisible = ref(false)
const saving = ref(false)
const statusTarget = ref<any>(null)
const statusForm = reactive<any>({ status: 0, reason: '', banUntil: '' })

function openStatus(row: any) {
  statusTarget.value = row
  statusForm.status = row.status
  statusForm.reason = ''
  statusForm.banUntil = row.banUntil || ''
  statusVisible.value = true
}

async function submitStatus() {
  saving.value = true
  try {
    const body: any = { status: statusForm.status }
    if (statusForm.reason) body.reason = statusForm.reason
    if (Number(statusForm.status) === 1 && statusForm.banUntil) body.banUntil = statusForm.banUntil
    await adminApi.user.seekerStatus(statusTarget.value.id, body)
    ElMessage.success('操作成功')
    statusVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

const exporting = ref(false)
async function onExport() {
  exporting.value = true
  try {
    const res: any = await adminApi.user.seekerExport({
      keyword: query.keyword,
      status: query.status,
      realNameStatus: query.realNameStatus,
      cityCode: query.cityCode,
      startDate: query.startDate,
      endDate: query.endDate
    })
    saveBlobResponse(res, `求职者导出_${Date.now()}.xlsx`)
    ElMessage.success('已导出 Excel（默认脱敏）')
  } finally {
    exporting.value = false
  }
}
</script>
