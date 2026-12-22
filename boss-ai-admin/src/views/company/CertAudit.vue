<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.auditStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="企业名称" @keyup.enter="search" /></el-form-item>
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
      <el-table-column prop="id" label="审核ID" width="75" />
      <el-table-column prop="companyName" label="企业名称" min-width="160" />
      <el-table-column prop="shortName" label="简称" width="100" />
      <el-table-column prop="industryCode" label="行业" width="90" />
      <el-table-column prop="cityCode" label="城市" width="80" />
      <el-table-column label="审核状态" width="90"><template #default="{ row }"><StatusTag :options="opt.auditStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="企业认证" width="90"><template #default="{ row }"><StatusTag :options="opt.companyVerifyStatus" :value="row.companyVerifyStatus" /></template></el-table-column>
      <el-table-column label="提交时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="审核时间" width="150"><template #default="{ row }">{{ shortTime(row.reviewedAt) }}</template></el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
          <template v-if="Number(row.status) === 1 && store.hasPerm('company:audit:review')">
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

  <el-drawer append-to-body v-model="detailVisible" title="企业认证审核详情" size="60%">
    <div v-if="detail" v-loading="detailLoading">
      <div class="section-title">审核信息</div>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="审核ID">{{ detail.audit?.id }}</el-descriptions-item>
        <el-descriptions-item label="审核状态"><StatusTag :options="opt.auditStatus" :value="detail.audit?.status" /></el-descriptions-item>
        <el-descriptions-item label="审核备注">{{ detail.audit?.remark || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核人ID">{{ detail.audit?.reviewerId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ detail.audit?.createdAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核时间">{{ detail.audit?.reviewedAt || '-' }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">企业信息</div>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="企业名称">{{ detail.company?.name }}</el-descriptions-item>
        <el-descriptions-item label="简称">{{ detail.company?.shortName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="认证状态"><StatusTag :options="opt.companyVerifyStatus" :value="detail.company?.verifyStatus" /></el-descriptions-item>
        <el-descriptions-item label="企业状态"><StatusTag :options="opt.companyStatus" :value="detail.company?.status" /></el-descriptions-item>
        <el-descriptions-item label="行业">{{ detail.company?.industryCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="规模">{{ detail.company?.scaleCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="城市">{{ detail.company?.cityCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="地址">{{ detail.company?.address || '-' }}</el-descriptions-item>
      </el-descriptions>
      <pre class="pre-box mt8">{{ JSON.stringify(detail.company || {}, null, 2) }}</pre>

      <div class="section-title">企业成员（{{ (detail.members || []).length }}）</div>
      <el-table :data="detail.members || []" border size="small">
        <el-table-column prop="userId" label="用户ID" width="80" />
        <el-table-column prop="nickname" label="昵称" min-width="100" />
        <el-table-column prop="phone" label="手机" width="120" />
        <el-table-column label="角色" width="100"><template #default="{ row }"><StatusTag :options="opt.memberRole" :value="row.memberRole" /></template></el-table-column>
        <el-table-column prop="status" label="状态" width="70" />
        <el-table-column prop="joinedAt" label="加入时间" width="150" />
      </el-table>

      <div class="section-title">审核历史（{{ (detail.history || []).length }}）· 职位数 {{ detail.jobCount ?? 0 }}</div>
      <el-table :data="detail.history || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.auditStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" />
        <el-table-column prop="reviewerId" label="审核人" width="80" />
        <el-table-column prop="createdAt" label="提交时间" width="150" />
        <el-table-column prop="reviewedAt" label="审核时间" width="150" />
      </el-table>
    </div>
  </el-drawer>

  <el-drawer append-to-body v-model="reviewVisible" :title="reviewMode === 'approve' ? '通过审核' : '驳回审核'" size="440px">
    <el-form label-width="80px">
      <el-form-item label="企业">{{ reviewTarget?.companyName }}</el-form-item>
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
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.company.audits(p))

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

async function openDetail(id: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await adminApi.company.auditDetail(id)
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
    const body: any = reviewRemark.value ? { remark: reviewRemark.value } : {}
    if (reviewMode.value === 'approve') await adminApi.company.approveAudit(reviewTarget.value.id, body)
    else await adminApi.company.rejectAudit(reviewTarget.value.id, body)
    ElMessage.success('操作成功')
    reviewVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
