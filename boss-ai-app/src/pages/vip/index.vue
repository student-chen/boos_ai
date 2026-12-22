<template>
  <view class="page">
    <view v-if="!store.token" class="card login-tip">
      <text class="tip-title">登录后查看会员与套餐</text>
      <text class="tip-desc">开通会员可提升沟通、投递与置顶权益</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="hero">
        <view class="hero-top">
          <view>
            <text class="hero-title">{{ role === 2 ? '招聘者套餐与资产' : '会员中心' }}</text>
            <view class="hero-status">
              <text class="badge" :class="{ active: membership?.vip }">{{ membership?.vip ? '已开通' : '未开通' }}</text>
              <text v-if="membership?.vip" class="hero-pkg">{{ membership.packageName }}</text>
            </view>
            <text v-if="membership?.vip && membership?.endAt" class="hero-sub">有效期至 {{ shortTime(membership.endAt) }}</text>
          </view>
          <view class="hero-actions">
            <text class="hero-link" @click="goOrders">我的订单 ›</text>
          </view>
        </view>
        <view v-if="store.isRecruiter" class="role-switch">
          <text class="role-tip">当前购买身份</text>
          <view class="role-chips">
            <text class="role-chip" :class="{ on: role === 1 }" @click="switchRole(1)">求职者</text>
            <text class="role-chip" :class="{ on: role === 2 }" @click="switchRole(2)">招聘者</text>
          </view>
        </view>
      </view>

      <view class="card">
        <text class="section-title">{{ role === 2 ? '招聘权益' : '我的权益' }}</text>
        <view class="benefit-grid">
          <view v-for="b in benefitItems" :key="b.label" class="benefit-item">
            <text class="benefit-val">{{ b.value }}</text>
            <text class="benefit-label">{{ b.label }}</text>
          </view>
        </view>
      </view>

      <view class="group-tabs">
        <text
          v-for="g in groups"
          :key="g.value"
          class="group-tab"
          :class="{ on: activeGroup === String(g.value) }"
          @click="activeGroup = String(g.value)"
        >{{ g.label }}</text>
      </view>

      <view v-if="loading && !packages.length" class="card empty">加载中...</view>
      <view v-else-if="!tabPackages.length" class="card empty">暂无可购买商品</view>
      <view v-for="p in tabPackages" :key="p.id" class="pkg-card" :class="{ current: isCurrent(p) }">
        <view class="pkg-head">
          <text class="pkg-name">{{ p.name }}</text>
          <text class="pkg-type">{{ p.packageTypeText || packageTypeText(p.packageType) }}</text>
          <text v-if="isCurrent(p)" class="pkg-current">当前套餐</text>
        </view>
        <text class="pkg-desc">{{ p.description || '—' }}</text>
        <view class="pkg-tags">
          <text v-for="t in grantTags(p.grantConfig)" :key="t" class="pkg-tag">{{ t }}</text>
        </view>
        <view class="pkg-foot">
          <view class="pkg-price">
            <text class="price-now">¥{{ yuan(p.price) }}</text>
            <text v-if="p.originalPrice && p.originalPrice > p.price" class="price-origin">¥{{ yuan(p.originalPrice) }}</text>
            <text v-if="p.durationDays" class="pkg-meta">{{ p.durationDays }} 天</text>
            <text v-if="p.quantity && p.quantity > 1" class="pkg-meta">{{ p.quantity }} 份</text>
          </view>
          <button
            class="buy-btn"
            :class="{ ghost: p.purchasable === false }"
            size="mini"
            :disabled="p.purchasable === false"
            @click="buy(p)"
          >{{ p.purchasable === false ? '暂不可购买' : buyLabel(p) }}</button>
        </view>
      </view>

      <view class="card">
        <view class="section-head">
          <text class="section-title">我的资产</text>
          <text class="more" @click="goAssets">资产流水 ›</text>
        </view>
        <view class="asset-grid">
          <view v-for="a in assetList" :key="a.assetType" class="asset-item">
            <text class="asset-val">{{ a.balance }}</text>
            <text class="asset-name">{{ a.assetName || assetName(a.assetType) }}</text>
          </view>
        </view>
      </view>

      <view class="foot-tip">演示环境使用 Mock 支付：提交订单后在收银台点击「模拟支付成功」即可完成支付并发放权益。</view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { paymentApi } from '@/api/payment'
import { PACKAGE_GROUPS, assetName, grantTags, packageTypeText, shortTime, yuan } from '@/utils/pay'

const store = useUserStore()

const role = ref(1)
const loading = ref(false)
const membership = ref<any>(null)
const assetsData = ref<any>(null)
const packages = ref<any[]>([])
const activeGroup = ref('1')

const benefitItems = computed(() => {
  const b = membership.value?.benefits || {}
  if (role.value === 2) {
    return [
      { label: '在线职位额度', value: b.jobQuota ?? 0 },
      { label: '每日刷新次数', value: b.refreshDaily ?? 0 },
      { label: '每日赠送直豆', value: b.coinPerDay ?? 0 },
      { label: '高级筛选', value: b.advancedSearch ? '已解锁' : '未解锁' },
      { label: '每日沟通上限', value: b.chatDailyLimit ?? 0 },
      { label: '每日联系方式交换', value: b.contactExchangeDaily ?? 0 }
    ]
  }
  return [
    { label: '每日沟通上限', value: b.chatDailyLimit ?? 0 },
    { label: '每日联系方式交换', value: b.contactExchangeDaily ?? 0 },
    { label: '简历置顶次数', value: b.resumeTop ?? 0 },
    { label: '每日投递上限', value: b.applyDailyLimit ?? 0 }
  ]
})

const assetList = computed<any[]>(() => assetsData.value?.assets || [])

const groups = computed(() => {
  const present = new Set(packages.value.map((p) => Number(p.packageType)))
  return PACKAGE_GROUPS.filter((g) => present.has(g.value))
})

const tabPackages = computed(() => packages.value.filter((p) => String(p.packageType) === activeGroup.value))

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goOrders() {
  uni.navigateTo({ url: `/pages/vip/orders?role=${role.value}` })
}
function goAssets() {
  uni.navigateTo({ url: `/pages/vip/assets?role=${role.value}` })
}

function switchRole(r: number) {
  if (role.value === r) return
  role.value = r
  loadAll()
}

function isCurrent(p: any) {
  return role.value === 1 && membership.value?.packageId && String(membership.value.packageId) === String(p.id)
}

function buyLabel(p: any) {
  if (Number(p.packageType) === 1) return membership.value?.vip ? '立即续费' : '立即开通'
  return '立即购买'
}

function buy(p: any) {
  uni.navigateTo({
    url: `/pages/vip/pay?packageId=${p.id}&userType=${p.userType || role.value}&role=${role.value}`
  })
}

async function loadAll() {
  if (!store.token) return
  loading.value = true
  try {
    const [m, a, pk] = await Promise.all([
      paymentApi.membership({ userRole: role.value }),
      paymentApi.assets({ userRole: role.value }),
      paymentApi.packages({ userType: role.value })
    ])
    membership.value = m
    assetsData.value = a
    packages.value = pk?.list || []
    if (!groups.value.some((g) => String(g.value) === activeGroup.value)) {
      activeGroup.value = groups.value.length ? String(groups.value[0].value) : '1'
    }
  } catch {
    /* 错误提示由 request 层统一 toast */
  } finally {
    loading.value = false
  }
}

onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      return
    }
  }
  role.value = store.isRecruiter ? 2 : 1
  await loadAll()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 48rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.login-tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; }
.tip-title { font-size: 32rpx; font-weight: 600; }
.tip-desc { margin-top: 12rpx; color: #8fa2a3; font-size: 24rpx; }
.mt { margin-top: 28rpx; }
.hero { background: linear-gradient(135deg, #0aa59c, #4dc2ba); color: #fff; border-radius: 20rpx; padding: 36rpx 32rpx; }
.hero-top { display: flex; justify-content: space-between; align-items: flex-start; }
.hero-title { font-size: 38rpx; font-weight: 700; }
.hero-status { margin-top: 14rpx; display: flex; align-items: center; flex-wrap: wrap; }
.badge { font-size: 22rpx; padding: 4rpx 16rpx; border-radius: 20rpx; background: rgba(255, 255, 255, 0.25); margin-right: 14rpx; }
.badge.active { background: #ffd666; color: #7a4f01; font-weight: 600; }
.hero-pkg { font-size: 28rpx; font-weight: 600; }
.hero-sub { display: block; margin-top: 10rpx; font-size: 24rpx; opacity: 0.9; }
.hero-link { font-size: 26rpx; opacity: 0.95; }
.role-switch { margin-top: 26rpx; padding-top: 22rpx; border-top: 1rpx solid rgba(255, 255, 255, 0.25); display: flex; align-items: center; justify-content: space-between; }
.role-tip { font-size: 24rpx; opacity: 0.9; }
.role-chips { display: flex; }
.role-chip { font-size: 24rpx; padding: 8rpx 26rpx; border-radius: 28rpx; background: rgba(255, 255, 255, 0.2); margin-left: 14rpx; }
.role-chip.on { background: #fff; color: #0aa59c; font-weight: 600; }
.section-title { font-size: 30rpx; font-weight: 600; }
.section-head { display: flex; justify-content: space-between; align-items: center; }
.more { color: #0aa59c; font-size: 26rpx; }
.benefit-grid { display: flex; flex-wrap: wrap; margin-top: 18rpx; }
.benefit-item { width: 33.33%; padding: 18rpx 0; display: flex; flex-direction: column; align-items: center; }
.benefit-val { font-size: 32rpx; font-weight: 700; color: #0aa59c; }
.benefit-label { margin-top: 8rpx; font-size: 22rpx; color: #8fa2a3; }
.group-tabs { display: flex; flex-wrap: wrap; margin-top: 26rpx; }
.group-tab { font-size: 26rpx; padding: 12rpx 28rpx; border-radius: 32rpx; background: #fff; color: #5f7375; margin: 0 16rpx 14rpx 0; }
.group-tab.on { background: #0aa59c; color: #fff; font-weight: 600; }
.empty { text-align: center; color: #8fa2a3; padding: 48rpx 0; }
.pkg-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; border: 2rpx solid transparent; }
.pkg-card.current { border-color: #0aa59c; }
.pkg-head { display: flex; align-items: center; flex-wrap: wrap; }
.pkg-name { font-size: 32rpx; font-weight: 600; margin-right: 14rpx; }
.pkg-type { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.pkg-current { font-size: 22rpx; color: #fff; background: #0aa59c; padding: 4rpx 14rpx; border-radius: 8rpx; margin-left: 10rpx; }
.pkg-desc { display: block; margin-top: 12rpx; font-size: 24rpx; color: #8fa2a3; line-height: 1.6; }
.pkg-tags { display: flex; flex-wrap: wrap; margin-top: 14rpx; }
.pkg-tag { font-size: 22rpx; color: #67c23a; border: 1rpx solid #b3e19d; background: #f0f9eb; padding: 4rpx 14rpx; border-radius: 8rpx; margin: 0 12rpx 10rpx 0; }
.pkg-foot { margin-top: 16rpx; display: flex; justify-content: space-between; align-items: center; }
.pkg-price { display: flex; align-items: baseline; flex-wrap: wrap; }
.price-now { color: #ff6b00; font-size: 40rpx; font-weight: 700; }
.price-origin { margin-left: 12rpx; color: #a9b8b9; font-size: 24rpx; text-decoration: line-through; }
.pkg-meta { margin-left: 14rpx; color: #8fa2a3; font-size: 22rpx; }
.buy-btn { margin: 0; background: #0aa59c; color: #fff; font-size: 26rpx; border-radius: 32rpx; padding: 0 36rpx; line-height: 60rpx; }
.buy-btn.ghost { background: #a9b8b9; }
.asset-grid { display: flex; flex-wrap: wrap; margin-top: 16rpx; }
.asset-item { width: 33.33%; padding: 18rpx 0; display: flex; flex-direction: column; align-items: center; }
.asset-val { font-size: 34rpx; font-weight: 700; }
.asset-name { margin-top: 8rpx; font-size: 22rpx; color: #8fa2a3; }
.foot-tip { margin-top: 24rpx; color: #8fa2a3; font-size: 22rpx; line-height: 1.6; text-align: center; }
</style>
