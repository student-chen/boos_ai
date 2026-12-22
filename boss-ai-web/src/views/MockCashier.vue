<template>
  <div class="page-card cashier-page">
    <el-card v-loading="loading">
      <template #header>
        <div class="head">
          <span class="title">Mock 收银台</span>
          <el-button plain size="small" @click="load">刷新订单</el-button>
        </div>
      </template>

      <el-empty v-if="!orderNo" description="缺少订单号，无法进入收银台">
        <el-button type="primary" @click="$router.push(ordersPath)">前往订单列表</el-button>
      </el-empty>

      <template v-else-if="order">
        <div class="cashier-head">
          <div class="cashier-icon" :class="statusClass">{{ statusSymbol }}</div>
          <div>
            <div class="cashier-title">{{ order.statusText || payStatusText(order.status) }}</div>
            <div class="cashier-sub">订单号：{{ order.orderNo }}</div>
          </div>
          <el-tag :type="payStatusTag(order.status)" effect="dark" class="status-tag">{{ order.statusText || payStatusText(order.status) }}</el-tag>
        </div>

        <div class="amount-box">
          <div class="amount-label">应付金额</div>
          <div class="amount-value">¥{{ yuan(order.payAmount) }}</div>
          <div class="amount-sub">{{ order.packageName }} × {{ order.quantity }}</div>
        </div>

        <el-alert
          v-if="order.status === 1"
          type="success"
          :closable="false"
          show-icon
          style="margin-bottom: 14px"
          title="支付成功，会员或资产权益已发放到账。"
        />
        <el-alert
          v-else-if="order.status === 5"
          type="error"
          :closable="false"
          show-icon
          style="margin-bottom: 14px"
          title="上次支付失败，可点击下方按钮重新模拟支付。"
        />
        <el-alert
          v-else-if="payable"
          type="info"
          :closable="false"
          show-icon
          style="margin-bottom: 14px"
          title="演示环境：点击「模拟支付成功」将触发支付回调并发放权益；点击「模拟支付失败」可将订单置为支付失败。"
        />
        <el-alert
          v-else
          type="warning"
          :closable="false"
          show-icon
          style="margin-bottom: 14px"
          :title="`当前订单状态为「${order.statusText || payStatusText(order.status)}」，无需继续支付。`"
        />

        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="商品名称">{{ order.packageName }}</el-descriptions-item>
          <el-descriptions-item label="购买数量">{{ order.quantity }}</el-descriptions-item>
          <el-descriptions-item label="支付方式">{{ order.payChannelText || channelText(order.payChannel) }}</el-descriptions-item>
          <el-descriptions-item label="支付截止">{{ shortTime(order.expireAt) }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ shortTime(order.createdAt) }}</el-descriptions-item>
          <el-descriptions-item v-if="order.paidAt" label="支付时间">{{ shortTime(order.paidAt) }}</el-descriptions-item>
          <el-descriptions-item v-if="order.payNo" label="支付单号" :span="2">{{ order.payNo }}</el-descriptions-item>
        </el-descriptions>

        <div class="cashier-actions">
          <template v-if="payable">
            <el-button type="primary" size="large" :loading="acting === 'success'" :disabled="!!acting" @click="act('success')">模拟支付成功</el-button>
            <el-button type="danger" plain size="large" :loading="acting === 'fail'" :disabled="!!acting" @click="act('fail')">模拟支付失败</el-button>
          </template>
          <template v-else-if="order.status === 1">
            <el-button type="success" size="large" @click="finish">完成</el-button>
          </template>
          <el-button size="large" plain @click="$router.push(ordersPath)">查看订单</el-button>
          <el-button v-if="redirect" size="large" text @click="$router.push(redirect)">返回原页面</el-button>
        </div>
      </template>

      <el-empty v-else-if="!loading" description="订单不存在或加载失败">
        <el-button @click="load">重试</el-button>
        <el-button type="primary" @click="$router.push(ordersPath)">前往订单列表</el-button>
      </el-empty>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { paymentApi } from '@/api'
import { channelText, payStatusTag, payStatusText, shortTime, yuan } from '@/utils/pay'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const orderNo = computed(() => String(route.query.orderNo || ''))
const redirect = computed(() => {
  const r = String(route.query.redirect || '')
  if (!r.startsWith('/') || r.startsWith('//') || r.startsWith('/pay/mock')) return ''
  return r
})
const isRecruiterRole = computed(() => store.isRecruiter || String(route.query.role || '') === 'recruiter')
const ordersPath = computed(() => (isRecruiterRole.value ? '/recruiter/orders' : '/me/orders'))

function notifyUnreadRefresh() {
  window.dispatchEvent(new Event('im-unread-refresh'))
  window.dispatchEvent(new Event('ntc-unread-refresh'))
}

const loading = ref(false)
const order = ref<any>(null)
const acting = ref<'' | 'success' | 'fail'>('')

const payable = computed(() => order.value && (order.value.status === 0 || order.value.status === 5))
const statusClass = computed(() => (order.value?.status === 1 ? 'ok' : order.value?.status === 5 ? 'fail' : 'pending'))
const statusSymbol = computed(() => (order.value?.status === 1 ? '✓' : order.value?.status === 5 ? '!' : '¥'))

let timer: any = null
let polling = false

async function load() {
  if (!orderNo.value) {
    order.value = null
    return
  }
  loading.value = true
  try {
    order.value = await paymentApi.orderDetail(orderNo.value)
  } catch {
    order.value = null
  } finally {
    loading.value = false
  }
}

async function act(result: 'success' | 'fail') {
  if (!order.value || acting.value) return
  acting.value = result
  try {
    await paymentApi.mockCallback(order.value.orderNo, result)
    await load()
    if (result === 'success') {
      ElMessage.success('模拟支付成功，权益已到账')
      notifyUnreadRefresh()
    } else {
      ElMessage.warning('已模拟支付失败，可重新支付')
    }
  } catch {
    /* 错误提示由 request 拦截器统一处理 */
  } finally {
    acting.value = ''
  }
}

function finish() {
  router.push(redirect.value || ordersPath.value)
}

async function poll() {
  if (polling || acting.value || document.hidden) return
  if (!order.value || !orderNo.value || !payable.value) return
  polling = true
  try {
    const r = await paymentApi.payResult(orderNo.value)
    if (r && r.status !== undefined && r.status !== order.value.status) {
      await load()
      if (order.value?.status === 1) {
        ElMessage.success('订单已支付成功')
        notifyUnreadRefresh()
      }
    }
  } catch {
    /* 轮询失败忽略 */
  } finally {
    polling = false
  }
}

function onVisibility() {
  if (!document.hidden) poll()
}

onMounted(() => {
  load()
  timer = setInterval(poll, 2000)
  document.addEventListener('visibilitychange', onVisibility)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
  timer = null
  document.removeEventListener('visibilitychange', onVisibility)
})
</script>

<style scoped>
.cashier-page { max-width: 760px; }
.head { display: flex; align-items: center; justify-content: space-between; }
.title { font-weight: 600; font-size: 15px; }
.cashier-head { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; }
.cashier-icon { width: 44px; height: 44px; border-radius: 50%; display: flex; align-items: center; justify-content: center; color: #fff; font-size: 20px; font-weight: 700; background: #e6a23c; flex-shrink: 0; }
.cashier-icon.ok { background: #67c23a; }
.cashier-icon.fail { background: #f56c6c; }
.cashier-title { font-size: 17px; font-weight: 600; }
.cashier-sub { color: #8fa2a3; font-size: 12px; margin-top: 4px; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; }
.status-tag { margin-left: auto; }
.amount-box { background: #fff8f0; border: 1px solid #ffe4c4; border-radius: 10px; padding: 16px; text-align: center; margin-bottom: 16px; }
.amount-label { color: #8fa2a3; font-size: 12px; }
.amount-value { color: #ff6b00; font-size: 32px; font-weight: 700; line-height: 1.4; }
.amount-sub { color: #5f7375; font-size: 13px; }
.cashier-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-top: 20px; }
</style>
