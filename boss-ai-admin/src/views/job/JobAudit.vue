<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.jobStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="职位名称" @keyup.enter="search" /></el-form-item>
        <el-form-item label="企业ID"><el-input v-model="query.companyId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="提交时间">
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
      <el-table-column prop="categoryName" label="分类" width="100" />
      <el-table-column label="薪资" width="100"><template #default="{ row }">{{ salaryText(row.salaryMin, row.salaryMax) }}</template></el-table-column>
      <el-table-column prop="cityCode" label="城市" width="80" />
      <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.jobStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="提交时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
          <template v-if="Number(row.status) === 1 && store.hasPerm('job:audit:review')">
            <el-button link type="success" @click="openReview(row, 'approve')">通过</el-button>
            <el-button link type="danger" @click="openReview(row, 'reject')">驳回</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="职位审核详情" size="62%">
    <div v-if="detail" v-loading="detailLoading">
      <div class="section-title">职位信息</div>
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
      </el-descriptions>
      <div class="section-title">职位描述</div>
      <pre class="pre-box">{{ detail.job?.description || '-' }}</pre>

      <div class="section-title">企业与招聘者</div>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="企业">{{ detail.company?.name }}</el-descriptions-item>
        <el-descriptions-item label="企业认证"><StatusTag :options="opt.companyVerifyStatus" :value="detail.company?.verifyStatus" /></el-descriptions-item>
        <el-descriptions-item label="企业状态"><StatusTag :options="opt.companyStatus" :value="detail.company?.status" /></el-descriptions-item>
        <el-descriptions-item label="企业城市">{{ detail.company?.cityCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="招聘者">{{ detail.recruiter?.realName }}</el-descriptions-item>
        <el-descriptions-item label="招聘者认证"><StatusTag :options="opt.recruiterVerifyStatus" :value="detail.recruiter?.verifyStatus" /></el-descriptions-item>
      </el-descriptions>

      <div class="section-title">统计 · 投递 {{ detail.stats?.applicationCount ?? 0 }} / 会话 {{ detail.stats?.conversationCount ?? 0 }}</div>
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

  <el-drawer append-to-body v-model="reviewVisible" :title="reviewMode === 'approve' ? '通过职位审核' : '驳回职位审核'" size="440px">
    <el-form label-width="80px">
      <el-form-item label="职位">{{ reviewTarget?.title }}</el-form-item>
      <el-form-item label="备注">
        <el-input v-model="reviewRemark" type="textarea" :rows="3" :placeholder="reviewMode === 'reject' ? '驳回原因（必填）' : '可选'" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="reviewVisible = false">取消</el-button>
      <el-button :type="reviewMode === 'approve' ? 'primary' : 'danger'" :loading="saving" @click="submitReview">确定</el-button>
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
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.job.audits(p), { status: 1 })

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
async function openDetail(id: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await adminApi.job.auditDetail(id)
  } finally {
    detailLoading.value = false
  }
}

const reviewVisible = ref(false)
const reviewMode = ref<'approve' | 'reject'>('approve')
const reviewTarget = ref<any>(null)
const reviewRemark = ref('')
const saving = ref(false)

function openReview(row: any, mode: 'approve' | 'reject') {
  reviewTarget.value = row
  reviewMode.value = mode
  reviewRemark.value = ''
  reviewVisible.value = true
}

async function submitReview() {
  if (reviewMode.value === 'reject' && !reviewRemark.value.trim()) {
    ElMessage.warning('请填写驳回原因')
    return
  }
  saving.value = true
  try {
    if (reviewMode.value === 'approve') {
      await adminApi.job.approveAudit(reviewTarget.value.id, reviewRemark.value ? { remark: reviewRemark.value } : {})
    } else {
      await adminApi.job.rejectAudit(reviewTarget.value.id, { remark: reviewRemark.value })
    }
    ElMessage.success('操作成功')
    reviewVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
