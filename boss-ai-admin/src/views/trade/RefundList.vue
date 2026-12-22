<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.refundStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="订单号"><el-input v-model="query.orderNo" clearable style="width: 150px" /></el-form-item>
        <el-form-item label="退款单号"><el-input v-model="query.refundNo" clearable style="width: 150px" /></el-form-item>
        <el-form-item label="用户ID"><el-input v-model="query.userId" clearable style="width: 90px" /></el-form-item>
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
      <el-button v-if="store.hasPerm('trade:refund:operate')" type="primary" @click="openCreate">发起退款</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="refundNo" label="退款单号" width="170" />
      <el-table-column prop="orderNo" label="订单号" width="180" />
      <el-table-column prop="userId" label="用户ID" width="70" />
      <el-table-column label="金额" width="90"><template #default="{ row }">{{ yuanUnit(row.amount) }}</template></el-table-column>
      <el-table-column prop="reason" label="原因" min-width="140" show-overflow-tooltip />
      <el-table-column label="状态" width="85"><template #default="{ row }"><StatusTag :options="opt.refundStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="渠道" width="95"><template #default="{ row }"><StatusTag :options="opt.refundChannel" :value="row.refundChannel" /></template></el-table-column>
      <el-table-column prop="thirdRefundNo" label="第三方单号" width="140" />
      <el-table-column prop="remark" label="备注" width="120" show-overflow-tooltip />
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="退款时间" width="150"><template #default="{ row }">{{ shortTime(row.refundedAt) }}</template></el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('trade:refund:operate') && Number(row.status) === 0">
            <el-button link type="success" @click="openConfirm(row)">确认退款</el-button>
            <el-button link type="danger" @click="openReject(row)">驳回</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="createVisible" title="发起退款" size="460px">
    <el-form label-width="90px">
      <el-form-item label="订单号"><el-input v-model="createForm.orderNo" /></el-form-item>
      <el-form-item label="金额(分)"><el-input v-model="createForm.amount" placeholder="留空表示全额退款" /></el-form-item>
      <el-form-item label="退款渠道">
        <el-select v-model="createForm.refundChannel" style="width: 100%">
          <el-option v-for="o in opt.refundChannel" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="原因"><el-input v-model="createForm.reason" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="createVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitCreate">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="confirmVisible" title="确认退款" size="440px">
    <el-form label-width="90px">
      <el-form-item label="退款单号">{{ target?.refundNo }}</el-form-item>
      <el-form-item label="第三方单号"><el-input v-model="confirmForm.thirdRefundNo" placeholder="可选" /></el-form-item>
      <el-form-item label="备注"><el-input v-model="confirmForm.remark" type="textarea" :rows="2" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="confirmVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitConfirm">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="rejectVisible" title="驳回退款" size="440px">
    <el-form label-width="90px">
      <el-form-item label="退款单号">{{ target?.refundNo }}</el-form-item>
      <el-form-item label="备注"><el-input v-model="rejectRemark" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="rejectVisible = false">取消</el-button>
      <el-button type="danger" :loading="saving" @click="submitReject">确定</el-button>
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
import { shortTime, yuanUnit } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.trade.refunds(p))

const saving = ref(false)
const target = ref<any>(null)

const createVisible = ref(false)
const createForm = reactive<any>({ orderNo: '', amount: '', refundChannel: 1, reason: '' })
function openCreate() {
  Object.assign(createForm, { orderNo: '', amount: '', refundChannel: 1, reason: '' })
  createVisible.value = true
}
async function submitCreate() {
  if (!createForm.orderNo || !createForm.reason) {
    ElMessage.warning('请填写订单号和原因')
    return
  }
  saving.value = true
  try {
    const body: any = { orderNo: createForm.orderNo, reason: createForm.reason, refundChannel: Number(createForm.refundChannel) }
    if (createForm.amount !== '' && createForm.amount !== null) body.amount = Number(createForm.amount)
    await adminApi.trade.createRefund(body)
    ElMessage.success('退款申请已创建')
    createVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

const confirmVisible = ref(false)
const confirmForm = reactive<any>({ remark: '', thirdRefundNo: '' })
function openConfirm(row: any) {
  target.value = row
  Object.assign(confirmForm, { remark: '', thirdRefundNo: '' })
  confirmVisible.value = true
}
async function submitConfirm() {
  saving.value = true
  try {
    const body: any = {}
    if (confirmForm.remark) body.remark = confirmForm.remark
    if (confirmForm.thirdRefundNo) body.thirdRefundNo = confirmForm.thirdRefundNo
    await adminApi.trade.confirmRefund(target.value.id, body)
    ElMessage.success('退款已完成')
    confirmVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

const rejectVisible = ref(false)
const rejectRemark = ref('')
function openReject(row: any) {
  target.value = row
  rejectRemark.value = ''
  rejectVisible.value = true
}
async function submitReject() {
  saving.value = true
  try {
    await adminApi.trade.rejectRefund(target.value.id, rejectRemark.value ? { remark: rejectRemark.value } : {})
    ElMessage.success('已驳回')
    rejectVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
