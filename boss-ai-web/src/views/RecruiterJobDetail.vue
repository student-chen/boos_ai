<template>
  <div class="page-card">
    <el-card v-loading="loading" style="margin-bottom: 16px">
      <template #header>
        <div class="head-row">
          <span>职位详情与数据</span>
          <div style="display: flex; gap: 8px; flex-wrap: wrap">
            <el-button @click="$router.push('/recruiter/jobs')">返回职位管理</el-button>
            <el-button v-if="online" @click="$router.push(`/job/${id}`)">求职者视角</el-button>
            <el-button v-if="!readonly" @click="$router.push(`/recruiter/jobs/${id}/edit`)">编辑职位</el-button>
          </div>
        </div>
      </template>

      <el-empty v-if="!loading && !detail.id" description="职位不存在或无权查看" />

      <template v-if="detail.id">
        <div class="job-head">
          <div>
            <div class="job-title">
              {{ detail.title }}
              <el-tag :type="jobStatusTag(detail.status)" style="margin-left: 10px">{{ jobStatusText(detail.status) }}</el-tag>
            </div>
            <div class="muted" style="margin-top: 6px">{{ detail.jobNo }} · {{ detail.categoryName }} · 发布人 {{ detail.recruiterName || '-' }}</div>
          </div>
          <div class="salary">{{ salaryText(detail) }}</div>
        </div>

        <div class="meta-row">
          <el-tag v-for="(t, k) in expOptions" v-show="String(detail.experienceCode) === String(k)" :key="'e' + k" size="small" type="info">{{ t }}</el-tag>
          <el-tag v-for="(t, k) in degreeOptions" v-show="String(detail.degreeCode) === String(k)" :key="'d' + k" size="small" type="info">{{ t }}</el-tag>
          <el-tag size="small" type="info">{{ jobTypeText(detail.jobType) }}</el-tag>
          <el-tag size="small" type="info">招 {{ detail.headcount || 1 }} 人</el-tag>
          <el-tag v-for="b in detail.benefits || []" :key="b" size="small" type="success" effect="plain">{{ b }}</el-tag>
        </div>

        <el-alert v-if="detail.status === 3 && detail.auditRemark" type="error" show-icon :closable="false" style="margin-top: 12px"
          :title="`审核驳回原因：${detail.auditRemark}`" />
        <el-alert v-if="detail.status === 1" type="warning" show-icon :closable="false" style="margin-top: 12px"
          title="职位正在等待平台审核，审核通过后自动上线" />

        <el-descriptions :column="2" border size="small" style="margin-top: 14px">
          <el-descriptions-item label="工作城市">{{ cityName(detail.cityCode) }}{{ detail.businessArea ? ' · ' + detail.businessArea : '' }}</el-descriptions-item>
          <el-descriptions-item label="详细地址">{{ detail.address || '-' }}</el-descriptions-item>
          <el-descriptions-item label="上线时间">{{ fmtTime(detail.onlineAt) }}</el-descriptions-item>
          <el-descriptions-item label="过期时间">{{ fmtTime(detail.expireAt) }}</el-descriptions-item>
          <el-descriptions-item label="刷新时间">{{ fmtTime(detail.refreshAt) }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ fmtTime(detail.updatedAt) }}</el-descriptions-item>
        </el-descriptions>

        <el-divider content-position="left">职位描述</el-divider>
        <div class="desc-box">{{ detail.description }}</div>

        <template v-if="actions.length">
          <el-divider content-position="left">职位操作</el-divider>
          <div class="action-row">
            <el-button v-for="a in actions" :key="a.action" :type="a.type || 'default'" :loading="acting === a.action" @click="doAction(a)">
              {{ a.label }}
            </el-button>
          </div>
        </template>
      </template>
    </el-card>

    <el-card v-if="detail.id" v-loading="statsLoading" style="margin-bottom: 16px">
      <template #header>职位数据漏斗</template>
      <div class="funnel">
        <div class="funnel-item">
          <div class="f-num">{{ stats.viewCount ?? 0 }}</div>
          <div class="f-lbl">累计浏览</div>
        </div>
        <div class="f-arrow">→</div>
        <div class="funnel-item">
          <div class="f-num">{{ stats.todayView ?? 0 }}</div>
          <div class="f-lbl">今日浏览</div>
        </div>
        <div class="f-arrow">→</div>
        <div class="funnel-item">
          <div class="f-num">{{ stats.favoriteCount ?? 0 }}</div>
          <div class="f-lbl">收藏</div>
        </div>
        <div class="f-arrow">→</div>
        <div class="funnel-item">
          <div class="f-num">{{ stats.chatCount ?? 0 }}</div>
          <div class="f-lbl">沟通</div>
        </div>
        <div class="f-arrow">→</div>
        <div class="funnel-item hl">
          <div class="f-num">{{ stats.applyCount ?? 0 }}</div>
          <div class="f-lbl">投递</div>
        </div>
        <div class="f-arrow">=</div>
        <div class="funnel-item hl">
          <div class="f-num">{{ stats.applyRate ?? 0 }}%</div>
          <div class="f-lbl">投递转化率</div>
        </div>
      </div>
      <div class="muted" style="margin-top: 10px">转化率 = 投递数 / 浏览数，数据实时统计，刷新页面获取最新值。</div>
    </el-card>

    <el-card v-if="detail.id">
      <template #header>审核与操作记录</template>
      <el-empty v-if="!detail.auditLogs?.length" description="暂无记录" :image-size="60" />
      <el-timeline v-else>
        <el-timeline-item v-for="l in detail.auditLogs" :key="l.id" :timestamp="fmtTime(l.createdAt)" :type="logType(l.action)">
          <b>{{ actionText(l.action) }}</b>
          <span class="muted"> · {{ l.operatorType === 0 ? '系统' : l.operatorType === 1 ? '招聘者' : '平台管理员' }}<template v-if="l.operatorId">（{{ l.operatorId }}）</template></span>
          <div v-if="l.remark" class="muted">备注：{{ l.remark }}</div>
        </el-timeline-item>
      </el-timeline>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { jobApi } from '@/api'
import { cityName, jobStatusTag, jobStatusText, jobTypeText, salaryText } from '@/utils/job'

const route = useRoute()
const router = useRouter()

const expOptions: Record<string, string> = { '0': '经验不限', '1': '在校/应届', '2': '1年以内', '3': '1-3年', '4': '3-5年', '5': '5-10年', '6': '10年以上' }
const degreeOptions: Record<string, string> = { '0': '学历不限', '1': '初中及以下', '2': '中专/中技', '3': '大专', '4': '本科', '5': '硕士', '6': '博士' }
const ACTION_TEXT: Record<string, string> = {
  CREATE: '创建职位',
  UPDATE: '修改职位',
  SUBMIT: '提交审核',
  AUTO_APPROVE: '自动审核通过',
  APPROVE: '审核通过',
  REJECT: '审核驳回',
  REFRESH: '刷新职位',
  OFFLINE: '下线职位',
  ONLINE: '重新上线',
  CLOSE: '关闭职位',
  EXPIRE: '职位过期',
  DELETE: '删除职位'
}

const id = computed(() => String(route.params.id || ''))
const loading = ref(false)
const statsLoading = ref(false)
const acting = ref('')
const detail = ref<any>({})
const stats = ref<any>({})
const online = computed(() => Number(detail.value.status) === 2)
const readonly = computed(() => Number(detail.value.status) === 5)

const actions = computed<any[]>(() => {
  const st = Number(detail.value.status)
  const list: any[] = []
  if ([0, 3, 4, 6].includes(st)) list.push({ action: 'submit', label: st === 0 ? '提交审核' : '重新提交审核', type: 'success', confirm: '提交后需平台审核，审核通过后自动上线，确定提交？' })
  if (st === 2) list.push({ action: 'refresh', label: '刷新职位', type: 'primary', confirm: '确定刷新该职位？' })
  if (st === 2) list.push({ action: 'offline', label: '下线职位', type: 'warning', confirm: '下线后求职者将无法看到该职位，确定下线？' })
  if ([1, 2, 4].includes(st)) list.push({ action: 'close', label: '关闭职位', type: 'danger', confirm: '关闭后不可再编辑或重新上线，确定关闭？' })
  return list
})

function fmtTime(v: any) {
  if (!v) return '-'
  return String(v).replace('T', ' ').slice(0, 19)
}
function actionText(a: string) {
  return ACTION_TEXT[a] || a || '-'
}
function logType(a: string) {
  if (['APPROVE', 'AUTO_APPROVE', 'ONLINE'].includes(a)) return 'success'
  if (['REJECT', 'CLOSE', 'DELETE'].includes(a)) return 'danger'
  if (['SUBMIT', 'UPDATE', 'REFRESH', 'OFFLINE', 'EXPIRE'].includes(a)) return 'warning'
  return ''
}

async function load() {
  loading.value = true
  try {
    detail.value = (await jobApi.recruiterJobDetail(id.value)) || {}
  } catch {
    detail.value = {}
  } finally {
    loading.value = false
  }
}
async function loadStats() {
  statsLoading.value = true
  try {
    stats.value = (await jobApi.jobStats(id.value)) || {}
  } catch {
    /* 已 toast */
  } finally {
    statsLoading.value = false
  }
}
async function doAction(a: any) {
  try {
    await ElMessageBox.confirm(a.confirm || `确定执行${a.label}？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  acting.value = a.action
  try {
    await jobApi.action(id.value, a.action)
    ElMessage.success(`${a.label}成功`)
    await load()
    await loadStats()
  } catch {
    /* 已 toast */
  } finally {
    acting.value = ''
  }
}

onMounted(() => {
  if (!id.value) return
  load()
  loadStats()
})
watch(id, (v) => {
  if (v) {
    load()
    loadStats()
  }
})
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.job-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; }
.job-title { font-size: 20px; font-weight: 700; }
.salary { font-size: 20px; font-weight: 700; color: #f56c6c; white-space: nowrap; }
.meta-row { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 12px; }
.desc-box { white-space: pre-wrap; line-height: 1.8; color: #1f2d2f; font-size: 14px; }
.action-row { display: flex; gap: 10px; flex-wrap: wrap; }
.funnel { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.funnel-item { background: #f2f8f8; border-radius: 8px; padding: 14px 22px; text-align: center; min-width: 100px; }
.funnel-item.hl { background: #e8f8f7; }
.f-num { font-size: 22px; font-weight: 700; color: #1f2d2f; }
.f-lbl { font-size: 12px; color: #8fa2a3; margin-top: 4px; }
.f-arrow { color: #a9b8b9; font-size: 18px; }
.muted { color: #8fa2a3; font-size: 12px; }
</style>
