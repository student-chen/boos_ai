<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看订单</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="top-bar">
        <text class="top-title">{{ role === 2 ? '招聘者订单记录' : '我的订单' }}</text>
        <text class="top-link" @click="goVip">{{ role === 2 ? '购买套餐 ›' : '开通会员 ›' }}</text>
      </view>

      <scroll-view scroll-x class="status-tabs" :show-scrollbar="false">
        <text
          v-for="t in ORDER_STATUS_TABS"
          :key="t.value"
          class="status-tab"
          :class="{ on: statusFilter === t.value }"
          @click="switchStatus(t.value)"
        >{{ t.label }}</text>
      </scroll-view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">暂无订单记录</text>
        <button type="primary" size="mini" class="mt" @click="goVip">{{ role === 2 ? '去购买套餐' : '去开通会员' }}</button>
      </view>

      <view v-for="row in list" :key="row.orderNo" class="order-card">
        <view class="oc-head">
          <text class="oc-no">{{ row.orderNo }}</text>
          <text class="oc-status" :style="{ color: payStatusColor(row.status) }">{{ row.statusText || payStatusText(row.status) }}</text>
        </view>
        <text class="oc-time">{{ shortTime(row.createdAt) }}</text>
        <view class="oc-body">
          <text class="oc-pkg">{{ row.packageName }} × {{ row.quantity }}</text>
          <text class="oc-amount">¥{{ yuan(row.payAmount) }}</text>
        </view>
        <view class="oc-meta">
          <text>{{ row.payChannelText || channelText(row.payChannel) }}</text>
          <text v-if="row.originalAmount && row.originalAmount > row.payAmount" class="origin">原价 ¥{{ yuan(row.originalAmount) }}</text>
        </view>
        <view class="oc-actions">
          <text class="act" @click="openDetail(row)">详情</text>
          <text v-if="canPay(row)" class="act primary" @click="goPay(row)">继续支付</text>
          <text v-if="row.status === 0" class="act danger" @click="onCancel(row)">取消订单</text>
        </view>
      </view>

      <view v-if="list.length" class="load-more">
        <text v-if="loadingMore">加载中...</text>
        <text v-else-if="hasMore" class="more-link" @click="loadMore">加载更多</text>
        <text v-else class="muted">没有更多了</text>
      </view>
    </template>

    <view v-if="detailVisible" class="mask" @click="closeDetail">
      <view class="sheet" @click.stop>
        <view class="sheet-head">
          <text class="sheet-title">订单详情</text>
          <text class="sheet-close" @click="closeDetail">×</text>
        </view>
        <scroll-view scroll-y class="sheet-body">
          <view v-if="detailLoading" class="sheet-empty">加载中...</view>
          <template v-else-if="detail">
            <view class="row"><text class="label">订单号</text><text class="val mono">{{ detail.orderNo }}</text></view>
            <view class="row"><text class="label">状态</text><text class="val" :style="{ color: payStatusColor(detail.status) }">{{ detail.statusText || payStatusText(detail.status) }}</text></view>
            <view class="row"><text class="label">商品</text><text class="val">{{ detail.packageName }} × {{ detail.quantity }}</text></view>
            <view class="row"><text class="label">原价</text><text class="val">¥{{ yuan(detail.originalAmount) }}</text></view>
            <view class="row"><text class="label">优惠</text><text class="val">- ¥{{ yuan(detail.discountAmount) }}</text></view>
            <view class="row"><text class="label">实付金额</text><text class="val amount">¥{{ yuan(detail.payAmount) }}</text></view>
            <view class="row"><text class="label">支付方式</text><text class="val">{{ detail.payChannelText || channelText(detail.payChannel) }}</text></view>
            <view class="row"><text class="label">下单时间</text><text class="val">{{ shortTime(detail.createdAt) }}</text></view>
            <view class="row"><text class="label">支付截止</text><text class="val">{{ shortTime(detail.expireAt) }}</text></view>
            <view v-if="detail.paidAt" class="row"><text class="label">支付时间</text><text class="val">{{ shortTime(detail.paidAt) }}</text></view>
            <view v-if="detail.payNo" class="row"><text class="label">支付单号</text><text class="val mono">{{ detail.payNo }}</text></view>

            <view v-if="detail.packageSnapshot" class="snapshot">
              <text class="snap-name">{{ detail.packageSnapshot.name }}</text>
              <text class="snap-desc">{{ detail.packageSnapshot.description || '—' }}</text>
              <view class="snap-tags">
                <text v-for="t in grantTags(detail.packageSnapshot.grantConfig)" :key="t" class="snap-tag">{{ t }}</text>
              </view>
            </view>

            <view v-if="detail.refunds && detail.refunds.length" class="refunds">
              <text class="section-title">退款记录</text>
              <view v-for="rf in detail.refunds" :key="rf.refundNo" class="refund-item">
                <view class="refund-line">
                  <text class="mono">{{ rf.refundNo }}</text>
                  <text class="amount">¥{{ yuan(rf.amount) }}</text>
                </view>
                <text class="muted">{{ rf.statusText || '-' }} · {{ rf.reason || '—' }}</text>
              </view>
            </view>
          </template>
        </scroll-view>
        <view v-if="detail && canPay(detail)" class="sheet-foot">
          <button type="primary" class="sheet-btn" @click="payDetail">继续支付</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { paymentApi } from '@/api/payment'
import { ORDER_STATUS_TABS, channelText, grantTags, payStatusColor, payStatusText, shortTime, yuan } from '@/utils/pay'

const store = useUserStore()

const role = ref(1)
const statusFilter = ref('')
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

let initialized = false

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goVip() {
  uni.navigateTo({ url: `/pages/vip/index?role=${role.value}` })
}

function canPay(row: any) {
  return !!row && (Number(row.status) === 0 || Number(row.status) === 5)
}

async function load(reset: boolean) {
  if (!store.token) return
  if (reset) {
    if (loading.value) return
    loading.value = true
    pageNum.value = 1
  } else {
    if (loadingMore.value || !hasMore.value) return
    loadingMore.value = true
  }
  try {
    const params: any = { userRole: role.value, pageNum: pageNum.value, pageSize }
    if (statusFilter.value !== '') params.status = Number(statusFilter.value)
    const r = await paymentApi.myOrders(params)
    const rows = r?.list || []
    list.value = reset ? rows : list.value.concat(rows)
    total.value = Number(r?.total || 0)
    hasMore.value = !!r?.hasMore && list.value.length < total.value
  } catch {
    if (reset) list.value = []
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

function loadMore() {
  if (!hasMore.value || loadingMore.value) return
  pageNum.value += 1
  load(false)
}

function switchStatus(v: string) {
  if (statusFilter.value === v) return
  statusFilter.value = v
  load(true)
}

function goPay(row: any) {
  closeDetail()
  uni.navigateTo({ url: `/pages/vip/pay?orderNo=${row.orderNo}&role=${role.value}` })
}

function payDetail() {
  if (detail.value) goPay(detail.value)
}

function onCancel(row: any) {
  uni.showModal({
    title: '取消订单',
    content: `确认取消订单 ${row.orderNo}？取消后不可恢复。`,
    confirmText: '确认取消',
    cancelText: '再想想',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await paymentApi.cancelOrder(row.orderNo)
        uni.showToast({ title: '订单已取消', icon: 'none' })
        load(true)
      } catch {
        /* request 层已 toast */
      }
    }
  })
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

function closeDetail() {
  detailVisible.value = false
}

onLoad((query: any) => {
  role.value = Number(query?.role) || (store.isRecruiter ? 2 : 1)
})

onShow(() => {
  if (!store.token) return
  if (!initialized) {
    initialized = true
    role.value = role.value || (store.isRecruiter ? 2 : 1)
  }
  load(true)
})

onReachBottom(() => {
  loadMore()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.top-bar { display: flex; justify-content: space-between; align-items: center; }
.top-title { font-size: 34rpx; font-weight: 700; }
.top-link { color: #0aa59c; font-size: 26rpx; }
.status-tabs { white-space: nowrap; margin-top: 22rpx; }
.status-tab { display: inline-block; font-size: 26rpx; padding: 12rpx 28rpx; border-radius: 32rpx; background: #fff; color: #5f7375; margin-right: 16rpx; }
.status-tab.on { background: #0aa59c; color: #fff; font-weight: 600; }
.order-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.oc-head { display: flex; justify-content: space-between; align-items: center; }
.oc-no { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 24rpx; color: #5f7375; }
.oc-status { font-size: 26rpx; font-weight: 600; }
.oc-time { display: block; margin-top: 8rpx; color: #8fa2a3; font-size: 22rpx; }
.oc-body { margin-top: 18rpx; display: flex; justify-content: space-between; align-items: center; }
.oc-pkg { font-size: 30rpx; font-weight: 600; flex: 1; margin-right: 20rpx; }
.oc-amount { color: #ff6b00; font-size: 34rpx; font-weight: 700; }
.oc-meta { margin-top: 12rpx; display: flex; gap: 20rpx; color: #8fa2a3; font-size: 24rpx; }
.origin { text-decoration: line-through; color: #a9b8b9; }
.oc-actions { margin-top: 20rpx; padding-top: 20rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: flex-end; }
.act { margin-left: 32rpx; font-size: 26rpx; color: #5f7375; }
.act.primary { color: #0aa59c; font-weight: 600; }
.act.danger { color: #f56c6c; }
.load-more { margin-top: 28rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
.muted { color: #8fa2a3; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); z-index: 99; display: flex; align-items: flex-end; }
.sheet { width: 100%; background: #fff; border-radius: 28rpx 28rpx 0 0; max-height: 82vh; display: flex; flex-direction: column; padding-bottom: env(safe-area-inset-bottom); }
.sheet-head { display: flex; justify-content: space-between; align-items: center; padding: 28rpx 32rpx; border-bottom: 1rpx solid #edf4f4; }
.sheet-title { font-size: 32rpx; font-weight: 600; }
.sheet-close { font-size: 44rpx; color: #8fa2a3; line-height: 1; padding: 0 8rpx; }
.sheet-body { padding: 8rpx 32rpx 24rpx; box-sizing: border-box; max-height: 64vh; }
.sheet-empty { padding: 64rpx 0; text-align: center; color: #8fa2a3; }
.row { display: flex; justify-content: space-between; align-items: center; padding: 20rpx 0; border-bottom: 1rpx solid #edf4f4; font-size: 26rpx; }
.label { color: #8fa2a3; flex-shrink: 0; margin-right: 20rpx; }
.val { color: #1f2d2f; text-align: right; word-break: break-all; }
.val.amount { color: #ff6b00; font-weight: 700; }
.mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 24rpx; }
.snapshot { margin-top: 24rpx; border: 1rpx solid #e8f0f0; border-radius: 14rpx; padding: 22rpx 24rpx; }
.snap-name { font-size: 28rpx; font-weight: 600; }
.snap-desc { display: block; margin-top: 8rpx; font-size: 24rpx; color: #8fa2a3; line-height: 1.6; }
.snap-tags { display: flex; flex-wrap: wrap; margin-top: 14rpx; }
.snap-tag { font-size: 22rpx; color: #67c23a; border: 1rpx solid #b3e19d; background: #f0f9eb; padding: 4rpx 14rpx; border-radius: 8rpx; margin: 0 12rpx 10rpx 0; }
.refunds { margin-top: 24rpx; }
.section-title { font-size: 28rpx; font-weight: 600; }
.refund-item { margin-top: 14rpx; padding: 18rpx 20rpx; background: #f2f8f8; border-radius: 12rpx; }
.refund-line { display: flex; justify-content: space-between; align-items: center; }
.refund-item .muted { display: block; margin-top: 8rpx; font-size: 22rpx; color: #8fa2a3; }
.amount { color: #ff6b00; font-weight: 700; }
.sheet-foot { padding: 20rpx 32rpx 24rpx; border-top: 1rpx solid #edf4f4; }
.sheet-btn { background: #0aa59c; color: #fff; border-radius: 44rpx; font-size: 30rpx; }
</style>
