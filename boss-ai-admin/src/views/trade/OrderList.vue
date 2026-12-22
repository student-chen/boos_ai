<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="订单号"><el-input v-model="query.orderNo" clearable style="width: 150px" /></el-form-item>
        <el-form-item label="用户ID"><el-input v-model="query.userId" clearable style="width: 90px" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.userRole" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.orderStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="渠道">
          <el-select v-model="query.payChannel" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.payChannel" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="套餐编码"><el-input v-model="query.packageCode" clearable style="width: 120px" /></el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker v-model="query.startDate" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
          <span style="margin: 0 4px">-</span>
          <el-date-picker v-model="query.endDate" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
        </el-form-item>
        <el-form-item label="金额(分)">
          <el-input v-model="query.minAmount" placeholder="最小" style="width: 80px" />
          <span style="margin: 0 4px">-</span>
          <el-input v-model="query.maxAmount" placeholder="最大" style="width: 80px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar"><span class="muted">共 {{ total }} 条</span></div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="orderNo" label="订单号" width="180" />
      <el-table-column prop="userId" label="用户ID" width="70" />
      <el-table-column label="角色" width="75"><template #default="{ row }"><StatusTag :options="opt.userRole" :value="row.userRole" /></template></el-table-column>
      <el-table-column label="套餐" min-width="130">
        <template #default="{ row }">{{ parseJson(row.packageSnapshot, {}).name || parseJson(row.packageSnapshot, {}).code || '-' }}</template>
      </el-table-column>
      <el-table-column prop="quantity" label="数量" width="55" />
      <el-table-column label="应付" width="85"><template #default="{ row }">{{ yuanUnit(row.payAmount) }}</template></el-table-column>
      <el-table-column label="渠道" width="90"><template #default="{ row }"><StatusTag :options="opt.payChannel" :value="row.payChannel" /></template></el-table-column>
      <el-table-column label="状态" width="85"><template #default="{ row }"><StatusTag :options="opt.orderStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="支付时间" width="150"><template #default="{ row }">{{ shortTime(row.paidAt) }}</template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.orderNo)">详情</el-button>
          <template v-if="store.hasPerm('trade:order:operate')">
            <el-button v-if="Number(row.status) === 0" link type="warning" @click="onClose(row)">关单</el-button>
            <el-button v-if="Number(row.status) === 1" link type="success" @click="openCompensate(row)">补单</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="订单详情" size="60%">
    <div v-if="detail" v-loading="detailLoading">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="订单号">{{ detail.order?.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="状态"><StatusTag :options="opt.orderStatus" :value="detail.order?.status" /></el-descriptions-item>
        <el-descriptions-item label="用户">{{ detail.order?.userId }}（{{ labelOf(opt.userRole, detail.order?.userRole) }}）</el-descriptions-item>
        <el-descriptions-item label="套餐快照">{{ parseJson(detail.order?.packageSnapshot, {}).name || '-' }}</el-descriptions-item>
        <el-descriptions-item label="原价">{{ yuanUnit(detail.order?.originalAmount) }}</el-descriptions-item>
        <el-descriptions-item label="优惠">{{ yuanUnit(detail.order?.discountAmount) }}</el-descriptions-item>
        <el-descriptions-item label="实付">{{ yuanUnit(detail.order?.payAmount) }}</el-descriptions-item>
        <el-descriptions-item label="数量">{{ detail.order?.quantity }}</el-descriptions-item>
        <el-descriptions-item label="渠道"><StatusTag :options="opt.payChannel" :value="detail.order?.payChannel" /></el-descriptions-item>
        <el-descriptions-item label="支付单号">{{ detail.order?.payNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ detail.order?.paidAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="过期时间">{{ detail.order?.expireAt || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="section-title">套餐快照</div>
      <pre class="pre-box">{{ JSON.stringify(parseJson(detail.order?.packageSnapshot, {}), null, 2) }}</pre>

      <div class="section-title">退款记录（{{ (detail.refunds || []).length }}）</div>
      <el-table :data="detail.refunds || []" border size="small">
        <el-table-column prop="refundNo" label="退款单号" width="170" />
        <el-table-column label="金额" width="90"><template #default="{ row }">{{ yuanUnit(row.amount) }}</template></el-table-column>
        <el-table-column label="状态" width="85"><template #default="{ row }"><StatusTag :options="opt.refundStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="reason" label="原因" min-width="130" />
        <el-table-column prop="createdAt" label="时间" width="150" />
      </el-table>

      <div class="section-title">资产流水（{{ (detail.assetLogs || []).length }}）</div>
      <el-table :data="detail.assetLogs || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="资产类型" width="100"><template #default="{ row }"><StatusTag :options="opt.assetType" :value="row.assetType" /></template></el-table-column>
        <el-table-column prop="changeAmount" label="变动" width="80" />
        <el-table-column prop="balanceAfter" label="余额" width="80" />
        <el-table-column prop="bizType" label="业务类型" width="120" />
        <el-table-column prop="remark" label="备注" min-width="130" />
        <el-table-column prop="createdAt" label="时间" width="150" />
      </el-table>

      <div class="section-title">会员记录（{{ (detail.memberships || []).length }}）</div>
      <el-table :data="detail.memberships || []" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="userId" label="用户ID" width="80" />
        <el-table-column prop="vipLevel" label="等级" width="70" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><StatusTag :options="opt.memberStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="startAt" label="开始" width="150" />
        <el-table-column prop="endAt" label="结束" width="150" />
      </el-table>
    </div>
  </el-drawer>

  <el-drawer append-to-body v-model="compensateVisible" title="订单补单" size="440px">
    <el-form label-width="80px">
      <el-form-item label="订单号">{{ target?.orderNo }}</el-form-item>
      <el-form-item label="备注"><el-input v-model="compensateRemark" type="textarea" :rows="3" placeholder="必填" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="compensateVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitCompensate">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { labelOf, opt } from '@/utils/options'
import { parseJson, shortTime, yuanUnit } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.trade.orders(p))

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
async function openDetail(orderNo: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await adminApi.trade.orderDetail(orderNo)
  } finally {
    detailLoading.value = false
  }
}

async function onClose(row: any) {
  await ElMessageBox.confirm(`确定关闭订单 ${row.orderNo} 吗？`, '提示', { type: 'warning' })
  await adminApi.trade.closeOrder(row.orderNo, {})
  ElMessage.success('已关单')
  load()
}

const saving = ref(false)
const compensateVisible = ref(false)
const compensateRemark = ref('')
const target = ref<any>(null)
function openCompensate(row: any) {
  target.value = row
  compensateRemark.value = ''
  compensateVisible.value = true
}
async function submitCompensate() {
  if (!compensateRemark.value.trim()) {
    ElMessage.warning('请填写备注')
    return
  }
  saving.value = true
  try {
    const res: any = await adminApi.trade.compensateOrder(target.value.orderNo, { remark: compensateRemark.value })
    ElMessage.success(res?.granted ? '补单成功，权益已发放' : '补单完成')
    compensateVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
