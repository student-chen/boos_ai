<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="职位名称" @keyup.enter="search" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.jobStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="企业ID"><el-input v-model="query.companyId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="城市"><el-input v-model="query.cityCode" clearable style="width: 110px" /></el-form-item>
        <el-form-item label="分类ID"><el-input v-model="query.categoryId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="置顶">
          <el-select v-model="query.top" clearable placeholder="全部" style="width: 110px">
            <el-option :value="true" label="已置顶" />
            <el-option :value="false" label="未置顶" />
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
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="jobNo" label="职位编号" width="140" />
      <el-table-column prop="title" label="职位名称" min-width="140" />
      <el-table-column prop="companyName" label="企业" min-width="140" />
      <el-table-column label="薪资" width="100"><template #default="{ row }">{{ salaryText(row.salaryMin, row.salaryMax) }}</template></el-table-column>
      <el-table-column prop="cityCode" label="城市" width="70" />
      <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.jobStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="viewCount" label="浏览" width="65" />
      <el-table-column prop="chatCount" label="沟通" width="65" />
      <el-table-column prop="applyCount" label="投递" width="65" />
      <el-table-column label="置顶至" width="150"><template #default="{ row }">{{ shortTime(row.topUntil) }}</template></el-table-column>
      <el-table-column label="上线时间" width="150"><template #default="{ row }">{{ shortTime(row.onlineAt) }}</template></el-table-column>
      <el-table-column label="操作" width="270" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
          <el-button v-if="store.hasPerm('job:top')" link type="warning" @click="openTop(row)">{{ row.topUntil ? '改置顶' : '置顶' }}</el-button>
          <el-button v-if="store.hasPerm('job:force')" link type="danger" @click="openOffline(row)">强制下架</el-button>
          <el-button v-if="store.hasPerm('job:force')" link type="success" @click="openRestore(row)">恢复</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="职位详情" size="62%">
    <div v-if="detail" v-loading="detailLoading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="职位ID">{{ detail.job?.id }}</el-descriptions-item>
        <el-descriptions-item label="职位编号">{{ detail.job?.jobNo }}</el-descriptions-item>
        <el-descriptions-item label="职位名称">{{ detail.job?.title }}</el-descriptions-item>
        <el-descriptions-item label="状态"><StatusTag :options="opt.jobStatus" :value="detail.job?.status" /></el-descriptions-item>
        <el-descriptions-item label="薪资">{{ salaryText(detail.job?.salaryMin, detail.job?.salaryMax) }}</el-descriptions-item>
        <el-descriptions-item label="城市">{{ detail.job?.cityCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="经验">{{ labelOf(opt.experience, detail.job?.experienceCode) }}</el-descriptions-item>
        <el-descriptions-item label="学历">{{ labelOf(opt.degree, detail.job?.degreeCode) }}</el-descriptions-item>
        <el-descriptions-item label="职位类型">{{ labelOf(opt.jobType, detail.job?.jobType) }}</el-descriptions-item>
        <el-descriptions-item label="审核备注">{{ detail.job?.auditRemark || '-' }}</el-descriptions-item>
        <el-descriptions-item label="上线时间">{{ detail.job?.onlineAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="过期时间">{{ detail.job?.expireAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="置顶至">{{ detail.job?.topUntil || '-' }}</el-descriptions-item>
        <el-descriptions-item label="加急至">{{ detail.job?.urgentUntil || '-' }}</el-descriptions-item>
        <el-descriptions-item label="浏览/沟通/投递">{{ detail.job?.viewCount ?? 0 }} / {{ detail.job?.chatCount ?? 0 }} / {{ detail.job?.applyCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="企业">{{ detail.company?.name }}</el-descriptions-item>
        <el-descriptions-item label="企业认证"><StatusTag :options="opt.companyVerifyStatus" :value="detail.company?.verifyStatus" /></el-descriptions-item>
        <el-descriptions-item label="招聘者">{{ detail.recruiter?.realName }}</el-descriptions-item>
      </el-descriptions>
      <div class="section-title">职位描述</div>
      <pre class="pre-box">{{ detail.job?.description || '-' }}</pre>

      <div class="section-title">审核日志（{{ (detail.auditLogs || []).length }}）</div>
      <el-table :data="detail.auditLogs || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="action" label="动作" width="110" />
        <el-table-column prop="operatorType" label="操作方" width="80" />
        <el-table-column prop="operatorId" label="操作人" width="80" />
        <el-table-column prop="remark" label="备注" min-width="140" />
        <el-table-column prop="createdAt" label="时间" width="150" />
      </el-table>

      <div class="section-title">举报记录（{{ (detail.reports || []).length }}）</div>
      <el-table :data="detail.reports || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="原因" width="110"><template #default="{ row }"><StatusTag :options="opt.reportReason" :value="row.reasonCode" /></template></el-table-column>
        <el-table-column prop="detail" label="描述" min-width="150" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.reportStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="createdAt" label="时间" width="150" />
      </el-table>
    </div>
  </el-drawer>

  <el-drawer append-to-body v-model="offlineVisible" title="强制下线职位" size="420px">
    <el-form label-width="80px">
      <el-form-item label="职位">{{ target?.title }}</el-form-item>
      <el-form-item label="原因"><el-input v-model="reason" type="textarea" :rows="3" placeholder="必填" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="offlineVisible = false">取消</el-button>
      <el-button type="danger" :loading="saving" @click="submitOffline">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="restoreVisible" title="恢复职位" size="420px">
    <el-form label-width="80px">
      <el-form-item label="职位">{{ target?.title }}</el-form-item>
      <el-form-item label="原因"><el-input v-model="reason" type="textarea" :rows="3" placeholder="可选" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="restoreVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitRestore">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="topVisible" title="设置职位置顶" size="420px">
    <el-form label-width="80px">
      <el-form-item label="职位">{{ target?.title }}</el-form-item>
      <el-form-item label="置顶至">
        <el-date-picker v-model="topUntil" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="留空则取消置顶" style="width: 100%" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="topVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitTop">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { labelOf, opt } from '@/utils/options'
import { salaryText, shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.job.list(p))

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
    detail.value = await adminApi.job.detail(id)
  } finally {
    detailLoading.value = false
  }
}

const offlineVisible = ref(false)
const restoreVisible = ref(false)
const reason = ref('')
function openOffline(row: any) {
  target.value = row
  reason.value = ''
  offlineVisible.value = true
}
function openRestore(row: any) {
  target.value = row
  reason.value = ''
  restoreVisible.value = true
}
async function submitOffline() {
  if (!reason.value.trim()) {
    ElMessage.warning('请填写原因')
    return
  }
  saving.value = true
  try {
    await adminApi.job.forceOffline(target.value.id, { reason: reason.value })
    ElMessage.success('已强制下线')
    offlineVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function submitRestore() {
  saving.value = true
  try {
    await adminApi.job.restore(target.value.id, reason.value ? { reason: reason.value } : {})
    ElMessage.success('已恢复')
    restoreVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

const topVisible = ref(false)
const topUntil = ref('')
function openTop(row: any) {
  target.value = row
  topUntil.value = row.topUntil || ''
  topVisible.value = true
}
async function submitTop() {
  saving.value = true
  try {
    await adminApi.job.top(target.value.id, topUntil.value ? { topUntil: topUntil.value } : {})
    ElMessage.success(topUntil.value ? '已置顶' : '已取消置顶')
    topVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
