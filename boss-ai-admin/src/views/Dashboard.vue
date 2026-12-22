<template>
  <div class="dash-page">
    <section class="dash-hero">
      <div class="hero-grid"></div>
      <div class="hero-glow"></div>
      <div class="hero-copy">
        <p class="hero-eyebrow">BOSS AI 直聘 · 运营控制台</p>
        <h1>工作台</h1>
        <p class="hero-sub">实时掌握待办审核、招聘业务与交易数据，高效推进平台运营。</p>
        <div class="hero-meta">
          <span class="meta-pill"><i class="meta-dot"></i>数据时间：{{ summary?.generatedAt || '-' }}</span>
          <span class="meta-pill">当前管理员：{{ store.admin?.nickname || store.admin?.username || '-' }}</span>
        </div>
      </div>
      <div class="hero-side">
        <div class="hero-controls">
          <span class="controls-label">趋势周期</span>
          <el-select v-model="days" class="day-select" style="width: 112px" @change="loadTrend">
            <el-option :value="7" label="近 7 天" />
            <el-option :value="14" label="近 14 天" />
            <el-option :value="30" label="近 30 天" />
          </el-select>
          <el-button class="refresh-btn" :loading="loading" @click="loadAll">刷新数据</el-button>
        </div>
        <div class="hero-quick">
          <div class="quick-item">
            <b>{{ period.applications }}</b>
            <span>近 {{ days }} 天投递</span>
          </div>
          <div class="quick-item">
            <b>{{ period.newUsers }}</b>
            <span>近 {{ days }} 天新增用户</span>
          </div>
          <div class="quick-item">
            <b>{{ yuanUnit(period.paidAmount) }}</b>
            <span>近 {{ days }} 天支付金额</span>
          </div>
        </div>
      </div>
    </section>

    <section class="panel">
      <div class="panel-head">
        <div>
          <h2>待办事项</h2>
          <p>需要及时处理的审核与用户反馈</p>
        </div>
        <span class="todo-total" :class="{ 'is-zero': todoTotal === 0 }">
          {{ todoTotal > 0 ? `${todoTotal} 项待处理` : '全部已处理' }}
        </span>
      </div>
      <div class="todo-grid">
        <button
          v-for="t in todoCards"
          :key="t.label"
          type="button"
          class="todo-card"
          :class="{ 'has-todo': Number(t.value) > 0 }"
          @click="go(t.perm)"
        >
          <span class="todo-icon" :class="'tone-' + t.tone">{{ t.glyph }}</span>
          <span class="todo-info">
            <span class="todo-label">{{ t.label }}</span>
            <b class="todo-value">{{ t.value }}</b>
          </span>
          <span class="todo-arrow">前往处理 →</span>
        </button>
      </div>
    </section>

    <div class="two-col">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h2>今日数据</h2>
            <p>今日新增与实时交易概览</p>
          </div>
          <span class="panel-badge">实时</span>
        </div>
        <div class="metric-grid">
          <div v-for="m in todayCards" :key="m.label" class="metric-card">
            <span class="metric-icon" :class="'tone-' + m.tone">{{ m.glyph }}</span>
            <div class="metric-body">
              <span class="metric-label">{{ m.label }}</span>
              <b class="metric-value">{{ m.value }}</b>
            </div>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <div>
            <h2>累计数据</h2>
            <p>平台整体规模与交易沉淀</p>
          </div>
          <span class="panel-badge is-soft">累计</span>
        </div>
        <div class="metric-grid">
          <div v-for="m in totalCards" :key="m.label" class="metric-card">
            <span class="metric-icon" :class="'tone-' + m.tone">{{ m.glyph }}</span>
            <div class="metric-body">
              <span class="metric-label">{{ m.label }}</span>
              <b class="metric-value">{{ m.value }}</b>
            </div>
          </div>
        </div>
      </section>
    </div>

    <section class="panel trend-panel">
      <div class="panel-head">
        <div>
          <h2>趋势概览</h2>
          <p>近 {{ days }} 天核心业务指标变化</p>
        </div>
        <span class="panel-badge is-soft">近 {{ days }} 天</span>
      </div>
      <div class="trend-summary">
        <div class="trend-chip">
          <span>新增用户</span>
          <b>{{ period.newUsers }}</b>
        </div>
        <div class="trend-chip">
          <span>新增职位</span>
          <b>{{ period.newJobs }}</b>
        </div>
        <div class="trend-chip">
          <span>投递数</span>
          <b>{{ period.applications }}</b>
        </div>
        <div class="trend-chip">
          <span>会话数</span>
          <b>{{ period.conversations }}</b>
        </div>
        <div class="trend-chip">
          <span>支付金额</span>
          <b>{{ yuanUnit(period.paidAmount) }}</b>
        </div>
      </div>
      <el-table :data="series" v-loading="loading" class="trend-table" border size="small">
        <el-table-column prop="date" label="日期" width="120" />
        <el-table-column prop="newUsers" label="新增用户" />
        <el-table-column prop="newJobs" label="新增职位" />
        <el-table-column prop="applications" label="投递数" />
        <el-table-column prop="conversations" label="会话数" />
        <el-table-column label="支付金额">
          <template #default="{ row }">{{ yuanUnit(row.paidAmount) }}</template>
        </el-table-column>
        <el-table-column prop="orderCount" label="支付订单" />
      </el-table>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { adminApi } from '@/api/admin'
import { useAdminStore } from '@/stores/admin'
import { yuanUnit } from '@/utils/format'

const store = useAdminStore()
const router = useRouter()
const loading = ref(false)
const days = ref(7)
const summary = ref<any>(null)
const series = ref<any[]>([])

const todoCards = computed(() => {
  const t = summary.value?.todos || {}
  return [
    { label: '企业认证待审核', value: t.companyAudits ?? 0, perm: 'company:audit:list', glyph: '企', tone: 'teal' },
    { label: '职位待审核', value: t.jobAudits ?? 0, perm: 'job:audit:list', glyph: '职', tone: 'blue' },
    { label: '举报待受理', value: t.reports ?? 0, perm: 'risk:report:list', glyph: '报', tone: 'orange' },
    { label: '退款待处理', value: t.refunds ?? 0, perm: 'trade:refund:list', glyph: '退', tone: 'rose' },
    { label: '反馈待回复', value: t.feedbacks ?? 0, perm: 'cms:feedback:list', glyph: '馈', tone: 'purple' }
  ]
})

const todoTotal = computed(() => todoCards.value.reduce((sum, t) => sum + (Number(t.value) || 0), 0))

const todayCards = computed(() => {
  const t = summary.value?.today || {}
  return [
    { label: '新增用户', value: t.newUsers ?? 0, glyph: '用', tone: 'teal' },
    { label: '新增职位', value: t.newJobs ?? 0, glyph: '职', tone: 'blue' },
    { label: '新增投递', value: t.applications ?? 0, glyph: '投', tone: 'green' },
    { label: '新增会话', value: t.conversations ?? 0, glyph: '聊', tone: 'purple' },
    { label: '今日支付金额', value: yuanUnit(t.paidAmount), glyph: '¥', tone: 'orange' },
    { label: '今日支付订单', value: t.orderCount ?? 0, glyph: '单', tone: 'amber' }
  ]
})

const totalCards = computed(() => {
  const t = summary.value?.totals || {}
  return [
    { label: '求职者总数', value: t.users ?? 0, glyph: '求', tone: 'teal' },
    { label: '招聘者总数', value: t.recruiters ?? 0, glyph: '招', tone: 'blue' },
    { label: '企业总数', value: t.companies ?? 0, glyph: '企', tone: 'purple' },
    { label: '在线职位', value: t.onlineJobs ?? 0, glyph: '位', tone: 'green' },
    { label: '累计支付金额', value: yuanUnit(t.totalPaidAmount), glyph: '¥', tone: 'orange' },
    { label: '累计支付订单', value: t.totalPaidOrders ?? 0, glyph: '单', tone: 'amber' },
    { label: '累计退款金额', value: yuanUnit(t.totalRefundAmount), glyph: '退', tone: 'rose' }
  ]
})

const period = computed(() => {
  const out = { newUsers: 0, newJobs: 0, applications: 0, conversations: 0, paidAmount: 0 }
  for (const row of series.value || []) {
    out.newUsers += Number(row.newUsers) || 0
    out.newJobs += Number(row.newJobs) || 0
    out.applications += Number(row.applications) || 0
    out.conversations += Number(row.conversations) || 0
    out.paidAmount += Number(row.paidAmount) || 0
  }
  return out
})

function flatten(list: any[]): any[] {
  const out: any[] = []
  for (const m of list || []) {
    out.push(m)
    if (m.children) out.push(...flatten(m.children))
  }
  return out
}

function go(perm: string) {
  const menu = flatten(store.menus).find((m) => m.perms === perm)
  if (!menu) return
  if (menu.component === 'dashboard/index') router.push('/dashboard')
  else router.push('/page/' + menu.id)
}

async function loadTrend() {
  try {
    const res: any = await adminApi.dashboard.trend(days.value)
    series.value = (res && res.series) || []
  } catch {
    series.value = []
  }
}

async function loadAll() {
  loading.value = true
  try {
    const res: any = await adminApi.dashboard.summary()
    summary.value = res || null
    await loadTrend()
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.dash-page {
  --brand: #0aa59c;
  --brand-deep: #07857f;
  --ink: #143336;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-bottom: 4px;
  color: #23383b;
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
}
.dash-page * {
  box-sizing: border-box;
}

.dash-hero {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 26px 28px;
  border-radius: 18px;
  background: linear-gradient(135deg, #062f37 0%, #0a4f56 46%, #0b9a92 100%);
  color: #fff;
  box-shadow: 0 16px 38px rgba(7, 59, 67, 0.18);
}
.hero-grid {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.055) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.055) 1px, transparent 1px);
  background-size: 40px 40px;
  -webkit-mask-image: linear-gradient(120deg, #000 0%, transparent 75%);
  mask-image: linear-gradient(120deg, #000 0%, transparent 75%);
  pointer-events: none;
}
.hero-glow {
  position: absolute;
  right: -100px;
  top: -140px;
  width: 340px;
  height: 340px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(72, 225, 210, 0.34) 0%, rgba(72, 225, 210, 0) 70%);
  pointer-events: none;
}
.hero-copy,
.hero-side {
  position: relative;
  z-index: 1;
}
.hero-copy {
  min-width: 0;
}
.hero-eyebrow {
  margin: 0;
  color: #9cf0e7;
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 1.6px;
}
.hero-copy h1 {
  margin: 8px 0 0;
  font-size: 28px;
  font-weight: 800;
  letter-spacing: 1px;
  line-height: 1.25;
}
.hero-sub {
  margin: 8px 0 0;
  color: rgba(255, 255, 255, 0.74);
  font-size: 13px;
  line-height: 1.7;
}
.hero-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}
.meta-pill {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  background: rgba(255, 255, 255, 0.09);
  color: rgba(255, 255, 255, 0.82);
  font-size: 11.5px;
  line-height: 1.4;
}
.meta-dot {
  width: 6px;
  height: 6px;
  margin-right: 6px;
  border-radius: 50%;
  background: #5ef0df;
  box-shadow: 0 0 0 3px rgba(94, 240, 223, 0.16);
}

.hero-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 12px;
  flex-shrink: 0;
}
.hero-controls {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 14px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  background: rgba(255, 255, 255, 0.1);
  backdrop-filter: blur(6px);
}
.controls-label {
  padding: 0 4px 0 6px;
  color: rgba(255, 255, 255, 0.72);
  font-size: 12px;
  white-space: nowrap;
}
.refresh-btn {
  border: none !important;
  background: #fff !important;
  color: #07857f !important;
  font-weight: 600;
}
.refresh-btn:hover,
.refresh-btn:focus {
  background: #eaf8f7 !important;
  color: #07857f !important;
}
.hero-quick {
  display: flex;
  align-items: center;
  gap: 8px;
}
.quick-item {
  min-width: 104px;
  padding: 9px 12px;
  border-radius: 12px;
  border: 1px solid rgba(255, 255, 255, 0.13);
  background: rgba(255, 255, 255, 0.08);
}
.quick-item b {
  display: block;
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.3;
  white-space: nowrap;
}
.quick-item span {
  display: block;
  margin-top: 2px;
  color: rgba(255, 255, 255, 0.6);
  font-size: 11px;
  line-height: 1.35;
  white-space: nowrap;
}

.panel {
  padding: 20px 22px;
  border-radius: 16px;
  border: 1px solid rgba(11, 59, 67, 0.06);
  background: #fff;
  box-shadow: 0 6px 24px rgba(11, 59, 67, 0.05);
}
.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}
.panel-head h2 {
  margin: 0;
  color: var(--ink);
  font-size: 16.5px;
  font-weight: 700;
  letter-spacing: 0.3px;
}
.panel-head p {
  margin: 4px 0 0;
  color: #8a9d9e;
  font-size: 12.5px;
  line-height: 1.5;
}
.panel-badge {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  border-radius: 999px;
  background: #e7f8f6;
  color: #078f88;
  font-size: 11.5px;
  font-weight: 600;
  white-space: nowrap;
}
.panel-badge.is-soft {
  background: #f1f6f6;
  color: #668081;
}
.todo-total {
  display: inline-flex;
  align-items: center;
  padding: 4px 11px;
  border-radius: 999px;
  background: #fff4e4;
  color: #d97d0d;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.todo-total.is-zero {
  background: #eaf8f4;
  color: #159169;
}

.todo-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}
.todo-card {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
  padding: 14px;
  border-radius: 14px;
  border: 1px solid #e8f1f1;
  background: #f9fcfc;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: transform 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}
.todo-card:hover {
  transform: translateY(-2px);
  border-color: #a9ded9;
  background: #fff;
  box-shadow: 0 10px 22px rgba(10, 165, 156, 0.1);
}
.todo-card.has-todo {
  border-color: #f6ddb5;
  background: #fffcf6;
}
.todo-card.has-todo:hover {
  border-color: #f0c27a;
  box-shadow: 0 10px 22px rgba(240, 138, 29, 0.12);
}
.todo-icon,
.metric-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-weight: 700;
}
.todo-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  font-size: 15px;
}
.todo-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.todo-label {
  color: #647b7d;
  font-size: 12px;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.todo-value {
  margin-top: 3px;
  color: #173638;
  font-size: 22px;
  font-weight: 800;
  line-height: 1.2;
}
.todo-card.has-todo .todo-value {
  color: #e08a1a;
}
.todo-arrow {
  display: none;
  color: #d9820f;
  font-size: 11px;
  white-space: nowrap;
}

.two-col {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}
.metric-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(132px, 1fr));
  gap: 10px;
}
.metric-card {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 12px;
  border-radius: 12px;
  border: 1px solid #edf4f4;
  background: #f8fbfb;
}
.metric-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  font-size: 13px;
}
.metric-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.metric-label {
  color: #7d9294;
  font-size: 12px;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.metric-value {
  margin-top: 3px;
  color: #163336;
  font-size: 17px;
  font-weight: 800;
  line-height: 1.3;
  word-break: break-all;
}

.trend-summary {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 14px;
}
.trend-chip {
  padding: 11px 14px;
  border-radius: 12px;
  border: 1px solid #e8f2f2;
  background: linear-gradient(180deg, #fafdfd 0%, #f4fafa 100%);
}
.trend-chip span {
  display: block;
  color: #819596;
  font-size: 12px;
  line-height: 1.4;
}
.trend-chip b {
  display: block;
  margin-top: 4px;
  color: #0b6f6b;
  font-size: 18px;
  font-weight: 800;
  line-height: 1.3;
  word-break: break-all;
}
.trend-table {
  width: 100%;
  border-radius: 10px;
  overflow: hidden;
}
.trend-table :deep(th.el-table__cell) {
  background: #f0f8f8 !important;
  color: #486466;
  font-weight: 600;
}
.trend-table :deep(td.el-table__cell) {
  color: #314d4f;
}
.trend-table :deep(.el-table__row:hover > td.el-table__cell) {
  background: #f3fbfa !important;
}

.tone-teal {
  background: #e4f8f6;
  color: #078f88;
}
.tone-blue {
  background: #e8f2fd;
  color: #2678d6;
}
.tone-orange {
  background: #fff0e2;
  color: #d9780f;
}
.tone-purple {
  background: #f1ecfd;
  color: #7250c9;
}
.tone-green {
  background: #e8f8ee;
  color: #1a9c5c;
}
.tone-amber {
  background: #fff5da;
  color: #c1890e;
}
.tone-rose {
  background: #fdecef;
  color: #cf4d67;
}

@media (max-width: 1280px) {
  .todo-grid {
    grid-template-columns: repeat(auto-fit, minmax(176px, 1fr));
  }
  .two-col {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 960px) {
  .dash-hero {
    flex-direction: column;
    align-items: flex-start;
  }
  .hero-side {
    width: 100%;
    align-items: flex-start;
  }
  .trend-summary {
    grid-template-columns: repeat(auto-fit, minmax(130px, 1fr));
  }
}
@media (max-width: 640px) {
  .dash-hero {
    padding: 22px 20px;
  }
  .hero-controls {
    flex-wrap: wrap;
  }
  .hero-quick {
    flex-wrap: wrap;
  }
  .panel {
    padding: 18px 16px;
  }
  .todo-grid {
    grid-template-columns: 1fr;
  }
  .todo-arrow {
    display: inline;
  }
}
</style>
