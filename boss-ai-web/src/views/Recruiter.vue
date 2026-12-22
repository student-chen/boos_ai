<template>
  <div class="page-card">
    <el-card v-loading="loading" style="margin-bottom: 16px">
      <div class="hero">
        <div class="hero-left">
          <div class="hero-title">
            {{ company.name || '招聘者工作台' }}
            <el-tag v-if="company.id" :type="verifyStatusTag(company.verifyStatus)" style="margin-left: 10px">{{ verifyStatusText(company.verifyStatus) }}</el-tag>
          </div>
          <div class="muted" style="margin-top: 6px">
            {{ store.me?.recruiter?.realName || store.me?.nickname || '招聘者' }}
            <template v-if="store.me?.recruiter?.positionTitle"> · {{ store.me.recruiter.positionTitle }}</template>
            <template v-if="company.cityCode"> · {{ cityName(company.cityCode) }}</template>
          </div>
        </div>
        <div class="hero-actions">
          <el-button type="primary" @click="$router.push('/recruiter/jobs/new')">发布职位</el-button>
          <el-button @click="$router.push('/recruiter/analytics')">数据看板</el-button>
          <el-button plain @click="load">刷新</el-button>
        </div>
      </div>

      <el-alert v-if="!company.id" type="warning" show-icon :closable="false" style="margin-top: 14px"
        title="尚未绑定企业，请先完成企业入驻认证后再发布职位与管理候选人">
        <template #default>
          <el-button type="primary" size="small" style="margin-top: 8px" @click="$router.push('/recruiter/onboarding')">前往企业入驻认证</el-button>
        </template>
      </el-alert>
      <el-alert v-else-if="company.verifyStatus === 3" type="error" show-icon :closable="false" style="margin-top: 14px"
        :title="`企业认证被驳回：${company.verifyRemark || '请前往企业入驻认证修改资料后重新提交'}`">
        <template #default>
          <el-button type="primary" size="small" style="margin-top: 8px" @click="$router.push('/recruiter/onboarding')">去修改认证资料</el-button>
        </template>
      </el-alert>
      <el-alert v-else-if="company.verifyStatus !== 2" type="info" show-icon :closable="false" style="margin-top: 14px"
        title="企业尚未完成认证，发布职位前请先完成企业入驻认证并等待平台审核">
        <template #default>
          <el-button type="primary" size="small" style="margin-top: 8px" @click="$router.push('/recruiter/onboarding')">查看认证进度</el-button>
        </template>
      </el-alert>
    </el-card>

    <el-card v-loading="loading" style="margin-bottom: 16px">
      <div class="kpi-grid">
        <div class="kpi">
          <div class="kpi-num">{{ overview.onlineCount ?? 0 }}<span class="kpi-sub"> / {{ overview.onlineLimit ?? '-' }}</span></div>
          <div class="kpi-lbl">在线职位 / 上限</div>
        </div>
        <div class="kpi">
          <div class="kpi-num">{{ overview.pendingCount ?? 0 }}</div>
          <div class="kpi-lbl">待审核职位</div>
        </div>
        <div class="kpi">
          <div class="kpi-num">{{ overview.totalView ?? 0 }}</div>
          <div class="kpi-lbl">累计浏览</div>
        </div>
        <div class="kpi">
          <div class="kpi-num">{{ appStats.total ?? 0 }}</div>
          <div class="kpi-lbl">累计收到投递</div>
        </div>
        <div class="kpi hl">
          <div class="kpi-num">{{ appStats.todayNew ?? 0 }}</div>
          <div class="kpi-lbl">今日新候选人</div>
        </div>
        <div class="kpi hl">
          <div class="kpi-num">{{ pendingAppTotal }}</div>
          <div class="kpi-lbl">待查看投递</div>
        </div>
      </div>

      <div class="trend-mini" v-if="trendList.length">
        <div class="trend-title">近 7 天投递 / 面试趋势</div>
        <div class="trend-chart">
          <div v-for="d in trendList" :key="d.date" class="bar-col" :title="`${d.date} 投递 ${d.applyCount} / 面试 ${d.interviewCount}`">
            <div class="bars">
              <div class="bar apply" :style="{ height: barH(d.applyCount) }" />
              <div class="bar interview" :style="{ height: barH(d.interviewCount) }" />
            </div>
            <div class="bar-date">{{ String(d.date).slice(5) }}</div>
          </div>
        </div>
        <div class="legend">
          <span><i class="dot apply" />投递</span>
          <span><i class="dot interview" />面试邀约</span>
        </div>
      </div>
    </el-card>

    <el-card style="margin-bottom: 16px">
      <template #header>快捷入口</template>
      <div class="quick-grid">
        <div v-for="q in quickLinks" :key="q.path" class="quick-item" @click="$router.push(q.path)">
          <div class="quick-name">{{ q.name }}</div>
          <div class="quick-desc">{{ q.desc }}</div>
        </div>
      </div>
    </el-card>

    <div class="two-col">
      <el-card style="margin-bottom: 16px">
        <template #header>
          <div class="head-row">
            <span>待处理投递</span>
            <el-button link type="primary" @click="$router.push('/recruiter/candidates')">查看全部</el-button>
          </div>
        </template>
        <el-empty v-if="!pendingApps.length" description="暂无待处理投递" :image-size="60" />
        <div v-for="a in pendingApps" :key="a.id" class="mini-row">
          <div>
            <div class="mini-title">{{ a.candidate?.nickname || '候选人' }} <el-tag size="small" type="warning" style="margin-left: 6px">匹配 {{ a.matchScore }}</el-tag></div>
            <div class="muted">投递：{{ a.job?.title }} · {{ a.sourceText }} · {{ a.appliedAt }}</div>
          </div>
          <el-button size="small" type="primary" plain @click="$router.push('/recruiter/candidates')">去处理</el-button>
        </div>
      </el-card>

      <el-card style="margin-bottom: 16px">
        <template #header>
          <div class="head-row">
            <span>待确认面试</span>
            <el-button link type="primary" @click="$router.push('/recruiter/candidates?tab=interviews')">面试管理</el-button>
          </div>
        </template>
        <el-empty v-if="!pendingInterviews.length" description="暂无待确认面试" :image-size="60" />
        <div v-for="iv in pendingInterviews" :key="iv.id" class="mini-row">
          <div>
            <div class="mini-title">{{ iv.candidate?.nickname || '候选人' }} · {{ iv.jobTitle }} · 第 {{ iv.round }} 轮</div>
            <div class="muted">{{ iv.startTime }}（{{ iv.durationMin }} 分钟）· {{ iv.interviewTypeText }} · {{ iv.address || iv.meetingUrl || '地点待定' }}</div>
          </div>
          <el-tag size="small" type="warning">{{ iv.statusText }}</el-tag>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { applicationApi, jobApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { cityName } from '@/utils/job'
import { verifyStatusTag, verifyStatusText } from '@/utils/company'

const store = useUserStore()
const loading = ref(false)
const overview = ref<any>({})
const appStats = ref<any>({})
const trend = ref<any>({ list: [] })
const pendingApps = ref<any[]>([])
const pendingAppTotal = ref(0)
const pendingInterviews = ref<any[]>([])

const company = computed<any>(() => store.me?.company || {})
const trendList = computed<any[]>(() => trend.value.list || [])
const maxTrend = computed(() => {
  let m = 1
  for (const d of trendList.value) {
    m = Math.max(m, Number(d.applyCount) || 0, Number(d.interviewCount) || 0)
  }
  return m
})

const quickLinks = [
  { name: '发布职位', desc: '创建并提交审核新职位', path: '/recruiter/jobs/new' },
  { name: '职位管理', desc: '编辑、上下线、刷新与关闭职位', path: '/recruiter/jobs' },
  { name: '人才搜索', desc: '按技能/城市/经验搜索在线人才', path: '/talent' },
  { name: '推荐候选人', desc: '按职位智能推荐匹配人才', path: '/talent?tab=recommend' },
  { name: '候选人看板', desc: '投递候选人列表与状态流转', path: '/recruiter/candidates' },
  { name: '面试管理', desc: '面试邀请、改期、反馈与完成', path: '/recruiter/candidates?tab=interviews' },
  { name: '收藏候选人', desc: '管理收藏的人才与备注标签', path: '/recruiter/candidates?tab=favorites' },
  { name: '企业主页', desc: '维护企业资料、福利与照片', path: '/recruiter/company' },
  { name: '团队成员', desc: '邀请 HR/面试官、调整角色', path: '/recruiter/team' },
  { name: '数据看板', desc: '趋势、状态分布与招聘排行', path: '/recruiter/analytics' },
  { name: '套餐与资产', desc: '会员权益、道具卡与额度', path: '/recruiter/assets' },
  { name: '招聘者设置', desc: '名片资料、通知偏好与密码', path: '/recruiter/settings' }
]

function barH(v: any) {
  const n = Number(v) || 0
  if (n <= 0) return '2px'
  return Math.max(4, Math.round((n / maxTrend.value) * 70)) + 'px'
}

async function load() {
  loading.value = true
  try {
    if (!store.me) await store.fetchMe().catch(() => {})
    if (!store.me?.recruiter?.companyId) {
      overview.value = {}
      appStats.value = {}
      trend.value = { list: [] }
      pendingApps.value = []
      pendingInterviews.value = []
      pendingAppTotal.value = 0
      return
    }
    const [ov, st, tr, pa, iv] = await Promise.all([
      jobApi.overview().catch(() => ({})),
      applicationApi.recruiterStats().catch(() => ({})),
      applicationApi.recruiterTrend(7).catch(() => ({ list: [] })),
      applicationApi.recruiterApplications({ status: 0, pageNum: 1, pageSize: 5 }).catch(() => ({ list: [], total: 0 })),
      applicationApi.recruiterInterviews({ status: 0, pageNum: 1, pageSize: 5 }).catch(() => ({ list: [] }))
    ])
    overview.value = ov || {}
    appStats.value = st || {}
    trend.value = tr || { list: [] }
    pendingApps.value = pa?.list || []
    pendingAppTotal.value = Number(pa?.total) || 0
    pendingInterviews.value = iv?.list || []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.hero { display: flex; justify-content: space-between; align-items: center; gap: 16px; flex-wrap: wrap; }
.hero-title { font-size: 18px; font-weight: 700; display: flex; align-items: center; }
.hero-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.kpi-grid { display: grid; grid-template-columns: repeat(6, 1fr); gap: 12px; }
.kpi { background: #f2f8f8; border-radius: 8px; padding: 14px; text-align: center; }
.kpi.hl { background: #e8f8f7; }
.kpi-num { font-size: 22px; font-weight: 700; color: #1f2d2f; }
.kpi-sub { font-size: 13px; font-weight: 400; color: #8fa2a3; }
.kpi-lbl { font-size: 12px; color: #8fa2a3; margin-top: 6px; }
.trend-mini { margin-top: 14px; border-top: 1px dashed #e8f0f0; padding-top: 12px; }
.trend-title { font-size: 13px; color: #5f7375; font-weight: 600; margin-bottom: 8px; }
.trend-chart { display: flex; align-items: flex-end; gap: 10px; padding: 4px 0; }
.bar-col { flex: 1; max-width: 80px; text-align: center; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; }
.bars { display: flex; align-items: flex-end; gap: 3px; height: 74px; }
.bar { width: 10px; border-radius: 2px 2px 0 0; }
.bar.apply { background: #0aa59c; }
.bar.interview { background: #67c23a; }
.bar-date { font-size: 11px; color: #8fa2a3; margin-top: 4px; }
.legend { display: flex; gap: 14px; font-size: 12px; color: #5f7375; margin-top: 4px; }
.dot { display: inline-block; width: 10px; height: 10px; border-radius: 2px; margin-right: 4px; vertical-align: middle; }
.dot.apply { background: #0aa59c; }
.dot.interview { background: #67c23a; }
.quick-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; }
.quick-item { border: 1px solid #e8f0f0; border-radius: 8px; padding: 12px 14px; cursor: pointer; transition: all 0.15s; }
.quick-item:hover { border-color: #0aa59c; background: #e8f8f7; }
.quick-name { font-weight: 600; font-size: 14px; color: #1f2d2f; }
.quick-desc { font-size: 12px; color: #8fa2a3; margin-top: 4px; }
.two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
.mini-row { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 10px 0; border-bottom: 1px solid #edf4f4; }
.mini-row:last-child { border-bottom: none; }
.mini-title { font-weight: 600; font-size: 14px; }
.head-row { display: flex; justify-content: space-between; align-items: center; }
.muted { color: #8fa2a3; font-size: 12px; margin-top: 3px; }
@media (max-width: 1100px) {
  .kpi-grid { grid-template-columns: repeat(3, 1fr); }
  .quick-grid { grid-template-columns: repeat(2, 1fr); }
  .two-col { grid-template-columns: 1fr; }
}
</style>
