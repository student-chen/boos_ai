<template>
  <div class="page-card">
    <el-card>
      <div class="quota-bar">
        <div class="quota-item"><span class="num">{{ quota.coinBalance }}</span><span class="lbl">直豆余额</span></div>
        <div class="quota-item"><span class="num">{{ quota.todayViewedCount }}</span><span class="lbl">今日查看</span></div>
        <div class="quota-item"><span class="num">{{ quota.downloadCoupons }}</span><span class="lbl">下载券</span></div>
        <div class="quota-item"><span class="num">{{ quota.advancedSearch ? '已解锁' : '未解锁' }}</span><span class="lbl">高级筛选</span></div>
        <div class="quota-tip">查看同一候选人 7 天内免费；查看新候选人消耗 1 直豆，下载附件消耗 1 张下载券</div>
      </div>

      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="人才搜索" name="search">
          <div class="search-row">
            <el-input v-model="q.keyword" placeholder="技能 / 职位 / 公司 / 学校 / 项目" clearable style="width: 280px" @keyup.enter="doSearch(1)" />
            <el-select v-model="q.cityCode" placeholder="城市" clearable style="width: 120px">
              <el-option v-for="c in cities" :key="c.code" :label="c.name" :value="c.code" />
            </el-select>
            <el-select v-model="q.experienceCodes" placeholder="经验" clearable style="width: 120px">
              <el-option v-for="(t, k) in expOptions" :key="k" :label="t" :value="k" />
            </el-select>
            <el-select v-model="q.degreeCodes" placeholder="学历" clearable style="width: 120px">
              <el-option v-for="(t, k) in degreeOptions" :key="k" :label="t" :value="k" />
            </el-select>
            <el-button type="primary" @click="doSearch(1)">搜索</el-button>
            <el-button link type="primary" @click="showAdv = !showAdv">{{ showAdv ? '收起高级筛选' : '高级筛选' }}</el-button>
          </div>
          <div v-if="showAdv" class="adv">
            <el-alert v-if="!quota.advancedSearch" type="warning" :closable="false" show-icon style="margin-bottom: 10px"
              title="高级筛选中的职位分类 / 学校 / 公司 / 专业为招聘会员专属权益，开通招聘会员后解锁" />
            <el-form :inline="true" size="small">
              <el-form-item label="期望薪资">
                <el-input-number v-model="q.salaryMin" :min="0" :step="1000" controls-position="right" style="width: 120px" /> -
                <el-input-number v-model="q.salaryMax" :min="0" :step="1000" controls-position="right" style="width: 120px" />
              </el-form-item>
              <el-form-item label="求职状态">
                <el-select v-model="q.jobStatus" clearable style="width: 150px">
                  <el-option v-for="(t, k) in jobStatusOptions" :key="k" :label="t" :value="Number(k)" />
                </el-select>
              </el-form-item>
              <el-form-item label="活跃天数">
                <el-select v-model="q.activeDays" clearable style="width: 110px">
                  <el-option label="1 天内" :value="1" /><el-option label="3 天内" :value="3" /><el-option label="7 天内" :value="7" /><el-option label="30 天内" :value="30" />
                </el-select>
              </el-form-item>
              <el-form-item label="性别">
                <el-select v-model="q.gender" clearable style="width: 90px">
                  <el-option label="男" :value="1" /><el-option label="女" :value="2" />
                </el-select>
              </el-form-item>
              <el-form-item label="职位分类">
                <el-select v-model="q.categoryId" clearable filterable :disabled="!quota.advancedSearch" style="width: 170px">
                  <el-option-group v-for="g in categories" :key="g.id" :label="g.name">
                    <el-option v-for="c in g.children || []" :key="c.id" :label="c.name" :value="c.id" />
                  </el-option-group>
                </el-select>
              </el-form-item>
              <el-form-item label="学校">
                <el-input v-model="q.schoolKeyword" clearable :disabled="!quota.advancedSearch" style="width: 130px" />
              </el-form-item>
              <el-form-item label="公司">
                <el-input v-model="q.companyKeyword" clearable :disabled="!quota.advancedSearch" style="width: 130px" />
              </el-form-item>
              <el-form-item label="专业">
                <el-input v-model="q.majorKeyword" clearable :disabled="!quota.advancedSearch" style="width: 130px" />
              </el-form-item>
              <el-form-item label="">
                <el-checkbox v-model="q.hasAttachment">有附件简历</el-checkbox>
                <el-checkbox v-model="q.hasWork" style="margin-left: 12px">有工作经历</el-checkbox>
              </el-form-item>
            </el-form>
          </div>
        </el-tab-pane>
        <el-tab-pane label="推荐人才" name="recommend">
          <div class="search-row">
            <el-select v-model="recJobId" placeholder="选择职位（不选则按最新在线职位）" clearable style="width: 320px" @change="doRecommend(1)">
              <el-option v-for="j in jobs" :key="j.id" :label="j.title" :value="j.id" />
            </el-select>
            <span v-if="recJobTitle" class="quota-tip">当前推荐职位：{{ recJobTitle }}</span>
            <el-button type="primary" @click="doRecommend(1)">推荐候选人</el-button>
          </div>
        </el-tab-pane>
      </el-tabs>

      <div v-loading="loading">
        <el-empty v-if="!list.length" description="暂无候选人" />
        <div v-for="c in list" :key="c.userId" class="talent-card">
          <div class="tc-main">
            <div class="tc-head">
              <b class="tc-name">{{ c.maskedName }}</b>
              <el-tag v-if="c.top" size="small" type="danger">置顶</el-tag>
              <el-tag v-if="c.hasAttachment" size="small" type="success">附件简历</el-tag>
              <el-tag v-if="c.matchScore != null" size="small" type="warning">匹配 {{ c.matchScore }}</el-tag>
              <span class="muted">{{ c.activeText }}</span>
            </div>
            <div class="tc-info">
              {{ c.age ? c.age + '岁' : '' }} · {{ c.workYearsText }} · {{ c.degreeText }} · {{ c.jobStatusText }} · {{ c.cityName || '-' }}
            </div>
            <div class="tc-info">
              <template v-if="c.expected">期望：{{ c.expected.categoryName || '-' }} · {{ c.expected.cityName || '-' }} · {{ c.expected.salaryText }}</template>
            </div>
            <div v-if="c.skills?.length" class="tc-skills">
              <el-tag v-for="s in c.skills" :key="s" size="small" effect="plain" style="margin: 4px 6px 0 0">{{ s }}</el-tag>
            </div>
            <div v-if="c.matchReason?.length" class="tc-reason">推荐理由：{{ c.matchReason.join(' / ') }}</div>
            <div v-if="c.selfIntro || c.advantage" class="muted">{{ c.advantage || c.selfIntro }}</div>
          </div>
          <div class="tc-actions">
            <el-button size="small" @click="openMicro(c)">微简历</el-button>
            <el-button size="small" type="primary" @click="openFull(c)">查看完整简历</el-button>
            <el-button size="small" type="warning" plain @click="addFav(c)">收藏候选人</el-button>
          </div>
        </div>
        <el-pagination
          v-if="total > pageSize"
          layout="prev, pager, next, total"
          :total="total"
          :page-size="pageSize"
          :current-page="pageNum"
          style="margin-top: 12px; justify-content: center"
          @current-change="onPage"
        />
      </div>
    </el-card>

    <!-- 微简历 -->
    <el-dialog v-model="microDlg.visible" title="微简历" width="560px">
      <template v-if="microDlg.card">
        <div class="tc-head">
          <b class="tc-name">{{ microDlg.card.maskedName }}</b>
          <span class="muted">{{ microDlg.card.activeText }}</span>
        </div>
        <el-descriptions :column="2" border size="small" style="margin-top: 10px">
          <el-descriptions-item label="性别">{{ microDlg.card.gender === 1 ? '男' : microDlg.card.gender === 2 ? '女' : '-' }}</el-descriptions-item>
          <el-descriptions-item label="年龄">{{ microDlg.card.age ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="经验">{{ microDlg.card.workYearsText }}</el-descriptions-item>
          <el-descriptions-item label="学历">{{ microDlg.card.degreeText }}</el-descriptions-item>
          <el-descriptions-item label="求职状态">{{ microDlg.card.jobStatusText }}</el-descriptions-item>
          <el-descriptions-item label="所在城市">{{ microDlg.card.cityName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="期望职位">{{ microDlg.card.expected?.categoryName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="期望薪资">{{ microDlg.card.expected?.salaryText || '-' }}</el-descriptions-item>
          <el-descriptions-item label="技能" :span="2">
            <el-tag v-for="s in microDlg.card.skills || []" :key="s" size="small" style="margin-right: 6px">{{ s }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="自我评价" :span="2">{{ microDlg.card.selfIntro || '-' }}</el-descriptions-item>
          <el-descriptions-item label="优势" :span="2">{{ microDlg.card.advantage || '-' }}</el-descriptions-item>
        </el-descriptions>
      </template>
      <template #footer>
        <el-button @click="microDlg.visible = false">关闭</el-button>
        <el-button type="primary" @click="openFull(microDlg.card)">查看完整简历</el-button>
      </template>
    </el-dialog>

    <!-- 完整简历 -->
    <el-dialog v-model="fullDlg.visible" title="完整简历" width="780px">
      <template v-if="fullDlg.data">
        <div class="tc-head">
          <b class="tc-name">{{ fullDlg.data.basic?.name }}</b>
          <span class="muted">{{ fullDlg.data.resume?.title }}</span>
        </div>
        <el-descriptions :column="3" border size="small" style="margin-top: 10px">
          <el-descriptions-item label="性别">{{ fullDlg.data.basic?.gender === 1 ? '男' : fullDlg.data.basic?.gender === 2 ? '女' : '-' }}</el-descriptions-item>
          <el-descriptions-item label="年龄">{{ fullDlg.data.basic?.age ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机">{{ fullDlg.data.basic?.phone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="经验">{{ expText(fullDlg.data.basic?.workYearsCode) }}</el-descriptions-item>
          <el-descriptions-item label="学历">{{ degreeText(fullDlg.data.basic?.highestDegreeCode) }}</el-descriptions-item>
          <el-descriptions-item label="城市">{{ fullDlg.data.basic?.currentCityName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="优势" :span="3">{{ fullDlg.data.basic?.advantage || '-' }}</el-descriptions-item>
          <el-descriptions-item label="自评" :span="3">{{ fullDlg.data.basic?.selfIntro || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div v-if="fullDlg.data.intentions?.length" class="full-sec">
          <div class="sec-title">求职意向</div>
          <div v-for="it in fullDlg.data.intentions" :key="it.id" class="muted">
            {{ it.cityName }} · {{ it.categoryName }} · {{ it.salaryText }} · {{ jobTypeText(it.jobType) }}
          </div>
        </div>
        <div v-if="fullDlg.data.works?.length" class="full-sec">
          <div class="sec-title">工作经历</div>
          <div v-for="w in fullDlg.data.works" :key="w.id" class="full-item">
            <b>{{ w.companyName }}</b> · {{ w.positionTitle }}<div class="muted">{{ w.startYm }} ~ {{ w.isCurrent === 1 ? '至今' : (w.endYm || '') }} {{ w.description }}</div>
          </div>
        </div>
        <div v-if="fullDlg.data.projects?.length" class="full-sec">
          <div class="sec-title">项目经历</div>
          <div v-for="p in fullDlg.data.projects" :key="p.id" class="full-item">
            <b>{{ p.projectName }}</b> · {{ p.roleName }}<div class="muted">{{ p.startYm }} ~ {{ p.endYm || '至今' }} {{ p.description }}</div>
          </div>
        </div>
        <div v-if="fullDlg.data.educations?.length" class="full-sec">
          <div class="sec-title">教育经历</div>
          <div v-for="e in fullDlg.data.educations" :key="e.id" class="full-item">
            <b>{{ e.school }}</b> · {{ e.major }} · {{ e.degreeText }}<div class="muted">{{ e.startYm }} ~ {{ e.endYm || '至今' }} {{ e.description }}</div>
          </div>
        </div>
        <div v-if="fullDlg.data.skills?.length" class="full-sec">
          <div class="sec-title">技能标签</div>
          <el-tag v-for="s in fullDlg.data.skills" :key="s.id" style="margin: 0 6px 6px 0">{{ s.skillName }}</el-tag>
        </div>
        <div v-if="fullDlg.data.attachments?.length" class="full-sec">
          <div class="sec-title">附件简历</div>
          <div v-for="a in fullDlg.data.attachments" :key="a.id" class="full-item" style="display: flex; justify-content: space-between; align-items: center">
            <span>{{ a.fileName }} <el-tag v-if="a.isDefault === 1" size="small" type="success">默认</el-tag></span>
            <span>
              <el-button size="small" @click="attAccess(a)">查看</el-button>
              <el-button size="small" type="primary" @click="attDownload(a)">下载（1 下载券）</el-button>
            </span>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { applicationApi, jobApi, resumeApi } from '@/api'
import { cities, expText, degreeText, jobTypeText } from '@/utils/job'

const route = useRoute()
const tab = ref<'search' | 'recommend'>(route.query.tab === 'recommend' ? 'recommend' : 'search')
const loading = ref(false)
const showAdv = ref(false)
const quota = reactive<any>({ coinBalance: 0, todayViewedCount: 0, downloadCoupons: 0, vip: false, advancedSearch: false })
const categories = ref<any[]>([])
const jobs = ref<any[]>([])
const recJobId = ref<any>('')
const recJobTitle = ref('')

const expOptions: Record<string, string> = { '1': '在校/应届', '2': '1年以内', '3': '1-3年', '4': '3-5年', '5': '5-10年', '6': '10年以上' }
const degreeOptions: Record<string, string> = { '1': '初中及以下', '2': '中专/中技', '3': '大专', '4': '本科', '5': '硕士', '6': '博士' }
const jobStatusOptions: Record<string, string> = { '0': '离职-随时到岗', '1': '在职-月内到岗', '2': '在职-考虑机会', '3': '在职-暂不考虑' }

const q = reactive<any>({
  keyword: '', cityCode: '', experienceCodes: '', degreeCodes: '', salaryMin: undefined, salaryMax: undefined,
  jobStatus: undefined, activeDays: undefined, gender: undefined, categoryId: undefined,
  schoolKeyword: '', companyKeyword: '', majorKeyword: '', hasAttachment: false, hasWork: false
})
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const lastAction = ref<'search' | 'recommend'>('search')

function buildParams(p: number) {
  const params: any = { pageNum: p, pageSize: pageSize.value }
  Object.keys(q).forEach((k) => {
    const v = q[k]
    if (v === '' || v === undefined || v === null || v === false) return
    params[k] = v
  })
  return params
}

async function doSearch(p = 1) {
  const advKeys = ['categoryId', 'schoolKeyword', 'companyKeyword', 'majorKeyword']
  if (!quota.advancedSearch && advKeys.some((k) => q[k] !== undefined && q[k] !== null && String(q[k]).trim() !== '')) {
    ElMessage.warning('高级筛选中的职位分类 / 学校 / 公司 / 专业为招聘会员专属权益，请先开通招聘会员')
    return
  }
  tab.value = 'search'
  lastAction.value = 'search'
  loading.value = true
  try {
    const res = await resumeApi.talentSearch(buildParams(p))
    list.value = res.list || []
    total.value = Number(res.total) || 0
    pageNum.value = p
  } catch { /* toast */ } finally { loading.value = false }
}

async function doRecommend(p = 1) {
  tab.value = 'recommend'
  lastAction.value = 'recommend'
  loading.value = true
  try {
    const params: any = { pageNum: p, pageSize: pageSize.value }
    if (recJobId.value) params.jobId = recJobId.value
    const res = await resumeApi.talentRecommend(params)
    list.value = res.list || []
    total.value = Number(res.total) || 0
    pageNum.value = p
    recJobTitle.value = res.job?.title || ''
  } catch { /* toast */ } finally { loading.value = false }
}

function onTab(name: any) {
  if (name === 'recommend') doRecommend(1)
  else doSearch(1)
}
function onPage(p: number) {
  if (lastAction.value === 'recommend') doRecommend(p)
  else doSearch(p)
}

async function loadQuota() {
  try {
    const r = await resumeApi.viewsQuota()
    Object.assign(quota, r)
  } catch { /* toast */ }
}

const microDlg = reactive<any>({ visible: false, card: null })
async function openMicro(c: any) {
  try {
    const r = await resumeApi.micro(String(c.userId))
    microDlg.card = r
    microDlg.visible = true
  } catch { /* toast */ }
}

const fullDlg = reactive<any>({ visible: false, data: null, userId: "" })
async function openFull(c: any) {
  if (!c?.userId) return
  try {
    if (quota.coinBalance <= 0) {
      await ElMessageBox.confirm('直豆余额为 0，查看新候选人将失败。是否继续？', '提示', { type: 'warning' }).catch(() => { throw new Error('cancel') })
    }
  } catch { return }
  try {
    const r = await resumeApi.viewFull(String(c.userId), { source: 1 })
    fullDlg.data = r
    fullDlg.userId = String(c.userId)
    fullDlg.visible = true
    if (r.coinCharged) ElMessage.success('已扣除 1 直豆（7 天内重复查看免费）')
    else ElMessage.info('7 天内已查看过该候选人，本次免费')
    microDlg.visible = false
    await loadQuota()
  } catch { /* toast */ }
}

async function attAccess(a: any) {
  try {
    const r = await resumeApi.attachmentAccess(String(fullDlg.userId), String(a.id))
    await ElMessageBox.alert(`签名链接（${r.expireSeconds} 秒内有效）：\n${r.url}`, r.fileName || '附件预览', { confirmButtonText: '复制链接' }).catch(() => {})
    if (navigator.clipboard) navigator.clipboard.writeText(r.url).catch(() => {})
  } catch { /* toast */ }
}
async function attDownload(a: any) {
  try {
    const r = await resumeApi.downloadAttachment(String(a.id))
    ElMessage.success('下载券已扣减，下载链接已生成')
    await ElMessageBox.alert(`下载链接：\n${r.downloadUrl}`, r.fileName || '附件下载', { confirmButtonText: '复制链接' }).catch(() => {})
    if (navigator.clipboard) navigator.clipboard.writeText(r.downloadUrl).catch(() => {})
    await loadQuota()
  } catch { /* toast */ }
}

async function addFav(c: any) {
  if (!c?.userId) return
  try {
    await applicationApi.addFavorite({ userId: String(c.userId), jobId: recJobId.value || undefined, note: '' })
    ElMessage.success(`已收藏候选人 ${c.maskedName || ''}`)
  } catch { /* toast */ }
}

onMounted(() => {
  loadQuota()
  jobApi.categories().then((r) => (categories.value = r || [])).catch(() => {})
  jobApi.recruiterJobs({ pageNum: 1, pageSize: 100 }).then((r: any) => (jobs.value = r?.list || [])).catch(() => {})
  if (tab.value === 'recommend') doRecommend(1)
  else doSearch(1)
})

watch(
  () => route.query.tab,
  (t) => {
    if (t === 'recommend' && tab.value !== 'recommend') {
      tab.value = 'recommend'
      doRecommend(1)
    }
  }
)
</script>

<style scoped>
.quota-bar { display: flex; align-items: center; gap: 28px; margin-bottom: 8px; flex-wrap: wrap; }
.quota-item .num { font-size: 22px; font-weight: 600; color: #0aa59c; margin-right: 6px; }
.quota-item .lbl { color: #8fa2a3; font-size: 13px; }
.quota-tip { color: #8fa2a3; font-size: 12px; }
.search-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.adv { background: #f7f8fa; padding: 10px 12px 0; border-radius: 6px; margin-bottom: 10px; }
.talent-card { display: flex; justify-content: space-between; gap: 16px; padding: 14px; border: 1px solid #e8f0f0; border-radius: 8px; margin-bottom: 10px; }
.tc-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.tc-name { font-size: 16px; }
.tc-info { font-size: 13px; color: #5f7375; margin-top: 6px; }
.tc-skills { margin-top: 4px; }
.tc-reason { font-size: 12px; color: #e6a23c; margin-top: 6px; }
.tc-actions { display: flex; flex-direction: column; gap: 8px; justify-content: center; flex-shrink: 0; }
.muted { color: #8fa2a3; font-size: 12px; }
.full-sec { margin-top: 14px; }
.sec-title { font-weight: 600; margin-bottom: 6px; }
.full-item { font-size: 13px; margin-bottom: 8px; }
</style>
