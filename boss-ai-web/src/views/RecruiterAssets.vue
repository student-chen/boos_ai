<template>
  <div class="page-card assets-page">
    <el-card v-loading="loading" class="hero-card">
      <div class="hero">
        <div>
          <div class="hero-title">招聘者套餐与资产</div>
          <div v-if="membership.vip" class="hero-sub">
            {{ membership.packageName || '招聘者 VIP' }} · 有效期至 {{ shortTime(membership.endAt) }}
          </div>
          <div v-else class="hero-sub">开通招聘者会员或购买道具，提升职位展示与人才沟通效率</div>
        </div>
        <div class="hero-actions">
          <el-tag :type="membership.vip ? 'success' : 'info'" effect="dark">{{ membership.vip ? '会员生效中' : '暂未开通' }}</el-tag>
          <el-button plain @click="$router.push('/recruiter/orders')">订单记录</el-button>
          <el-button plain type="primary" @click="$router.push('/recruiter')">返回工作台</el-button>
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
          <span class="section-title">我的资产</span>
          <span class="section-tip">资产变动均由支付发放、权益扣减或后台调整产生</span>
        </div>
      </template>
      <div class="asset-row">
        <div v-for="a in assets.assets || []" :key="a.assetType" class="asset-item">
          <div class="asset-val">{{ a.balance }}</div>
          <div class="asset-name">{{ a.assetName || assetName(a.assetType) }}</div>
        </div>
      </div>
    </el-card>

    <el-card class="section-card">
      <template #header>
        <div class="section-head">
          <span class="section-title">套餐与道具</span>
          <span class="section-tip">演示环境使用 Mock 支付，提交订单后可在收银台模拟支付成功</span>
        </div>
      </template>
      <el-tabs v-model="activeTab">
        <el-tab-pane v-for="g in PACKAGE_GROUPS" :key="g.value" :label="g.label" :name="String(g.value)" />
      </el-tabs>
      <div v-loading="pkgLoading" class="pkg-grid">
        <div v-for="p in tabPackages" :key="p.id" class="pkg-card" :class="{ current: membership.packageId && String(membership.packageId) === String(p.id) }">
          <div class="pkg-name">{{ p.name }}</div>
          <div class="pkg-desc">{{ p.description || '—' }}</div>
          <div class="pkg-price">
            <span class="currency">¥</span>
            <span class="amount">{{ yuan(p.price) }}</span>
            <span v-if="p.originalPrice && p.originalPrice > p.price" class="origin">¥{{ yuan(p.originalPrice) }}</span>
          </div>
          <div v-if="p.durationDays" class="pkg-meta">有效期 {{ p.durationDays }} 天</div>
          <div v-else-if="p.quantity > 1" class="pkg-meta">包含 {{ p.quantity }} 份</div>
          <div class="pkg-tags">
            <el-tag v-for="t in grantTags(p.grantConfig)" :key="t" size="small" type="success" effect="plain">{{ t }}</el-tag>
          </div>
          <el-button type="primary" :disabled="p.purchasable === false" style="width: 100%" @click="buy(p)">立即购买</el-button>
        </div>
        <el-empty v-if="!pkgLoading && !tabPackages.length" description="该分类暂无可购买商品" />
      </div>
    </el-card>

    <el-card class="section-card">
      <template #header>
        <div class="section-head">
          <span class="section-title">资产流水</span>
          <div class="log-actions">
            <el-select v-model="assetTypeFilter" placeholder="全部资产" clearable style="width: 140px" @change="onLogFilterChange">
              <el-option v-for="t in ASSET_TYPES" :key="t.value" :label="t.label" :value="t.value" />
            </el-select>
            <el-button :loading="logLoading" @click="loadLogs">刷新</el-button>
          </div>
        </div>
      </template>
      <el-table v-loading="logLoading" :data="logs" border stripe>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ shortTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="资产" width="120">
          <template #default="{ row }">{{ row.assetName || assetName(row.assetType) }}</template>
        </el-table-column>
        <el-table-column label="变动" width="100" align="right">
          <template #default="{ row }">
            <span :class="Number(row.changeAmount) >= 0 ? 'delta-plus' : 'delta-minus'">
              {{ Number(row.changeAmount) > 0 ? '+' : '' }}{{ row.changeAmount }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="变动后余额" width="110" align="right">
          <template #default="{ row }">{{ row.balanceAfter }}</template>
        </el-table-column>
        <el-table-column label="业务类型" width="130">
          <template #default="{ row }">{{ bizTypeText(row.bizType) }}</template>
        </el-table-column>
        <el-table-column label="备注 / 业务单号" min-width="200">
          <template #default="{ row }">
            <div>{{ row.remark || '—' }}</div>
            <div v-if="row.bizId" class="biz-id">{{ row.bizId }}</div>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无资产流水" />
        </template>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="logPageNum"
          v-model:page-size="logPageSize"
          :total="logTotal"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadLogs"
          @size-change="onLogSizeChange"
        />
      </div>
    </el-card>

    <PayDialog v-model="payVisible" :pkg="selectedPkg" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { paymentApi } from '@/api'
import { PACKAGE_GROUPS, assetName, bizTypeText, grantTags, shortTime, yuan } from '@/utils/pay'
import PayDialog from '@/components/PayDialog.vue'

const ASSET_TYPES = [
  { value: 1, label: '直豆' },
  { value: 2, label: '简历下载券' },
  { value: 3, label: '置顶卡' },
  { value: 4, label: '加急卡' },
  { value: 5, label: '刷新卡' }
]

const loading = ref(false)
const pkgLoading = ref(false)
const logLoading = ref(false)
const membership = reactive<any>({ vip: false, endAt: null, packageName: null, packageId: null })
const benefits = reactive<any>({})
const assets = reactive<any>({ assets: [] })
const packages = ref<any[]>([])
const activeTab = ref('1')
const payVisible = ref(false)
const selectedPkg = ref<any>(null)

const logs = ref<any[]>([])
const logTotal = ref(0)
const logPageNum = ref(1)
const logPageSize = ref(10)
const assetTypeFilter = ref<number | ''>('')

const benefitItems = computed(() => [
  { label: '在线职位额度', value: benefits.jobQuota ?? '-' },
  { label: '每日刷新次数', value: benefits.refreshDaily ?? '-' },
  { label: '每日赠直豆', value: benefits.coinPerDay ?? 0 },
  { label: '高级筛选', value: benefits.advancedSearch ? '已解锁' : '未解锁' },
  { label: '每日沟通上限', value: benefits.chatDailyLimit ?? '-' },
  { label: '每日联系方式交换', value: benefits.contactExchangeDaily ?? '-' }
])

const tabPackages = computed(() => packages.value.filter((p) => String(p.packageType) === activeTab.value))

async function loadOverview() {
  loading.value = true
  try {
    const r = await paymentApi.assets({ userRole: 2 })
    const m = r?.membership || {}
    Object.assign(membership, {
      vip: !!m.vip,
      endAt: m.endAt || null,
      packageName: m.packageName || null,
      packageId: m.packageId ?? null
    })
    Object.assign(benefits, r?.benefits || {})
    assets.assets = r?.assets || []
  } catch {
    /* 错误提示由 request 拦截器统一处理 */
  } finally {
    loading.value = false
  }
}

async function loadPackages() {
  pkgLoading.value = true
  try {
    const r = await paymentApi.packages({ userType: 2 })
    packages.value = r?.list || []
  } catch {
    packages.value = []
  } finally {
    pkgLoading.value = false
  }
}

async function loadLogs() {
  logLoading.value = true
  try {
    const params: any = { userRole: 2, pageNum: logPageNum.value, pageSize: logPageSize.value }
    if (assetTypeFilter.value !== '') params.assetType = assetTypeFilter.value
    const r = await paymentApi.assetLogs(params)
    logs.value = r?.list || []
    logTotal.value = Number(r?.total || 0)
  } catch {
    logs.value = []
  } finally {
    logLoading.value = false
  }
}

function onLogFilterChange() {
  logPageNum.value = 1
  loadLogs()
}

function onLogSizeChange() {
  logPageNum.value = 1
  loadLogs()
}

function buy(p: any) {
  selectedPkg.value = p
  payVisible.value = true
}

onMounted(() => {
  loadOverview()
  loadPackages()
  loadLogs()
})
</script>

<style scoped>
.assets-page { max-width: 1100px; }
.hero-card { margin-bottom: 16px; }
.hero { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.hero-title { font-size: 22px; font-weight: 700; }
.hero-sub { color: #5f7375; margin-top: 8px; font-size: 14px; }
.hero-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.benefit-grid { display: grid; grid-template-columns: repeat(6, 1fr); gap: 12px; margin-top: 20px; }
.benefit-item { background: #f2f8f8; border-radius: 8px; padding: 14px 8px; text-align: center; }
.benefit-val { font-size: 18px; font-weight: 700; color: #0aa59c; }
.benefit-label { color: #8fa2a3; font-size: 12px; margin-top: 6px; }
.section-card { margin-bottom: 16px; }
.section-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.section-title { font-weight: 600; font-size: 15px; }
.section-tip { color: #8fa2a3; font-size: 12px; }
.asset-row { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; }
.asset-item { background: #f2f8f8; border-radius: 8px; padding: 14px; text-align: center; }
.asset-val { font-size: 22px; font-weight: 700; }
.asset-name { color: #8fa2a3; font-size: 12px; margin-top: 6px; }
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
.log-actions { display: flex; align-items: center; gap: 10px; }
.delta-plus { color: #67c23a; font-weight: 600; }
.delta-minus { color: #f56c6c; font-weight: 600; }
.biz-id { color: #8fa2a3; font-size: 12px; margin-top: 2px; word-break: break-all; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
@media (max-width: 900px) {
  .pkg-grid { grid-template-columns: 1fr; }
  .benefit-grid { grid-template-columns: repeat(2, 1fr); }
  .asset-row { grid-template-columns: repeat(2, 1fr); }
}
</style>
