<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="企业名称" @keyup.enter="search" /></el-form-item>
        <el-form-item label="认证">
          <el-select v-model="query.verifyStatus" clearable placeholder="全部">
            <el-option v-for="o in opt.companyVerifyStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.companyStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="行业"><el-input v-model="query.industryCode" clearable style="width: 110px" /></el-form-item>
        <el-form-item label="城市"><el-input v-model="query.cityCode" clearable style="width: 110px" /></el-form-item>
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
      <el-table-column prop="name" label="企业名称" min-width="160" />
      <el-table-column prop="industryCode" label="行业" width="90" />
      <el-table-column prop="scaleCode" label="规模" width="80" />
      <el-table-column prop="cityCode" label="城市" width="80" />
      <el-table-column label="认证" width="90"><template #default="{ row }"><StatusTag :options="opt.companyVerifyStatus" :value="row.verifyStatus" /></template></el-table-column>
      <el-table-column label="状态" width="80"><template #default="{ row }"><StatusTag :options="opt.companyStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="jobCount" label="职位数" width="80" />
      <el-table-column prop="onlineJobCount" label="在线职位" width="85" />
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
          <el-button v-if="store.hasPerm('company:status')" link type="warning" @click="openStatus(row)">启禁用</el-button>
          <el-button v-if="store.hasPerm('company:status')" link type="primary" @click="openVerify(row)">改认证</el-button>
          <el-button v-if="store.hasPerm('company:force-offline')" link type="danger" @click="openOffline(row)">下架职位</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="企业详情" size="62%">
    <div v-if="detail" v-loading="detailLoading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="ID">{{ detail.company?.id }}</el-descriptions-item>
        <el-descriptions-item label="名称">{{ detail.company?.name }}</el-descriptions-item>
        <el-descriptions-item label="简称">{{ detail.company?.shortName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="认证"><StatusTag :options="opt.companyVerifyStatus" :value="detail.company?.verifyStatus" /></el-descriptions-item>
        <el-descriptions-item label="状态"><StatusTag :options="opt.companyStatus" :value="detail.company?.status" /></el-descriptions-item>
        <el-descriptions-item label="行业/规模">{{ detail.company?.industryCode || '-' }} / {{ detail.company?.scaleCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="城市">{{ detail.company?.cityCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="地址">{{ detail.company?.address || '-' }}</el-descriptions-item>
        <el-descriptions-item label="认证备注" :span="2">{{ detail.company?.verifyRemark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-descriptions :column="3" border size="small" class="mt8">
        <el-descriptions-item label="职位总数">{{ detail.stats?.jobCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="在线职位">{{ detail.stats?.onlineJobCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="被举报数">{{ detail.stats?.reportCount ?? 0 }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">成员（{{ (detail.members || []).length }}）</div>
      <el-table :data="detail.members || []" border size="small">
        <el-table-column prop="userId" label="用户ID" width="80" />
        <el-table-column prop="nickname" label="昵称" width="100" />
        <el-table-column prop="realName" label="姓名" width="90" />
        <el-table-column prop="phone" label="手机" width="120" />
        <el-table-column label="角色" width="100"><template #default="{ row }"><StatusTag :options="opt.memberRole" :value="row.memberRole" /></template></el-table-column>
        <el-table-column prop="positionTitle" label="职位" width="100" />
        <el-table-column prop="joinedAt" label="加入时间" width="150" />
      </el-table>

      <div class="section-title">审核记录（{{ (detail.audits || []).length }}）</div>
      <el-table :data="detail.audits || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.auditStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" />
        <el-table-column prop="createdAt" label="提交时间" width="150" />
        <el-table-column prop="reviewedAt" label="审核时间" width="150" />
      </el-table>

      <div class="section-title">职位（{{ (detail.jobs || []).length }}）</div>
      <el-table :data="detail.jobs || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="jobNo" label="编号" width="140" />
        <el-table-column prop="title" label="标题" min-width="130" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.jobStatus" :value="row.status" /></template></el-table-column>
        <el-table-column label="薪资" width="110"><template #default="{ row }">{{ salaryText(row.salaryMin, row.salaryMax) }}</template></el-table-column>
        <el-table-column prop="viewCount" label="浏览" width="70" />
        <el-table-column prop="applyCount" label="投递" width="70" />
        <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      </el-table>
    </div>
  </el-drawer>

  <el-drawer append-to-body v-model="statusVisible" title="企业启禁用" size="420px">
    <el-form label-width="80px">
      <el-form-item label="企业">{{ target?.name }}</el-form-item>
      <el-form-item label="状态">
        <el-select v-model="statusForm.status" style="width: 100%">
          <el-option v-for="o in opt.companyStatus" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="原因"><el-input v-model="statusForm.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="statusVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitStatus">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="verifyVisible" title="调整企业认证" size="420px">
    <el-form label-width="80px">
      <el-form-item label="企业">{{ target?.name }}</el-form-item>
      <el-form-item label="认证状态">
        <el-select v-model="verifyForm.verifyStatus" style="width: 100%">
          <el-option v-for="o in opt.companyVerifyStatus" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="备注"><el-input v-model="verifyForm.remark" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="verifyVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitVerify">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="offlineVisible" title="强制下架企业职位" size="420px">
    <el-form label-width="80px">
      <el-form-item label="企业">{{ target?.name }}</el-form-item>
      <el-form-item label="原因"><el-input v-model="offlineReason" type="textarea" :rows="3" placeholder="必填" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="offlineVisible = false">取消</el-button>
      <el-button type="danger" :loading="saving" @click="submitOffline">确定</el-button>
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
import { salaryText, shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.company.list(p))

const saving = ref(false)
const target = ref<any>(null)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
async function openDetail(id: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await adminApi.company.detail(id)
  } finally {
    detailLoading.value = false
  }
}

const statusVisible = ref(false)
const statusForm = reactive<any>({ status: 0, reason: '' })
function openStatus(row: any) {
  target.value = row
  statusForm.status = row.status
  statusForm.reason = ''
  statusVisible.value = true
}
async function submitStatus() {
  saving.value = true
  try {
    const body: any = { status: Number(statusForm.status) }
    if (statusForm.reason) body.reason = statusForm.reason
    const res: any = await adminApi.company.status(target.value.id, body)
    ElMessage.success(`操作成功${res?.offlineJobs ? `，下架职位 ${res.offlineJobs} 个` : ''}`)
    statusVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

const verifyVisible = ref(false)
const verifyForm = reactive<any>({ verifyStatus: 0, remark: '' })
function openVerify(row: any) {
  target.value = row
  verifyForm.verifyStatus = row.verifyStatus
  verifyForm.remark = ''
  verifyVisible.value = true
}
async function submitVerify() {
  saving.value = true
  try {
    const body: any = { verifyStatus: Number(verifyForm.verifyStatus) }
    if (verifyForm.remark) body.remark = verifyForm.remark
    await adminApi.company.verify(target.value.id, body)
    ElMessage.success('操作成功')
    verifyVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

const offlineVisible = ref(false)
const offlineReason = ref('')
function openOffline(row: any) {
  target.value = row
  offlineReason.value = ''
  offlineVisible.value = true
}
async function submitOffline() {
  if (!offlineReason.value.trim()) {
    ElMessage.warning('请填写原因')
    return
  }
  saving.value = true
  try {
    const res: any = await adminApi.company.forceOfflineJobs(target.value.id, { reason: offlineReason.value })
    ElMessage.success(`已下架职位 ${res?.offlineJobs ?? 0} 个`)
    offlineVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
