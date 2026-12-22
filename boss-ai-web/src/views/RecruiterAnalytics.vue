<template>
  <div class="page-card">
    <el-card v-loading="loading" style="margin-bottom: 16px">
      <template #header>
        <div class="head-row">
          <span>招聘数据看板</span>
          <el-button @click="loadAll">刷新数据</el-button>
        </div>
      </template>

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
          <div class="kpi-lbl">职位累计浏览</div>
        </div>
        <div class="kpi">
          <div class="kpi-num">{{ overview.totalApply ?? 0 }}</div>
          <div class="kpi-lbl">职位累计投递</div>
        </div>
        <div class="kpi">
          <div class="kpi-num">{{ overview.totalFavorite ?? 0 }}</div>
          <div class="kpi-lbl">职位累计收藏</div>
        </div>
        <div class="kpi">
          <div class="kpi-num">{{ overview.totalChat ?? 0 }}</div>
          <div class="kpi-lbl">累计沟通</div>
        </div>
        <div class="kpi hl">
          <div class="kpi-num">{{ appStats.todayNew ?? 0 }}</div>
          <div class="kpi-lbl">今日新增投递</div>
        </div>
        <div class="kpi hl">
          <div class="kpi-num">{{ appStats.total ?? 0 }}</div>
          <div class="kpi-lbl">累计收到投递</div>
        </div>
      </div>
    </el-card>

    <el-card v-loading="trendLoading" style="margin-bottom: 16px">
      <template #header>
        <div class="head-row">
          <span>投递与面试趋势</span>
          <el-radio-group v-model="trendDays" size="small" @change="loadTrend">
            <el-radio-button :label="7">近 7 天</el-radio-button>
            <el-radio-button :label="30">近 30 天</el-radio-button>
          </el-radio-group>
        </div>
      </template>
      <el-empty v-if="!trendList.length" description="暂无趋势数据" :image-size="60" />
      <template v-else>
        <div class="legend">
          <span><i class="dot apply" />投递</span>
          <span><i class="dot interview" />面试邀约</span>
          <span class="muted">{{ trend.startDate }} ~ {{ trend.endDate }}</span>
        </div>
        <div class="trend-chart">
          <div v-for="d in trendList" :key="d.date" class="bar-col" :title="`${d.date} 投递 ${d.applyCount} / 面试 ${d.interviewCount}`">
            <div class="bars">
              <div class="bar apply" :style="{ height: barH(d.applyCount) }" />
              <div class="bar interview" :style="{ height: barH(d.interviewCount) }" />
            </div>
            <div class="bar-num" v-if="Number(d.applyCount) + Number(d.interviewCount) > 0">{{ Number(d.applyCount) + Number(d.interviewCount) }}</div>
            <div class="bar-date">{{ shortDate(d.date) }}</div>
          </div>
        </div>
      </template>
    </el-card>

    <div class="two-col">
      <el-card style="margin-bottom: 16px">
        <template #header>投递状态分布</template>
        <el-empty v-if="!statusList.length" description="暂无投递" :image-size="60" />
        <div v-for="s in statusList" :key="s.status" class="dist-row">
          <div class="dist-label">{{ s.statusText }}</div>
          <div class="dist-track">
            <div class="dist-bar" :style="{ width: distW(s.count) }" />
          </div>
          <div class="dist-num">{{ s.count }}</div>
        </div>
      </el-card>

      <el-card style="margin-bottom: 16px">
        <template #header>团队成员招聘排行</template>
        <el-table :data="ranking.list || []" size="small" border>
          <el-table-column type="index" label="#" width="50" />
          <el-table-column label="招聘者" min-width="120">
            <template #default="{ row }">{{ row.name || ('招聘者 #' + row.recruiterId) }}</template>
          </el-table-column>
          <el-table-column label="投递" prop="applyCount" width="80" />
          <el-table-column label="录用" prop="hireCount" width="80" />
          <el-table-column label="不合适" prop="rejectCount" width="90" />
        </el-table>
      </el-card>
    </div>

    <el-card>
      <template #header>
        <div class="head-row">
          <span>职位效果明细</span>
          <el-button link type="primary" @click="$router.push('/recruiter/jobs')">前往职位管理</el-button>
        </div>
      </template>
      <el-table :data="jobs" v-loading="loading" size="small">
        <el-table-column label="职位" min-width="200">
          <template #default="{ row }">
            <div style="font-weight: 600">{{ row.title }}</div>
            <div class="muted">{{ row.categoryName }} · {{ row.jobNo }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="jobStatusTag(row.status)" size="small">{{ jobStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="浏览" prop="viewCount" width="80" />
        <el-table-column label="收藏" prop="favoriteCount" width="80" />
        <el-table-column label="沟通" prop="chatCount" width="80" />
        <el-table-column label="投递" prop="applyCount" width="80" />
        <el-table-column label="投递转化率" width="110">
          <template #default="{ row }">{{ rate(row) }}%</template>
        </el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="$router.push(`/recruiter/jobs/${row.id}`)">数据详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { applicationApi, jobApi } from '@/api'
import { jobStatusTag, jobStatusText } from '@/utils/job'

const loading = ref(false)
const trendLoading = ref(false)
const trendDays = ref(7)
const overview = ref<any>({})
const appStats = ref<any>({})
const trend = ref<any>({ list: [] })
const ranking = ref<any>({ list: [] })
const jobs = ref<any[]>([])

const trendList = computed<any[]>(() => trend.value.list || [])
const statusList = computed<any[]>(() => appStats.value.list || [])
const maxTrend = computed(() => {
  let m = 1
  for (const d of trendList.value) {
    m = Math.max(m, Number(d.applyCount) || 0, Number(d.interviewCount) || 0)
  }
  return m
})
const maxStatus = computed(() => {
  let m = 1
  for (const s of statusList.value) m = Math.max(m, Number(s.count) || 0)
  return m
})

function barH(v: any) {
  const n = Number(v) || 0
  if (n <= 0) return '2px'
  return Math.max(4, Math.round((n / maxTrend.value) * 110)) + 'px'
}
function distW(v: any) {
  const n = Number(v) || 0
  if (n <= 0) return '0%'
  return Math.max(2, Math.round((n / maxStatus.value) * 100)) + '%'
}
function shortDate(d: string) {
  return String(d || '').slice(5)
}
function rate(row: any) {
  const v = Number(row.viewCount) || 0
  const a = Number(row.applyCount) || 0
  if (!v) return '0.00'
  return ((a * 100) / v).toFixed(2)
}

async function loadTrend() {
  trendLoading.value = true
  try {
    trend.value = (await applicationApi.recruiterTrend(trendDays.value)) || { list: [] }
  } catch {
    /* 已 toast */
  } finally {
    trendLoading.value = false
  }
}

async function loadAll() {
  loading.value = true
  try {
    const [ov, st, rk, jb] = await Promise.all([
      jobApi.overview().catch(() => ({})),
      applicationApi.recruiterStats().catch(() => ({})),
      applicationApi.recruiterRanking().catch(() => ({ list: [] })),
      jobApi.recruiterJobs({ pageNum: 1, pageSize: 50 }).catch(() => ({ list: [] }))
    ])
    overview.value = ov || {}
    appStats.value = st || {}
    ranking.value = rk || { list: [] }
    jobs.value = jb?.list || []
  } finally {
    loading.value = false
  }
  loadTrend()
}

onMounted(loadAll)
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.kpi { background: #f2f8f8; border-radius: 8px; padding: 16px; text-align: center; }
.kpi.hl { background: #e8f8f7; }
.kpi-num { font-size: 24px; font-weight: 700; color: #1f2d2f; }
.kpi-sub { font-size: 14px; font-weight: 400; color: #8fa2a3; }
.kpi-lbl { font-size: 12px; color: #8fa2a3; margin-top: 6px; }
.legend { display: flex; align-items: center; gap: 16px; font-size: 12px; color: #5f7375; margin-bottom: 10px; }
.dot { display: inline-block; width: 10px; height: 10px; border-radius: 2px; margin-right: 4px; vertical-align: middle; }
.dot.apply, .bar.apply { background: #0aa59c; }
.dot.interview, .bar.interview { background: #67c23a; }
.trend-chart { display: flex; align-items: flex-end; gap: 6px; overflow-x: auto; padding: 10px 0 4px; }
.bar-col { flex: 1; min-width: 22px; text-align: center; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; }
.bars { display: flex; align-items: flex-end; gap: 2px; height: 116px; }
.bar { width: 8px; border-radius: 2px 2px 0 0; transition: height 0.2s; }
.bar-num { font-size: 11px; color: #5f7375; margin-top: 2px; height: 15px; }
.bar-date { font-size: 11px; color: #8fa2a3; white-space: nowrap; }
.two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
.dist-row { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.dist-label { width: 70px; font-size: 13px; color: #5f7375; text-align: right; flex-shrink: 0; }
.dist-track { flex: 1; height: 14px; background: #f2f8f8; border-radius: 7px; overflow: hidden; }
.dist-bar { height: 100%; background: #0aa59c; border-radius: 7px; }
.dist-num { width: 36px; font-size: 13px; font-weight: 600; color: #1f2d2f; text-align: right; }
.muted { color: #8fa2a3; font-size: 12px; }
@media (max-width: 900px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
  .two-col { grid-template-columns: 1fr; }
}
</style>
