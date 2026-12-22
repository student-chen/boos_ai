<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="姓名/企业/手机" @keyup.enter="search" /></el-form-item>
        <el-form-item label="认证">
          <el-select v-model="query.verifyStatus" clearable placeholder="全部">
            <el-option v-for="o in opt.recruiterVerifyStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.recruiterStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="企业ID"><el-input v-model="query.companyId" clearable style="width: 100px" /></el-form-item>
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
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="realName" label="姓名" width="100" />
      <el-table-column prop="companyName" label="企业" min-width="150" />
      <el-table-column prop="positionTitle" label="职位" width="110" />
      <el-table-column prop="userNickname" label="账号昵称" width="110" />
      <el-table-column label="手机" width="120"><template #default="{ row }">{{ row.phone || row.phoneCipher || '-' }}</template></el-table-column>
      <el-table-column label="认证" width="90"><template #default="{ row }"><StatusTag :options="opt.recruiterVerifyStatus" :value="row.verifyStatus" /></template></el-table-column>
      <el-table-column label="状态" width="80"><template #default="{ row }"><StatusTag :options="opt.recruiterStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
          <el-button v-if="store.hasPerm('user:recruiter:status')" link type="warning" @click="openStatus(row)">改状态</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="招聘者详情" size="50%">
    <div v-if="detail" v-loading="detailLoading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="ID">{{ detail.recruiter?.id }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ detail.recruiter?.realName }}</el-descriptions-item>
        <el-descriptions-item label="职位">{{ detail.recruiter?.positionTitle || '-' }}</el-descriptions-item>
        <el-descriptions-item label="工作邮箱">{{ detail.recruiter?.workEmail || '-' }}</el-descriptions-item>
        <el-descriptions-item label="所属企业">{{ detail.recruiter?.companyName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="企业认证"><StatusTag :options="opt.companyVerifyStatus" :value="detail.recruiter?.companyVerifyStatus" /></el-descriptions-item>
        <el-descriptions-item label="账号昵称">{{ detail.recruiter?.userNickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="手机">{{ detail.recruiter?.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="认证状态"><StatusTag :options="opt.recruiterVerifyStatus" :value="detail.recruiter?.verifyStatus" /></el-descriptions-item>
        <el-descriptions-item label="账号状态"><StatusTag :options="opt.recruiterStatus" :value="detail.recruiter?.status" /></el-descriptions-item>
      </el-descriptions>
      <div class="section-title">统计</div>
      <el-descriptions :column="3" border size="small">
        <el-descriptions-item label="职位数">{{ detail.stats?.jobCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="在线职位">{{ detail.stats?.onlineJobCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="会话数">{{ detail.stats?.conversationCount ?? 0 }}</el-descriptions-item>
      </el-descriptions>
      <div class="section-title">原始数据</div>
      <pre class="pre-box">{{ JSON.stringify(detail.recruiter || {}, null, 2) }}</pre>
    </div>
  </el-drawer>

  <el-drawer append-to-body v-model="statusVisible" title="修改招聘者状态" size="420px">
    <el-form label-width="90px">
      <el-form-item label="状态">
        <el-select v-model="form.status" style="width: 100%">
          <el-option v-for="o in opt.recruiterStatus" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="原因"><el-input v-model="form.reason" type="textarea" :rows="3" /></el-form-item>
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
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.user.recruiters(p))

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

async function openDetail(id: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await adminApi.user.recruiterDetail(id)
  } finally {
    detailLoading.value = false
  }
}

const statusVisible = ref(false)
const saving = ref(false)
const target = ref<any>(null)
const form = reactive<any>({ status: 0, reason: '' })

function openStatus(row: any) {
  target.value = row
  form.status = row.status
  form.reason = ''
  statusVisible.value = true
}

async function submitStatus() {
  saving.value = true
  try {
    const body: any = { status: form.status }
    if (form.reason) body.reason = form.reason
    await adminApi.user.recruiterStatus(target.value.id, body)
    ElMessage.success('操作成功')
    statusVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
