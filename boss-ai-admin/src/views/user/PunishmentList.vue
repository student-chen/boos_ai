<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="用户ID"><el-input v-model="query.userId" clearable style="width: 100px" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.userRole" clearable placeholder="全部">
            <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="处罚类型">
          <el-select v-model="query.punishType" clearable placeholder="全部">
            <el-option v-for="o in opt.punishType" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.punishStatus" :key="o.value" :value="o.value" :label="o.label" />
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
    <div class="toolbar">
      <span class="muted">共 {{ total }} 条</span>
      <el-button v-if="store.hasPerm('user:punishment:revoke')" type="primary" @click="openCreate">新增处罚</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="userId" label="用户ID" width="80" />
      <el-table-column label="角色" width="80"><template #default="{ row }"><StatusTag :options="opt.userRole" :value="row.userRole" /></template></el-table-column>
      <el-table-column label="类型" width="110"><template #default="{ row }"><StatusTag :options="opt.punishType" :value="row.punishType" /></template></el-table-column>
      <el-table-column prop="reason" label="原因" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.punishStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="开始时间" width="150"><template #default="{ row }">{{ shortTime(row.startAt) }}</template></el-table-column>
      <el-table-column label="结束时间" width="150"><template #default="{ row }">{{ shortTime(row.endAt) }}</template></el-table-column>
      <el-table-column prop="relatedReportId" label="关联举报" width="90" />
      <el-table-column prop="operatorId" label="操作人" width="80" />
      <el-table-column label="撤销时间" width="150"><template #default="{ row }">{{ shortTime(row.revokedAt) }}</template></el-table-column>
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('user:punishment:revoke') && Number(row.status) === 1" link type="warning" @click="openRevoke(row)">撤销</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="createVisible" title="新增处罚" size="460px">
    <el-form label-width="90px">
      <el-form-item label="用户ID"><el-input v-model="createForm.userId" /></el-form-item>
      <el-form-item label="用户角色">
        <el-select v-model="createForm.userRole" style="width: 100%">
          <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="处罚类型">
        <el-select v-model="createForm.punishType" style="width: 100%">
          <el-option v-for="o in opt.punishType" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="结束时间">
        <el-date-picker v-model="createForm.endAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="留空表示长期" style="width: 100%" />
      </el-form-item>
      <el-form-item label="关联举报"><el-input v-model="createForm.relatedReportId" placeholder="可选" /></el-form-item>
      <el-form-item label="原因"><el-input v-model="createForm.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="createVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitCreate">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="revokeVisible" title="撤销处罚" size="420px">
    <el-form label-width="70px">
      <el-form-item label="原因"><el-input v-model="revokeReason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="revokeVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitRevoke">确定</el-button>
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
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.user.punishments(p))

const saving = ref(false)
const createVisible = ref(false)
const createForm = reactive<any>({ userId: '', userRole: 1, punishType: 1, reason: '', endAt: '', relatedReportId: '' })

function openCreate() {
  Object.assign(createForm, { userId: '', userRole: 1, punishType: 1, reason: '', endAt: '', relatedReportId: '' })
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.userId || !createForm.reason) {
    ElMessage.warning('请填写用户ID和原因')
    return
  }
  saving.value = true
  try {
    const body: any = {
      userId: Number(createForm.userId),
      userRole: Number(createForm.userRole),
      punishType: Number(createForm.punishType),
      reason: createForm.reason
    }
    if (createForm.endAt) body.endAt = createForm.endAt
    if (createForm.relatedReportId) body.relatedReportId = Number(createForm.relatedReportId)
    await adminApi.user.createPunishment(body)
    ElMessage.success('处罚已创建')
    createVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

const revokeVisible = ref(false)
const revokeReason = ref('')
const revokeTarget = ref<any>(null)

function openRevoke(row: any) {
  revokeTarget.value = row
  revokeReason.value = ''
  revokeVisible.value = true
}

async function submitRevoke() {
  saving.value = true
  try {
    await adminApi.user.revokePunishment(revokeTarget.value.id, revokeReason.value ? { reason: revokeReason.value } : {})
    ElMessage.success('已撤销')
    revokeVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
