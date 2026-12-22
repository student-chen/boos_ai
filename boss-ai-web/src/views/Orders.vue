<template>
  <div class="page-card orders-page">
    <el-card>
      <template #header>
        <div class="head">
          <span class="title">{{ isRecruiterRole ? '招聘者订单记录' : '我的订单' }}</span>
          <div class="head-actions">
            <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 140px" @change="onFilterChange">
              <el-option v-for="o in ORDER_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
            <el-button :loading="loading" @click="load">刷新</el-button>
            <el-button type="primary" plain @click="$router.push(buyPath)">{{ isRecruiterRole ? '购买套餐' : '开通会员' }}</el-button>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column label="订单信息" min-width="230">
          <template #default="{ row }">
            <div class="order-no">{{ row.orderNo }}</div>
            <div class="muted">{{ shortTime(row.createdAt) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="商品" min-width="220">
          <template #default="{ row }">
            <div class="pkg-name">{{ row.packageName }}</div>
            <div class="muted">数量 × {{ row.quantity }}</div>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="140" align="right">
          <template #default="{ row }">
            <div class="amount">¥{{ yuan(row.payAmount) }}</div>
            <div v-if="row.originalAmount && row.originalAmount > row.payAmount" class="muted origin">¥{{ yuan(row.originalAmount) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="支付方式" width="110" align="center">
          <template #default="{ row }">{{ row.payChannelText || channelText(row.payChannel) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="payStatusTag(row.status)" size="small">{{ row.statusText || payStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="canPay(row)" link type="primary" @click="goPay(row)">去支付</el-button>
            <el-button v-if="row.status === 0" link type="danger" @click="onCancel(row)">取消订单</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无订单记录" />
        </template>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="onSizeChange"
        />
      </div>
    </el-card>

    <el-drawer v-model="detailVisible" title="订单详情" size="560px" append-to-body>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="payStatusTag(detail.status)" size="small">{{ detail.statusText || payStatusText(detail.status) }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="商品">{{ detail.packageName }} × {{ detail.quantity }}</el-descriptions-item>
            <el-descriptions-item label="原价">¥{{ yuan(detail.originalAmount) }}</el-descriptions-item>
            <el-descriptions-item label="优惠">- ¥{{ yuan(detail.discountAmount) }}</el-descriptions-item>
            <el-descriptions-item label="实付金额"><b class="amount">¥{{ yuan(detail.payAmount) }}</b></el-descriptions-item>
            <el-descriptions-item label="支付方式">{{ detail.payChannelText || channelText(detail.payChannel) }}</el-descriptions-item>
            <el-descriptions-item label="下单时间">{{ shortTime(detail.createdAt) }}</el-descriptions-item>
            <el-descriptions-item label="支付截止">{{ shortTime(detail.expireAt) }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.paidAt" label="支付时间">{{ shortTime(detail.paidAt) }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.payNo" label="支付单号">{{ detail.payNo }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.result" label="支付结果">{{ detail.result }}</el-descriptions-item>
          </el-descriptions>

          <template v-if="detail.packageSnapshot">
            <div class="detail-title">套餐快照</div>
            <div class="snapshot">
              <div class="snapshot-name">{{ detail.packageSnapshot.name }}</div>
              <div class="muted" style="margin-top: 6px; line-height: 1.6">{{ detail.packageSnapshot.description || '—' }}</div>
              <div class="snapshot-tags">
                <el-tag v-for="t in grantTags(detail.packageSnapshot.grantConfig)" :key="t" size="small" type="success" effect="plain">{{ t }}</el-tag>
              </div>
            </div>
          </template>

          <template v-if="detail.refunds?.length">
            <div class="detail-title">退款记录</div>
            <el-table :data="detail.refunds" border size="small">
              <el-table-column prop="refundNo" label="退款单号" min-width="140" />
              <el-table-column label="金额" width="90" align="right">
                <template #default="{ row }">¥{{ yuan(row.amount) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90" align="center">
                <template #default="{ row }">{{ row.statusText || '-' }}</template>
              </el-table-column>
              <el-table-column prop="reason" label="原因" min-width="120" />
            </el-table>
          </template>
        </template>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { paymentApi } from '@/api'
import { ORDER_STATUS_OPTIONS, channelText, grantTags, payStatusTag, payStatusText, shortTime, yuan } from '@/utils/pay'

const route = useRoute()
const router = useRouter()

const isRecruiterRole = computed(() => !!route.meta.recruiter || route.path.startsWith('/recruiter'))
const userRole = computed(() => (isRecruiterRole.value ? 2 : 1))
const buyPath = computed(() => (isRecruiterRole.value ? '/recruiter/assets' : '/me/vip'))

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const statusFilter = ref('')

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

function canPay(row: any) {
  return row.status === 0 || row.status === 5
}

async function load() {
  loading.value = true
  try {
    const params: any = { userRole: userRole.value, pageNum: pageNum.value, pageSize: pageSize.value }
    if (statusFilter.value !== '') params.status = Number(statusFilter.value)
    const r = await paymentApi.myOrders(params)
    list.value = r?.list || []
    total.value = Number(r?.total || 0)
  } catch {
    list.value = []
  } finally {
    loading.value = false
  }
}

function onFilterChange() {
  pageNum.value = 1
  load()
}

function onSizeChange() {
  pageNum.value = 1
  load()
}

function resetAndLoad() {
  statusFilter.value = ''
  pageNum.value = 1
  list.value = []
  total.value = 0
  load()
}

async function openDetail(row: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await paymentApi.orderDetail(row.orderNo)
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

function goPay(row: any) {
  router.push({
    path: '/pay/mock',
    query: { orderNo: row.orderNo, redirect: route.fullPath, role: isRecruiterRole.value ? 'recruiter' : 'seeker' }
  })
}

async function onCancel(row: any) {
  try {
    await ElMessageBox.confirm(`确认取消订单 ${row.orderNo}？取消后不可恢复。`, '取消订单', {
      type: 'warning',
      confirmButtonText: '确认取消',
      cancelButtonText: '再想想'
    })
  } catch {
    return
  }
  try {
    await paymentApi.cancelOrder(row.orderNo)
    ElMessage.success('订单已取消')
    load()
  } catch {
    /* 错误提示由 request 拦截器统一处理 */
  }
}

watch(
  () => route.fullPath,
  () => {
    if (route.path === '/me/orders' || route.path === '/recruiter/orders') resetAndLoad()
  }
)

onMounted(load)
</script>

<style scoped>
.orders-page { max-width: 1100px; }
.head { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.title { font-weight: 600; font-size: 15px; }
.head-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.order-no { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 12px; }
.muted { color: #8fa2a3; font-size: 12px; margin-top: 4px; }
.pkg-name { font-weight: 500; }
.amount { color: #ff6b00; font-weight: 700; }
.origin { text-decoration: line-through; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
.detail-title { font-weight: 600; margin: 18px 0 10px; }
.snapshot { border: 1px solid #e8f0f0; border-radius: 8px; padding: 12px 14px; }
.snapshot-name { font-weight: 600; }
.snapshot-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
</style>
