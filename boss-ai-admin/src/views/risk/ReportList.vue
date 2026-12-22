<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.reportStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="举报对象">
          <el-select v-model="query.targetType" clearable placeholder="全部">
            <el-option v-for="o in opt.targetType" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因">
          <el-select v-model="query.reasonCode" clearable placeholder="全部">
            <el-option v-for="o in opt.reportReason" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="举报编号/描述" @keyup.enter="search" /></el-form-item>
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
      <el-table-column prop="reportNo" label="举报编号" width="150" />
      <el-table-column label="对象" width="80"><template #default="{ row }"><StatusTag :options="opt.targetType" :value="row.targetType" /></template></el-table-column>
      <el-table-column prop="targetId" label="对象ID" width="80" />
      <el-table-column label="原因" width="110"><template #default="{ row }"><StatusTag :options="opt.reportReason" :value="row.reasonCode" /></template></el-table-column>
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="reporterId" label="举报人" width="80" />
      <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.reportStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="handleAction" label="处理动作" width="140" />
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
          <el-button v-if="store.hasPerm('risk:report:handle') && Number(row.status) === 0" link type="primary" @click="onAccept(row)">受理</el-button>
          <el-button v-if="store.hasPerm('risk:report:handle') && [0, 1].includes(Number(row.status))" link type="warning" @click="openHandle(row)">处理</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="举报详情" size="58%">
    <div v-if="detail" v-loading="detailLoading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="ID">{{ detail.report?.id }}</el-descriptions-item>
        <el-descriptions-item label="举报编号">{{ detail.report?.reportNo }}</el-descriptions-item>
        <el-descriptions-item label="对象类型"><StatusTag :options="opt.targetType" :value="detail.report?.targetType" /></el-descriptions-item>
        <el-descriptions-item label="对象ID">{{ detail.report?.targetId }}</el-descriptions-item>
        <el-descriptions-item label="原因"><StatusTag :options="opt.reportReason" :value="detail.report?.reasonCode" /></el-descriptions-item>
        <el-descriptions-item label="状态"><StatusTag :options="opt.reportStatus" :value="detail.report?.status" /></el-descriptions-item>
        <el-descriptions-item label="举报人ID">{{ detail.report?.reporterId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="处理人ID">{{ detail.report?.handlerId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="处理动作" :span="2">{{ detail.report?.handleAction || '-' }}</el-descriptions-item>
        <el-descriptions-item label="处理结果" :span="2">{{ detail.report?.handleResult || '-' }}</el-descriptions-item>
        <el-descriptions-item label="处理时间">{{ detail.report?.handledAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.report?.createdAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="描述" :span="2">{{ detail.report?.description || '-' }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">举报对象快照</div>
      <pre class="pre-box">{{ JSON.stringify(detail.target || {}, null, 2) }}</pre>

      <div class="section-title">关联处罚（{{ (detail.punishments || []).length }}）</div>
      <el-table :data="detail.punishments || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="userId" label="用户ID" width="80" />
        <el-table-column label="类型" width="90"><template #default="{ row }"><StatusTag :options="opt.punishType" :value="row.punishType" /></template></el-table-column>
        <el-table-column prop="reason" label="原因" min-width="140" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.punishStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="createdAt" label="时间" width="150" />
      </el-table>

      <div class="section-title">对象历史举报（{{ (detail.ownerHistory || []).length }}）</div>
      <el-table :data="detail.ownerHistory || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="reportNo" label="编号" width="150" />
        <el-table-column label="原因" width="110"><template #default="{ row }"><StatusTag :options="opt.reportReason" :value="row.reasonCode" /></template></el-table-column>
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.reportStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="createdAt" label="时间" width="150" />
      </el-table>
    </div>
  </el-drawer>

  <el-drawer append-to-body v-model="handleVisible" title="处理举报" size="500px">
    <el-form label-width="100px">
      <el-form-item label="举报编号">{{ target?.reportNo }}</el-form-item>
      <el-form-item label="处理动作">
        <el-select v-model="handleForm.action" style="width: 100%">
          <el-option v-for="o in opt.handleAction" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="原因"><el-input v-model="handleForm.reason" type="textarea" :rows="3" /></el-form-item>
      <el-form-item v-if="['MUTE', 'RESTRICT', 'BAN_USER'].includes(handleForm.action)" label="时长(小时)">
        <el-input-number v-model="handleForm.durationHours" :min="1" />
      </el-form-item>
      <el-form-item v-if="['MUTE', 'RESTRICT', 'WARNING'].includes(handleForm.action)" label="目标角色">
        <el-select v-model="handleForm.targetRole" clearable placeholder="自动判断" style="width: 100%">
          <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="handleForm.action === 'FORCE_OFFLINE_JOB'" label="职位ID">
        <el-input v-model="handleForm.jobId" placeholder="留空按举报对象" />
      </el-form-item>
      <el-form-item v-if="handleForm.action === 'DISABLE_COMPANY'" label="企业ID">
        <el-input v-model="handleForm.companyId" placeholder="留空按举报对象" />
      </el-form-item>
      <el-form-item label="通知举报人"><el-switch v-model="handleForm.notifyReporter" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="handleVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitHandle">确定</el-button>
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
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.risk.reports(p))

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
async function openDetail(id: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await adminApi.risk.reportDetail(id)
  } finally {
    detailLoading.value = false
  }
}

async function onAccept(row: any) {
  await adminApi.risk.acceptReport(row.id)
  ElMessage.success('已受理')
  load()
}

const handleVisible = ref(false)
const saving = ref(false)
const target = ref<any>(null)
const handleForm = reactive<any>({
  action: 'WARNING', reason: '', durationHours: 72, targetRole: '', jobId: '', companyId: '', notifyReporter: false
})

function openHandle(row: any) {
  target.value = row
  Object.assign(handleForm, {
    action: 'WARNING', reason: '', durationHours: 72, targetRole: '', jobId: '', companyId: '', notifyReporter: false
  })
  handleVisible.value = true
}

async function submitHandle() {
  if (!handleForm.reason) {
    ElMessage.warning('请填写处理原因')
    return
  }
  saving.value = true
  try {
    const body: any = {
      action: String(handleForm.action).toLowerCase(),
      reason: handleForm.reason,
      notifyReporter: !!handleForm.notifyReporter
    }
    if (['MUTE', 'RESTRICT', 'BAN_USER'].includes(handleForm.action)) body.durationHours = Number(handleForm.durationHours)
    if (handleForm.targetRole !== '' && handleForm.targetRole !== null) body.targetRole = Number(handleForm.targetRole)
    if (handleForm.jobId) body.jobId = Number(handleForm.jobId)
    if (handleForm.companyId) body.companyId = Number(handleForm.companyId)
    const res: any = await adminApi.risk.handleReport(target.value.id, body)
    ElMessage.success(res?.punishment ? `已处理，处罚ID ${res.punishment.id}` : '已处理')
    handleVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
