<template>
  <view class="page">
    <view v-if="store.token === ''" class="card tip">
      <text class="tip-title">请先登录</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="loading && !order && !pkg" class="card tip">加载中...</view>

    <view v-else-if="loadError && !order" class="card tip">
      <text class="tip-title">{{ loadError }}</text>
      <button type="primary" size="mini" class="mt" @click="reload">重新加载</button>
    </view>

    <!-- 确认订单 -->
    <template v-else-if="!order && pkg">
      <view class="card">
        <view class="pkg-head">
          <text class="pkg-name">{{ pkg.name }}</text>
          <text class="pkg-type">{{ pkg.packageTypeText || packageTypeText(pkg.packageType) }}</text>
        </view>
        <text class="pkg-desc">{{ pkg.description || '—' }}</text>
        <view class="pkg-tags">
          <text v-for="t in grantTags(pkg.grantConfig)" :key="t" class="pkg-tag">{{ t }}</text>
        </view>
      </view>

      <view class="card">
        <view class="row">
          <text class="label">单价</text>
          <text class="val strong">¥{{ yuan(pkg.price) }}</text>
        </view>
        <view v-if="pkg.originalPrice && pkg.originalPrice > pkg.price" class="row">
          <text class="label">原价</text>
          <text class="val origin">¥{{ yuan(pkg.originalPrice) }}</text>
        </view>
        <view v-if="pkg.durationDays" class="row">
          <text class="label">有效期</text>
          <text class="val">{{ pkg.durationDays }} 天</text>
        </view>
        <view class="row">
          <text class="label">购买数量</text>
          <view class="stepper">
            <text class="step-btn" :class="{ dim: quantity <= 1 }" @click="decQty">−</text>
            <text class="step-num">{{ quantity }}</text>
            <text class="step-btn" :class="{ dim: quantity >= 99 }" @click="incQty">+</text>
          </view>
        </view>
      </view>

      <view class="card">
        <text class="section-title">支付方式</text>
        <view
          v-for="c in PAY_CHANNELS"
          :key="c.value"
          class="channel"
          :class="{ on: payChannel === c.value, disabled: c.disabled }"
          @click="selectChannel(c)"
        >
          <view class="channel-main">
            <text class="channel-name">{{ c.label }}</text>
            <text class="channel-desc">{{ c.desc }}</text>
          </view>
          <text class="radio">{{ payChannel === c.value ? '●' : '○' }}</text>
        </view>
      </view>

      <view class="card total-card">
        <view class="total-row">
          <text>应付金额</text>
          <text class="total-amount">¥{{ yuan(totalCents) }}</text>
        </view>
        <button
          type="primary"
          class="submit-btn"
          :loading="submitting"
          :disabled="submitting || pkg.purchasable === false"
          @click="submitOrder"
        >{{ pkg.purchasable === false ? '该商品暂不可购买' : '提交订单' }}</button>
        <text class="foot-tip">演示环境使用 Mock 支付：提交订单后在收银台点击「模拟支付成功」即可完成支付。</text>
      </view>
    </template>

    <!-- 收银台 / 订单支付 -->
    <template v-else-if="order">
      <view class="status-banner" :style="{ background: statusBg }">
        <text class="status-symbol">{{ statusSymbol }}</text>
        <view class="status-info">
          <text class="status-text">{{ order.statusText || payStatusText(order.status) }}</text>
          <text class="status-sub">订单号：{{ order.orderNo }}</text>
        </view>
      </view>

      <view class="card pay-card">
        <text class="pay-label">应付金额</text>
        <text class="pay-amount">¥{{ yuan(order.payAmount) }}</text>
        <text class="pay-pkg">{{ order.packageName }} × {{ order.quantity }}</text>
      </view>

      <view class="card">
        <view class="row"><text class="label">订单号</text><text class="val mono">{{ order.orderNo }}</text></view>
        <view class="row"><text class="label">商品名称</text><text class="val">{{ order.packageName }}</text></view>
        <view class="row"><text class="label">购买数量</text><text class="val">{{ order.quantity }}</text></view>
        <view class="row"><text class="label">支付方式</text><text class="val">{{ order.payChannelText || channelText(order.payChannel) }}</text></view>
        <view v-if="order.expireAt" class="row"><text class="label">支付截止</text><text class="val">{{ shortTime(order.expireAt) }}</text></view>
        <view v-if="order.createdAt" class="row"><text class="label">下单时间</text><text class="val">{{ shortTime(order.createdAt) }}</text></view>
        <view v-if="order.paidAt" class="row"><text class="label">支付时间</text><text class="val">{{ shortTime(order.paidAt) }}</text></view>
        <view v-if="order.payNo" class="row"><text class="label">支付单号</text><text class="val mono">{{ order.payNo }}</text></view>
      </view>

      <view v-if="payable" class="card">
        <button type="primary" class="submit-btn" :loading="acting === 'success'" :disabled="!!acting" @click="act('success')">模拟支付成功</button>
        <button class="fail-btn" :loading="acting === 'fail'" :disabled="!!acting" @click="act('fail')">模拟支付失败</button>
        <text class="foot-tip">支付完成后本页会自动刷新订单状态（每 2 秒轮询一次）。</text>
      </view>

      <view v-else class="card">
        <button v-if="order.status === 1" type="primary" class="submit-btn" @click="goOrders">查看订单</button>
        <button v-if="order.status === 1" class="fail-btn" @click="goVip">返回会员中心</button>
        <button v-if="order.status !== 1" class="fail-btn" @click="goOrders">查看订单</button>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onHide, onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { paymentApi, idempotencyKey } from '@/api/payment'
import { PAY_CHANNELS, channelText, grantTags, packageTypeText, payStatusText, shortTime, yuan } from '@/utils/pay'

const store = useUserStore()

const role = ref(1)
const packageId = ref('')
const userType = ref(1)
const orderNo = ref('')
const pkg = ref<any>(null)
const quantity = ref(1)
const payChannel = ref(5)
const submitting = ref(false)
const acting = ref<'' | 'success' | 'fail'>('')
const loading = ref(false)
const loadError = ref('')
const order = ref<any>(null)

let timer: any = null
let pageVisible = true

const totalCents = computed(() => Number(pkg.value?.price || 0) * quantity.value)
const payable = computed(() => !!order.value && (order.value.status === 0 || order.value.status === 5))
const statusSymbol = computed(() => {
  if (!order.value) return '¥'
  if (order.value.status === 1) return '✓'
  if (order.value.status === 5) return '!'
  if (payable.value) return '¥'
  return '×'
})
const statusBg = computed(() => {
  if (!order.value) return '#0aa59c'
  if (order.value.status === 1) return '#67c23a'
  if (order.value.status === 5) return '#f56c6c'
  if (payable.value) return '#0aa59c'
  return '#8fa2a3'
})

function setTitle(t: string) {
  try {
    uni.setNavigationBarTitle({ title: t })
  } catch {
    /* ignore */
  }
}

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goVip() {
  const pages = getCurrentPages()
  if (pages.length > 1) uni.navigateBack()
  else uni.redirectTo({ url: '/pages/vip/index' })
}
function goOrders() {
  uni.redirectTo({ url: `/pages/vip/orders?role=${role.value}` })
}

function decQty() {
  if (quantity.value > 1) quantity.value--
}
function incQty() {
  if (quantity.value < 99) quantity.value++
}
function selectChannel(c: any) {
  if (c.disabled) {
    uni.showToast({ title: '该支付方式暂未开通', icon: 'none' })
    return
  }
  payChannel.value = c.value
}

async function loadOrder() {
  if (!orderNo.value) return
  loading.value = true
  loadError.value = ''
  try {
    order.value = await paymentApi.orderDetail(orderNo.value)
    setTitle(payable.value ? 'Mock 收银台' : '订单支付')
  } catch {
    if (!order.value) loadError.value = '订单加载失败'
  } finally {
    loading.value = false
  }
}

async function loadPackage() {
  if (!packageId.value) {
    loadError.value = '缺少商品参数'
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const r = await paymentApi.packages({ userType: userType.value })
    const found = (r?.list || []).find((p: any) => String(p.id) === String(packageId.value))
    if (found) pkg.value = found
    else loadError.value = '商品不存在或已下架'
  } catch {
    loadError.value = '商品加载失败'
  } finally {
    loading.value = false
  }
}

function reload() {
  if (orderNo.value) loadOrder()
  else loadPackage()
}

async function submitOrder() {
  if (!pkg.value || submitting.value) return
  submitting.value = true
  try {
    const data = await paymentApi.createOrder(
      { packageId: pkg.value.id, quantity: quantity.value, payChannel: payChannel.value },
      idempotencyKey()
    )
    orderNo.value = data.orderNo
    order.value = data
    setTitle('Mock 收银台')
    uni.showToast({ title: '订单已创建', icon: 'none' })
    await loadOrder()
  } catch {
    /* request 层已 toast */
  } finally {
    submitting.value = false
  }
}

async function act(result: 'success' | 'fail') {
  if (!order.value || acting.value) return
  acting.value = result
  try {
    await paymentApi.mockCallback(order.value.orderNo, result)
    await loadOrder()
    if (result === 'success') uni.showToast({ title: '模拟支付成功，权益已到账', icon: 'none' })
    else uni.showToast({ title: '已模拟支付失败，可重新支付', icon: 'none' })
  } catch {
    /* request 层已 toast */
  } finally {
    acting.value = ''
  }
}

async function poll() {
  if (!pageVisible || !orderNo.value || acting.value || !payable.value) return
  try {
    const r = await paymentApi.payResult(orderNo.value)
    if (order.value && r && r.status !== order.value.status) {
      await loadOrder()
      if (r.status === 1) uni.showToast({ title: '支付成功，权益已到账', icon: 'none' })
    }
  } catch {
    /* 轮询失败忽略 */
  }
}

onLoad((query: any) => {
  role.value = Number(query?.role) || (store.isRecruiter ? 2 : 1)
  packageId.value = query?.packageId ? String(query.packageId) : ''
  userType.value = Number(query?.userType) || role.value
  orderNo.value = query?.orderNo ? String(query.orderNo) : ''
  if (!store.token) return
  if (orderNo.value) loadOrder()
  else loadPackage()
})

onShow(() => {
  pageVisible = true
  if (store.token && orderNo.value && order.value) {
    loadOrder()
  }
  if (!timer) timer = setInterval(poll, 2000)
})

onHide(() => {
  pageVisible = false
})

onUnload(() => {
  pageVisible = false
  if (timer) {
    clearInterval(timer)
    timer = null
  }
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.pkg-head { display: flex; align-items: center; flex-wrap: wrap; }
.pkg-name { font-size: 34rpx; font-weight: 600; margin-right: 14rpx; }
.pkg-type { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.pkg-desc { display: block; margin-top: 12rpx; font-size: 24rpx; color: #8fa2a3; line-height: 1.6; }
.pkg-tags { display: flex; flex-wrap: wrap; margin-top: 14rpx; }
.pkg-tag { font-size: 22rpx; color: #67c23a; border: 1rpx solid #b3e19d; background: #f0f9eb; padding: 4rpx 14rpx; border-radius: 8rpx; margin: 0 12rpx 10rpx 0; }
.row { display: flex; justify-content: space-between; align-items: center; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; font-size: 28rpx; }
.row:last-child { border-bottom: none; }
.label { color: #8fa2a3; flex-shrink: 0; margin-right: 20rpx; }
.val { color: #1f2d2f; text-align: right; word-break: break-all; }
.val.strong { font-weight: 700; color: #ff6b00; }
.val.origin { color: #a9b8b9; text-decoration: line-through; }
.mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 24rpx; }
.stepper { display: flex; align-items: center; }
.step-btn { width: 56rpx; height: 56rpx; line-height: 52rpx; text-align: center; border: 1rpx solid #dcdfe6; border-radius: 10rpx; font-size: 34rpx; color: #0aa59c; }
.step-btn.dim { color: #a9b8b9; }
.step-num { min-width: 72rpx; text-align: center; font-size: 30rpx; font-weight: 600; }
.section-title { font-size: 30rpx; font-weight: 600; }
.channel { display: flex; justify-content: space-between; align-items: center; padding: 22rpx 24rpx; border: 2rpx solid #e8f0f0; border-radius: 14rpx; margin-top: 18rpx; }
.channel.on { border-color: #0aa59c; background: #e8f8f7; }
.channel.disabled { opacity: 0.55; }
.channel-main { display: flex; flex-direction: column; }
.channel-name { font-size: 28rpx; font-weight: 500; }
.channel-desc { margin-top: 6rpx; font-size: 22rpx; color: #8fa2a3; }
.radio { color: #0aa59c; font-size: 32rpx; }
.total-card { margin-top: 24rpx; }
.total-row { display: flex; justify-content: space-between; align-items: baseline; padding-bottom: 22rpx; border-bottom: 1rpx dashed #e8f0f0; font-size: 28rpx; }
.total-amount { color: #ff6b00; font-size: 46rpx; font-weight: 700; }
.submit-btn { margin-top: 26rpx; background: #0aa59c; color: #fff; border-radius: 44rpx; font-size: 30rpx; }
.fail-btn { margin-top: 20rpx; background: #fff; color: #f56c6c; border: 1rpx solid #fbc4c4; border-radius: 44rpx; font-size: 28rpx; }
.foot-tip { display: block; margin-top: 20rpx; font-size: 22rpx; color: #8fa2a3; line-height: 1.6; text-align: center; }
.status-banner { display: flex; align-items: center; border-radius: 20rpx; padding: 32rpx; color: #fff; }
.status-symbol { width: 84rpx; height: 84rpx; line-height: 84rpx; text-align: center; border-radius: 50%; background: rgba(255, 255, 255, 0.25); font-size: 44rpx; font-weight: 700; margin-right: 24rpx; }
.status-info { display: flex; flex-direction: column; }
.status-text { font-size: 36rpx; font-weight: 700; }
.status-sub { margin-top: 8rpx; font-size: 24rpx; opacity: 0.9; }
.pay-card { display: flex; flex-direction: column; align-items: center; padding: 36rpx 28rpx; }
.pay-label { font-size: 24rpx; color: #8fa2a3; }
.pay-amount { margin-top: 10rpx; font-size: 64rpx; font-weight: 700; color: #ff6b00; }
.pay-pkg { margin-top: 10rpx; font-size: 24rpx; color: #5f7375; }
</style>
