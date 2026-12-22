<template>
  <div class="page-card vip-page">
    <el-card v-loading="loading" class="hero-card">
      <div class="hero">
        <div>
          <div class="hero-title">求职 VIP 会员</div>
          <div v-if="membership.vip" class="hero-sub">
            {{ membership.packageName || 'VIP 会员' }} · 有效期至 {{ shortTime(membership.endAt) }}
          </div>
          <div v-else class="hero-sub">开通会员，提升每日沟通与联系方式交换上限，解锁简历置顶等专属权益</div>
        </div>
        <div class="hero-actions">
          <el-tag :type="membership.vip ? 'success' : 'info'" effect="dark">{{ membership.vip ? '会员生效中' : '暂未开通' }}</el-tag>
          <el-button plain @click="$router.push('/me/orders')">我的订单</el-button>
          <el-button v-if="store.isRecruiter" plain type="primary" @click="$router.push('/recruiter/assets')">招聘者套餐与资产</el-button>
        </div>
      </div>
      <div class="benefit-grid">
        <div v-for="b in benefitItems" :key="b.label" class="benefit-item">
          <div class="benefit-val">{{ b.value }}</div>
          <div class="benefit-label">{{ b.label }}</div>
        </div>
      </div>
    </el-card>

    <el-card class="section-card">
      <template #header>
        <div class="section-head">
          <span class="section-title">VIP 套餐</span>
          <span class="section-tip">演示环境使用 Mock 支付，提交订单后可在收银台模拟支付成功</span>
        </div>
      </template>
      <div v-loading="pkgLoading" class="pkg-grid">
        <div
          v-for="p in packages"
          :key="p.id"
          class="pkg-card"
          :class="{ current: membership.packageId && String(membership.packageId) === String(p.id) }"
        >
          <div class="pkg-name">{{ p.name }}</div>
          <div class="pkg-desc">{{ p.description || '—' }}</div>
          <div class="pkg-price">
            <span class="currency">¥</span>
            <span class="amount">{{ yuan(p.price) }}</span>
            <span v-if="p.originalPrice && p.originalPrice > p.price" class="origin">¥{{ yuan(p.originalPrice) }}</span>
          </div>
          <div v-if="p.durationDays" class="pkg-meta">有效期 {{ p.durationDays }} 天 · 折合 ¥{{ monthPrice(p) }}/月</div>
          <div class="pkg-tags">
            <el-tag v-for="t in grantTags(p.grantConfig)" :key="t" size="small" type="success" effect="plain">{{ t }}</el-tag>
          </div>
          <el-button type="primary" :disabled="p.purchasable === false" style="width: 100%" @click="buy(p)">
            {{ membership.vip ? '立即续费' : '立即开通' }}
          </el-button>
        </div>
        <el-empty v-if="!pkgLoading && !packages.length" description="暂无可购买套餐" />
      </div>
    </el-card>

    <el-card class="section-card">
      <template #header>
        <div class="section-head">
          <span class="section-title">我的资产</span>
          <el-button link type="primary" @click="$router.push('/me/orders')">查看订单记录</el-button>
        </div>
      </template>
      <div class="asset-row">
        <div v-for="a in assets.assets || []" :key="a.assetType" class="asset-item">
          <div class="asset-val">{{ a.balance }}</div>
          <div class="asset-name">{{ a.assetName || assetName(a.assetType) }}</div>
        </div>
      </div>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        style="margin-top: 14px"
        title="会员套餐支付成功后立即生效，沟通上限、联系方式交换、简历置顶等权益自动按最高等级计算；每日赠送直豆由定时任务发放。"
      />
    </el-card>

    <PayDialog v-model="payVisible" :pkg="selectedPkg" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { paymentApi } from '@/api'
import { assetName, grantTags, shortTime, yuan } from '@/utils/pay'
import { useUserStore } from '@/stores/user'
import PayDialog from '@/components/PayDialog.vue'

const store = useUserStore()
const loading = ref(false)
const pkgLoading = ref(false)
const membership = reactive<any>({ vip: false, endAt: null, packageName: null, packageId: null, benefits: {} })
const assets = reactive<any>({ assets: [] })
const packages = ref<any[]>([])
const payVisible = ref(false)
const selectedPkg = ref<any>(null)

const benefitItems = computed(() => {
  const b = membership.benefits || {}
  return [
    { label: '每日沟通上限', value: `${b.chatDailyLimit ?? '-'} 次` },
    { label: '每日联系方式交换', value: `${b.contactExchangeDaily ?? '-'} 次` },
    { label: '简历置顶次数', value: `${b.resumeTop ?? 0} 次` },
    { label: '每日投递上限', value: `${b.applyDailyLimit ?? '-'} 次` }
  ]
})

function monthPrice(p: any) {
  const days = Number(p.durationDays || 0)
  if (!days) return yuan(p.price)
  const months = days / 30
  return (Number(p.price || 0) / 100 / months).toFixed(1)
}

async function loadMembership() {
  loading.value = true
  try {
    const [m, a] = await Promise.all([
      paymentApi.membership({ userRole: 1 }),
      paymentApi.assets({ userRole: 1 })
    ])
    Object.assign(membership, {
      vip: !!m?.vip,
      endAt: m?.endAt || null,
      packageName: m?.packageName || null,
      packageId: m?.packageId ?? null,
      benefits: m?.benefits || {}
    })
    assets.assets = a?.assets || []
  } finally {
    loading.value = false
  }
}

async function loadPackages() {
  pkgLoading.value = true
  try {
    const r = await paymentApi.packages({ userType: 1 })
    packages.value = r?.list || []
  } finally {
    pkgLoading.value = false
  }
}

function buy(p: any) {
  selectedPkg.value = p
  payVisible.value = true
}

onMounted(() => {
  loadMembership()
  loadPackages()
})
</script>

<style scoped>
.vip-page { max-width: 1080px; }
.hero-card { margin-bottom: 16px; }
.hero { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.hero-title { font-size: 22px; font-weight: 700; }
.hero-sub { color: #5f7375; margin-top: 8px; font-size: 14px; }
.hero-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.benefit-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-top: 20px; }
.benefit-item { background: #f2f8f8; border-radius: 8px; padding: 14px; text-align: center; }
.benefit-val { font-size: 20px; font-weight: 700; color: #0aa59c; }
.benefit-label { color: #8fa2a3; font-size: 12px; margin-top: 6px; }
.section-card { margin-bottom: 16px; }
.section-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.section-title { font-weight: 600; font-size: 15px; }
.section-tip { color: #8fa2a3; font-size: 12px; }
.pkg-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; min-height: 120px; }
.pkg-card { border: 1px solid #e8f0f0; border-radius: 10px; padding: 18px; display: flex; flex-direction: column; gap: 10px; background: #fff; }
.pkg-card.current { border-color: #0aa59c; box-shadow: 0 0 0 2px rgba(10, 165, 156, 0.12); }
.pkg-name { font-size: 16px; font-weight: 600; }
.pkg-desc { color: #8fa2a3; font-size: 13px; min-height: 36px; line-height: 1.5; }
.pkg-price { display: flex; align-items: baseline; gap: 6px; color: #ff6b00; }
.pkg-price .currency { font-size: 14px; font-weight: 600; }
.pkg-price .amount { font-size: 26px; font-weight: 700; line-height: 1; }
.pkg-price .origin { color: #8fa2a3; font-size: 12px; text-decoration: line-through; }
.pkg-meta { color: #8fa2a3; font-size: 12px; }
.pkg-tags { display: flex; flex-wrap: wrap; gap: 6px; min-height: 44px; align-content: flex-start; }
.asset-row { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; }
.asset-item { background: #f2f8f8; border-radius: 8px; padding: 14px; text-align: center; }
.asset-val { font-size: 20px; font-weight: 700; }
.asset-name { color: #8fa2a3; font-size: 12px; margin-top: 6px; }
@media (max-width: 900px) {
  .pkg-grid { grid-template-columns: 1fr; }
  .benefit-grid { grid-template-columns: repeat(2, 1fr); }
  .asset-row { grid-template-columns: repeat(2, 1fr); }
}
</style>
