<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看资产</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="hero">
        <view class="hero-head">
          <text class="hero-title">{{ role === 2 ? '招聘者套餐与资产' : '我的资产' }}</text>
          <text class="hero-link" @click="goVip">{{ role === 2 ? '套餐商城 ›' : '会员中心 ›' }}</text>
        </view>
        <text class="hero-sub">{{ membershipText }}</text>
        <view class="asset-grid">
          <view v-for="a in assetList" :key="a.assetType" class="asset-item">
            <text class="asset-val">{{ a.balance }}</text>
            <text class="asset-name">{{ a.assetName || assetName(a.assetType) }}</text>
          </view>
        </view>
      </view>

      <view class="section-head">
        <text class="section-title">资产流水</text>
        <text class="refresh" @click="refresh">刷新</text>
      </view>

      <scroll-view scroll-x class="filter-tabs" :show-scrollbar="false">
        <text class="filter-tab" :class="{ on: assetTypeFilter === '' }" @click="switchFilter('')">全部</text>
        <text
          v-for="t in ASSET_TYPES"
          :key="t.value"
          class="filter-tab"
          :class="{ on: assetTypeFilter === String(t.value) }"
          @click="switchFilter(String(t.value))"
        >{{ t.label }}</text>
      </scroll-view>

      <view v-if="logLoading && !logs.length" class="card tip">加载中...</view>
      <view v-else-if="!logs.length" class="card tip">暂无资产流水</view>

      <view v-for="row in logs" :key="row.id" class="log-card">
        <view class="log-left">
          <text class="log-title">{{ row.assetName || assetName(row.assetType) }} · {{ bizTypeText(row.bizType) }}</text>
          <text class="log-remark">{{ row.remark || '—' }}</text>
          <text class="log-time">{{ shortTime(row.createdAt) }}</text>
        </view>
        <view class="log-right">
          <text class="log-delta" :class="deltaClass(row.changeAmount)">{{ deltaText(row.changeAmount) }}</text>
          <text class="log-balance">余额 {{ row.balanceAfter }}</text>
        </view>
      </view>

      <view v-if="logs.length" class="load-more">
        <text v-if="logLoadingMore">加载中...</text>
        <text v-else-if="hasMore" class="more-link" @click="loadMore">加载更多</text>
        <text v-else class="muted">没有更多了</text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { paymentApi } from '@/api/payment'
import { ASSET_TYPES, assetName, bizTypeText, shortTime } from '@/utils/pay'

const store = useUserStore()

const role = ref(1)
const assetsData = ref<any>(null)
const logs = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const assetTypeFilter = ref('')
const logLoading = ref(false)
const logLoadingMore = ref(false)

const assetList = computed<any[]>(() => assetsData.value?.assets || [])
const membershipText = computed(() => {
  const m = assetsData.value?.membership
  if (m?.vip) return `会员生效中：${m.packageName || ''}${m.endAt ? '（至 ' + shortTime(m.endAt) + '）' : ''}`
  return role.value === 2 ? '尚未开通招聘会员' : '尚未开通求职会员'
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goVip() {
  uni.navigateTo({ url: `/pages/vip/index?role=${role.value}` })
}

function deltaText(v: any) {
  const n = Number(v || 0)
  return n > 0 ? `+${n}` : `${n}`
}
function deltaClass(v: any) {
  const n = Number(v || 0)
  if (n > 0) return 'plus'
  if (n < 0) return 'minus'
  return 'zero'
}

async function loadAssets() {
  try {
    assetsData.value = await paymentApi.assets({ userRole: role.value })
  } catch {
    /* request 层已 toast */
  }
}

async function loadLogs(reset: boolean) {
  if (!store.token) return
  if (reset) {
    if (logLoading.value) return
    logLoading.value = true
    pageNum.value = 1
  } else {
    if (logLoadingMore.value || !hasMore.value) return
    logLoadingMore.value = true
  }
  try {
    const params: any = { userRole: role.value, pageNum: pageNum.value, pageSize }
    if (assetTypeFilter.value !== '') params.assetType = Number(assetTypeFilter.value)
    const r = await paymentApi.assetLogs(params)
    const rows = r?.list || []
    logs.value = reset ? rows : logs.value.concat(rows)
    total.value = Number(r?.total || 0)
    hasMore.value = !!r?.hasMore && logs.value.length < total.value
  } catch {
    if (reset) logs.value = []
  } finally {
    logLoading.value = false
    logLoadingMore.value = false
  }
}

function loadMore() {
  if (!hasMore.value || logLoadingMore.value) return
  pageNum.value += 1
  loadLogs(false)
}

function switchFilter(v: string) {
  if (assetTypeFilter.value === v) return
  assetTypeFilter.value = v
  loadLogs(true)
}

function refresh() {
  loadAssets()
  loadLogs(true)
}

onLoad((query: any) => {
  role.value = Number(query?.role) || (store.isRecruiter ? 2 : 1)
})

onShow(() => {
  if (!store.token) return
  loadAssets()
  loadLogs(true)
})

onReachBottom(() => {
  loadMore()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; color: #8fa2a3; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.hero { background: linear-gradient(135deg, #0aa59c, #4dc2ba); color: #fff; border-radius: 20rpx; padding: 32rpx; }
.hero-head { display: flex; justify-content: space-between; align-items: center; }
.hero-title { font-size: 36rpx; font-weight: 700; }
.hero-link { font-size: 26rpx; opacity: 0.95; }
.hero-sub { display: block; margin-top: 12rpx; font-size: 24rpx; opacity: 0.92; }
.asset-grid { display: flex; flex-wrap: wrap; margin-top: 20rpx; padding-top: 16rpx; border-top: 1rpx solid rgba(255, 255, 255, 0.25); }
.asset-item { width: 33.33%; padding: 14rpx 0; display: flex; flex-direction: column; align-items: center; }
.asset-val { font-size: 36rpx; font-weight: 700; }
.asset-name { margin-top: 6rpx; font-size: 22rpx; opacity: 0.9; }
.section-head { margin-top: 28rpx; display: flex; justify-content: space-between; align-items: center; }
.section-title { font-size: 32rpx; font-weight: 600; }
.refresh { color: #0aa59c; font-size: 26rpx; padding: 6rpx 12rpx; }
.filter-tabs { white-space: nowrap; margin-top: 18rpx; }
.filter-tab { display: inline-block; font-size: 24rpx; padding: 10rpx 24rpx; border-radius: 30rpx; background: #fff; color: #5f7375; margin-right: 14rpx; }
.filter-tab.on { background: #0aa59c; color: #fff; font-weight: 600; }
.log-card { background: #fff; border-radius: 16rpx; padding: 24rpx 28rpx; margin-top: 18rpx; display: flex; justify-content: space-between; align-items: center; }
.log-left { flex: 1; margin-right: 20rpx; display: flex; flex-direction: column; }
.log-title { font-size: 28rpx; font-weight: 500; }
.log-remark { margin-top: 8rpx; font-size: 24rpx; color: #8fa2a3; word-break: break-all; }
.log-time { margin-top: 6rpx; font-size: 22rpx; color: #a9b8b9; }
.log-right { display: flex; flex-direction: column; align-items: flex-end; flex-shrink: 0; }
.log-delta { font-size: 34rpx; font-weight: 700; }
.log-delta.plus { color: #67c23a; }
.log-delta.minus { color: #f56c6c; }
.log-delta.zero { color: #8fa2a3; }
.log-balance { margin-top: 8rpx; font-size: 22rpx; color: #8fa2a3; }
.load-more { margin-top: 28rpx; text-align: center; font-size: 24rpx; color: #8fa2a3; }
.more-link { color: #0aa59c; }
.muted { color: #8fa2a3; }
</style>
