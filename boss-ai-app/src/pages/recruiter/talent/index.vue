<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后搜索人才</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后使用人才搜索</text>
    </view>

    <template v-else>
      <view class="tabs">
        <view class="tab" :class="{ active: tab === 'search' }" @click="switchTab('search')">搜索人才</view>
        <view class="tab" :class="{ active: tab === 'recommend' }" @click="switchTab('recommend')">推荐人才</view>
      </view>

      <view class="quota card">
        <view class="quota-item">
          <text class="q-num">{{ quota.coinBalance ?? 0 }}</text>
          <text class="q-label">直豆余额</text>
        </view>
        <view class="quota-item">
          <text class="q-num">{{ quota.todayViewedCount ?? 0 }}</text>
          <text class="q-label">今日已查看</text>
        </view>
        <view class="quota-item">
          <text class="q-num">{{ quota.downloadCoupons ?? 0 }}</text>
          <text class="q-label">下载券</text>
        </view>
        <view class="quota-item">
          <text class="q-num" :class="{ on: quota.vip }">{{ quota.vip ? 'VIP' : '普通' }}</text>
          <text class="q-label">高级筛选{{ quota.advancedSearch ? '可用' : '未开通' }}</text>
        </view>
      </view>

      <template v-if="tab === 'search'">
        <view class="search-bar card">
          <input
            v-model="keyword"
            class="search-input"
            placeholder="搜索期望职位 / 技能 / 公司"
            confirm-type="search"
            @confirm="onSearch"
          />
          <button type="primary" size="mini" class="search-btn" @click="onSearch">搜索</button>
        </view>
        <view class="filter-bar">
          <view class="filter-chip" :class="{ on: !!filters.cityCode }" @click="openSheet">
            <text>{{ filters.cityCode ? cityLabel(filters.cityCode) : '城市' }}</text>
          </view>
          <view class="filter-chip" :class="{ on: filters.experienceCodes.length > 0 }" @click="openSheet">
            <text>{{ filters.experienceCodes.length ? `经验(${filters.experienceCodes.length})` : '经验' }}</text>
          </view>
          <view class="filter-chip" :class="{ on: filters.degreeCodes.length > 0 }" @click="openSheet">
            <text>{{ filters.degreeCodes.length ? `学历(${filters.degreeCodes.length})` : '学历' }}</text>
          </view>
          <view class="filter-chip" :class="{ on: filters.salaryMinIdx > 0 || filters.salaryMaxIdx > 0 }" @click="openSheet">
            <text>薪资</text>
          </view>
          <view class="filter-chip" :class="{ on: filters.jobStatus !== null }" @click="openSheet">
            <text>{{ filters.jobStatus !== null ? jobStatusText(filters.jobStatus) : '求职状态' }}</text>
          </view>
          <view class="filter-chip more" @click="openSheet">
            <text>筛选 ▾</text>
          </view>
        </view>
      </template>

      <view v-else class="card rec-head">
        <view class="rec-row">
          <text class="rec-label">推荐职位</text>
          <picker class="rec-picker" :range="jobOptions" range-key="title" :value="jobIndex" @change="onJobChange">
            <view class="rec-picker-val">{{ (jobOptions[jobIndex] && jobOptions[jobIndex].title) || '自动选择在线职位' }} ▾</view>
          </picker>
        </view>
        <text class="muted small mt8">{{ recJobTitle ? `按「${recJobTitle}」匹配：期望职位 50 / 同城 20 / 薪资 15 / 技能 15` : '默认推荐活跃候选人' }}</text>
      </view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!loading && !list.length" class="card tip">
        <text class="tip-title">{{ tab === 'search' ? '暂无符合条件的候选人' : '暂无推荐候选人' }}</text>
        <text v-if="tab === 'search'" class="muted small mt8">可尝试调整关键词或筛选条件</text>
      </view>

      <view v-for="c in list" :key="c.userId" class="card talent" @click="openDetail(c)">
        <view class="t-head">
          <view class="avatar">
            <image v-if="c.avatar" :src="c.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ (c.maskedName || c.nickname || '人')[0] }}</text>
          </view>
          <view class="t-main">
            <view class="t-name-row">
              <text class="t-name">{{ c.maskedName || c.nickname || '候选人' }}</text>
              <text v-if="c.top" class="top-tag">置顶</text>
              <text v-if="c.matchScore != null" class="score-tag">匹配 {{ c.matchScore }}%</text>
            </view>
            <text class="muted small">{{ metaText(c) }}</text>
            <text v-if="c.activeText" class="active-text">{{ c.activeText }}</text>
          </view>
        </view>
        <view v-if="c.expected" class="expect">
          <text class="expect-text">{{ expectedText(c.expected) }}</text>
        </view>
        <view v-if="(c.skills || []).length || c.hasAttachment" class="t-tags">
          <text v-for="s in (c.skills || []).slice(0, 5)" :key="s" class="skill-chip">{{ s }}</text>
          <text v-if="c.hasAttachment" class="att-tag">附件简历</text>
        </view>
        <view v-if="(c.matchReason || []).length" class="reason-row">
          <text v-for="r in c.matchReason" :key="r" class="reason-chip">{{ r }}</text>
        </view>
        <text v-if="c.advantage || c.selfIntro" class="muted small clamp">{{ c.advantage || c.selfIntro }}</text>
      </view>

      <view v-if="list.length" class="foot muted small">{{ loading ? '加载中...' : hasNext ? '上拉加载更多' : '没有更多了' }}</view>

      <view v-if="sheetVisible" class="mask" @click="sheetVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">筛选条件</text>
          <scroll-view scroll-y class="sheet-scroll">
            <view class="f-sec">
              <text class="f-label">城市</text>
              <view class="f-chips">
                <text class="f-chip" :class="{ on: !draft.cityCode }" @click="draft.cityCode = ''">不限</text>
                <text
                  v-for="c in RESUME_CITIES"
                  :key="c.code"
                  class="f-chip"
                  :class="{ on: draft.cityCode === c.code }"
                  @click="draft.cityCode = draft.cityCode === c.code ? '' : c.code"
                >{{ c.name }}</text>
              </view>
            </view>

            <view class="f-sec">
              <text class="f-label">工作经验（可多选）</text>
              <view class="f-chips">
                <text
                  v-for="o in WORK_YEARS_OPTIONS.slice(1)"
                  :key="o.code"
                  class="f-chip"
                  :class="{ on: draft.experienceCodes.includes(o.code) }"
                  @click="toggleArr(draft.experienceCodes, o.code)"
                >{{ o.name }}</text>
              </view>
            </view>

            <view class="f-sec">
              <text class="f-label">学历（可多选）</text>
              <view class="f-chips">
                <text
                  v-for="o in DEGREE_OPTIONS"
                  :key="o.code"
                  class="f-chip"
                  :class="{ on: draft.degreeCodes.includes(o.code) }"
                  @click="toggleArr(draft.degreeCodes, o.code)"
                >{{ o.name }}</text>
              </view>
            </view>

            <view class="f-sec">
              <text class="f-label">期望薪资</text>
              <view class="f-salary">
                <picker :range="salaryLabels" :value="draft.salaryMinIdx" @change="onSalaryMin">
                  <view class="pick-box">最低：{{ salaryLabels[draft.salaryMinIdx] }}</view>
                </picker>
                <picker :range="salaryLabels" :value="draft.salaryMaxIdx" @change="onSalaryMax">
                  <view class="pick-box">最高：{{ salaryLabels[draft.salaryMaxIdx] }}</view>
                </picker>
              </view>
            </view>

            <view class="f-sec">
              <text class="f-label">求职状态</text>
              <view class="f-chips">
                <text class="f-chip" :class="{ on: draft.jobStatus === null }" @click="draft.jobStatus = null">不限</text>
                <text
                  v-for="o in JOB_STATUS_OPTIONS"
                  :key="o.value"
                  class="f-chip"
                  :class="{ on: draft.jobStatus === o.value }"
                  @click="draft.jobStatus = o.value"
                >{{ o.name }}</text>
              </view>
            </view>

            <view class="f-sec">
              <text class="f-label">活跃度</text>
              <view class="f-chips">
                <text
                  v-for="o in ACTIVE_DAYS_OPTIONS"
                  :key="o.value"
                  class="f-chip"
                  :class="{ on: draft.activeDays === o.value }"
                  @click="draft.activeDays = o.value"
                >{{ o.label }}</text>
              </view>
            </view>

            <view class="f-sec">
              <text class="f-label">性别</text>
              <view class="f-chips">
                <text
                  v-for="o in GENDER_OPTIONS"
                  :key="o.value"
                  class="f-chip"
                  :class="{ on: draft.gender === o.value }"
                  @click="draft.gender = o.value"
                >{{ o.label }}</text>
              </view>
            </view>

            <view class="f-sec">
              <text class="f-label">其他</text>
              <view class="f-chips">
                <text class="f-chip" :class="{ on: draft.hasAttachment }" @click="draft.hasAttachment = !draft.hasAttachment">有附件简历</text>
                <text class="f-chip" :class="{ on: draft.hasWork }" @click="draft.hasWork = !draft.hasWork">有工作经历</text>
              </view>
            </view>

            <view class="f-sec">
              <view class="f-label-row">
                <text class="f-label">高级筛选</text>
                <text class="adv-badge" :class="{ on: quota.advancedSearch }">{{ quota.advancedSearch ? '已开通' : '需开通权益' }}</text>
              </view>
              <text v-if="advDenied" class="adv-tip">高级筛选需要对应权益，请前往会员中心开通套餐后使用</text>
              <input v-model="draft.schoolKeyword" class="f-input" maxlength="30" placeholder="毕业院校关键词" />
              <input v-model="draft.companyKeyword" class="f-input" maxlength="30" placeholder="曾任职公司关键词" />
              <input v-model="draft.majorKeyword" class="f-input" maxlength="30" placeholder="专业关键词" />
            </view>
          </scroll-view>
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn ghost" @click="resetFilters">重置</button>
            <button type="primary" size="mini" class="sheet-btn" @click="applyFilters">确定</button>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onLoad, onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { talentApi } from '@/api/resume'
import { recruiterJobApi } from '@/api/job'
import {
  DEGREE_OPTIONS,
  JOB_STATUS_OPTIONS,
  RESUME_CITIES,
  SALARY_OPTIONS,
  WORK_YEARS_OPTIONS,
  cityLabel,
  jobStatusText,
  salaryOptionText
} from '@/utils/resume'

const PAGE_SIZE = 10
const ACTIVE_DAYS_OPTIONS = [
  { value: 0, label: '不限' },
  { value: 3, label: '3天内活跃' },
  { value: 7, label: '7天内活跃' },
  { value: 15, label: '15天内活跃' },
  { value: 30, label: '30天内活跃' }
]
const GENDER_OPTIONS = [
  { value: 0, label: '不限' },
  { value: 1, label: '男' },
  { value: 2, label: '女' }
]
const salaryLabels = SALARY_OPTIONS.map((v) => (v ? salaryOptionText(v) : '不限'))

const store = useUserStore()

const tab = ref<'search' | 'recommend'>('search')
const loading = ref(false)
const loadedSearch = ref(false)
const loadedRecommend = ref(false)
const page = ref(1)
const hasNext = ref(false)
const list = ref<any[]>([])
const keyword = ref('')
const quota = ref<any>({})
const advDenied = ref(false)

const sheetVisible = ref(false)

function emptyFilters() {
  return {
    cityCode: '',
    experienceCodes: [] as string[],
    degreeCodes: [] as string[],
    salaryMinIdx: 0,
    salaryMaxIdx: 0,
    jobStatus: null as number | null,
    activeDays: 0,
    gender: 0,
    hasAttachment: false,
    hasWork: false,
    schoolKeyword: '',
    companyKeyword: '',
    majorKeyword: ''
  }
}
const filters = reactive(emptyFilters())
const draft = reactive(emptyFilters())

const jobOptions = ref<any[]>([{ id: '', title: '自动选择在线职位' }])
const jobIndex = ref(0)
const recJobTitle = ref('')
const onlineJobsLoaded = ref(false)

const selectedJobId = computed(() => {
  const j = jobOptions.value[jobIndex.value]
  return j && j.id ? String(j.id) : ''
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function noop() {}
function toggleArr(arr: string[], val: string) {
  const i = arr.indexOf(val)
  if (i >= 0) arr.splice(i, 1)
  else arr.push(val)
}

function metaText(c: any) {
  return [
    c.gender === 1 ? '男' : c.gender === 2 ? '女' : '',
    c.age ? `${c.age}岁` : '',
    c.workYearsText || '',
    c.degreeText || '',
    c.cityName || cityLabel(c.currentCityCode),
    c.jobStatusText || (c.jobStatus != null ? jobStatusText(c.jobStatus) : '')
  ]
    .filter(Boolean)
    .join(' · ')
}

function expectedText(e: any) {
  const parts = [
    e.cityName || cityLabel(e.cityCode),
    e.categoryName || '',
    e.salaryText || '',
    e.jobTypeText || ''
  ].filter(Boolean)
  return parts.join(' · ') || '暂无求职意向'
}

async function loadQuota() {
  try {
    quota.value = (await talentApi.viewsQuota()) || {}
  } catch {
    /* ignore */
  }
}

function buildSearchParams(pageNum: number) {
  const p: any = { pageNum, pageSize: PAGE_SIZE }
  if (keyword.value.trim()) p.keyword = keyword.value.trim()
  if (filters.cityCode) p.cityCode = filters.cityCode
  if (filters.experienceCodes.length) p.experienceCodes = filters.experienceCodes.join(',')
  if (filters.degreeCodes.length) p.degreeCodes = filters.degreeCodes.join(',')
  if (filters.salaryMinIdx > 0) p.salaryMin = SALARY_OPTIONS[filters.salaryMinIdx]
  if (filters.salaryMaxIdx > 0) p.salaryMax = SALARY_OPTIONS[filters.salaryMaxIdx]
  if (filters.jobStatus !== null) p.jobStatus = filters.jobStatus
  if (filters.activeDays > 0) p.activeDays = filters.activeDays
  if (filters.gender > 0) p.gender = filters.gender
  if (filters.hasAttachment) p.hasAttachment = true
  if (filters.hasWork) p.hasWork = true
  if (filters.schoolKeyword.trim()) p.schoolKeyword = filters.schoolKeyword.trim()
  if (filters.companyKeyword.trim()) p.companyKeyword = filters.companyKeyword.trim()
  if (filters.majorKeyword.trim()) p.majorKeyword = filters.majorKeyword.trim()
  return p
}

async function loadSearch(reset: boolean) {
  if (loading.value) return
  if (reset) page.value = 1
  loading.value = true
  try {
    const res = await talentApi.search(buildSearchParams(page.value))
    const rows = (res && res.list) || []
    list.value = reset ? rows : list.value.concat(rows)
    hasNext.value = !!(res && res.hasNext)
    loadedSearch.value = true
  } catch (e: any) {
    if (e && Number(e.code) === 26007) advDenied.value = true
  } finally {
    loading.value = false
  }
}

async function loadOnlineJobs() {
  if (onlineJobsLoaded.value) return
  onlineJobsLoaded.value = true
  try {
    const res = await recruiterJobApi.list({ pageNum: 1, pageSize: 50, status: '2' })
    const rows = ((res && res.list) || []).filter((j: any) => j && j.id)
    jobOptions.value = [{ id: '', title: '自动选择在线职位' }].concat(
      rows.map((j: any) => ({ id: String(j.id), title: j.title || '未命名职位' }))
    )
  } catch {
    /* 保留自动选择 */
  }
}

async function loadRecommend(reset: boolean) {
  if (loading.value) return
  if (reset) page.value = 1
  loading.value = true
  try {
    const params: any = { pageNum: page.value, pageSize: PAGE_SIZE }
    if (selectedJobId.value) params.jobId = selectedJobId.value
    const res = await talentApi.recommend(params)
    const rows = (res && res.list) || []
    list.value = reset ? rows : list.value.concat(rows)
    hasNext.value = !!(res && res.hasNext)
    recJobTitle.value = (res && res.job && res.job.title) || ''
    loadedRecommend.value = true
  } catch {
    /* toast 已提示 */
  } finally {
    loading.value = false
  }
}

function loadCurrent(reset: boolean) {
  if (tab.value === 'search') return loadSearch(reset)
  return loadRecommend(reset)
}

function switchTab(t: 'search' | 'recommend') {
  if (tab.value === t) return
  tab.value = t
  list.value = []
  hasNext.value = false
  advDenied.value = false
  if (t === 'recommend') {
    loadOnlineJobs()
    if (!loadedRecommend.value) loadRecommend(true)
  } else if (!loadedSearch.value) {
    loadSearch(true)
  }
}

function onSearch() {
  loadSearch(true)
}

function openSheet() {
  Object.assign(draft, {
    ...filters,
    experienceCodes: [...filters.experienceCodes],
    degreeCodes: [...filters.degreeCodes]
  })
  sheetVisible.value = true
}
function resetFilters() {
  Object.assign(draft, emptyFilters())
  advDenied.value = false
}
function applyFilters() {
  Object.assign(filters, {
    ...draft,
    experienceCodes: [...draft.experienceCodes],
    degreeCodes: [...draft.degreeCodes]
  })
  sheetVisible.value = false
  loadSearch(true)
}
function onSalaryMin(e: any) {
  draft.salaryMinIdx = Number(e.detail.value) || 0
}
function onSalaryMax(e: any) {
  draft.salaryMaxIdx = Number(e.detail.value) || 0
}
function onJobChange(e: any) {
  jobIndex.value = Number(e.detail.value) || 0
  loadRecommend(true)
}

function openDetail(c: any) {
  if (!c || !c.userId) return
  uni.navigateTo({ url: `/pages/recruiter/resume-view/index?userId=${c.userId}` })
}

let firstShow = true
onLoad((query: any) => {
  if (query && query.tab === 'recommend') tab.value = 'recommend'
})

onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      return
    }
  }
  if (!store.isRecruiter) return
  loadQuota()
  if (firstShow) {
    firstShow = false
    if (tab.value === 'recommend') {
      loadOnlineJobs()
      loadRecommend(true)
    } else {
      loadSearch(true)
    }
  }
})

onPullDownRefresh(async () => {
  if (store.token && store.isRecruiter) {
    await loadQuota()
    await loadCurrent(true)
  }
  uni.stopPullDownRefresh()
})

onReachBottom(() => {
  if (loading.value || !hasNext.value) return
  page.value += 1
  loadCurrent(false)
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.mt { margin-top: 28rpx; }
.mt4 { margin-top: 4rpx; }
.mt8 { margin-top: 10rpx; }
.tabs { display: flex; background: #fff; border-radius: 16rpx; padding: 8rpx; margin-top: 24rpx; }
.tab { flex: 1; text-align: center; padding: 18rpx 0; font-size: 28rpx; color: #5f7375; border-radius: 12rpx; }
.tab.active { background: #0aa59c; color: #fff; font-weight: 600; }
.quota { display: flex; margin-top: 20rpx; padding: 22rpx 12rpx; }
.quota-item { flex: 1; display: flex; flex-direction: column; align-items: center; }
.q-num { font-size: 32rpx; font-weight: 700; color: #1f2d2f; }
.q-num.on { color: #e6a23c; }
.q-label { margin-top: 6rpx; font-size: 21rpx; color: #8fa2a3; text-align: center; }
.search-bar { display: flex; align-items: center; gap: 16rpx; padding: 20rpx; margin-top: 20rpx; }
.search-input { flex: 1; height: 68rpx; background: #f2f8f8; border-radius: 12rpx; padding: 0 20rpx; font-size: 27rpx; }
.search-btn { margin: 0; height: 68rpx; line-height: 68rpx; }
.filter-bar { display: flex; flex-wrap: wrap; gap: 14rpx; margin-top: 16rpx; }
.filter-chip { font-size: 24rpx; color: #5f7375; background: #fff; padding: 10rpx 22rpx; border-radius: 28rpx; border: 1rpx solid #e4e7ed; }
.filter-chip.on { color: #0aa59c; border-color: #b3d8ff; background: #e8f8f7; }
.filter-chip.more { color: #0aa59c; }
.rec-row { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; }
.rec-label { font-size: 28rpx; font-weight: 600; color: #1f2d2f; }
.rec-picker { flex: 1; text-align: right; }
.rec-picker-val { font-size: 27rpx; color: #0aa59c; padding: 8rpx 0; }
.talent { display: flex; flex-direction: column; }
.t-head { display: flex; align-items: center; }
.avatar { width: 92rpx; height: 92rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 36rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 92rpx; height: 92rpx; }
.t-main { margin-left: 20rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.t-name-row { display: flex; align-items: center; gap: 10rpx; flex-wrap: wrap; }
.t-name { font-size: 31rpx; font-weight: 700; color: #1f2d2f; }
.top-tag { font-size: 20rpx; color: #e6a23c; background: #fdf6ec; padding: 2rpx 12rpx; border-radius: 8rpx; }
.score-tag { font-size: 20rpx; color: #67c23a; background: #f0f9eb; padding: 2rpx 12rpx; border-radius: 8rpx; }
.active-text { margin-top: 6rpx; font-size: 22rpx; color: #67c23a; }
.expect { margin-top: 18rpx; background: #f0f8f8; border-radius: 12rpx; padding: 14rpx 18rpx; }
.expect-text { font-size: 26rpx; color: #0aa59c; font-weight: 600; }
.t-tags { margin-top: 16rpx; display: flex; flex-wrap: wrap; gap: 12rpx; align-items: center; }
.skill-chip { font-size: 22rpx; color: #5f7375; background: #f2f8f8; padding: 6rpx 16rpx; border-radius: 20rpx; }
.att-tag { font-size: 22rpx; color: #67c23a; background: #f0f9eb; padding: 6rpx 16rpx; border-radius: 20rpx; }
.reason-row { margin-top: 14rpx; display: flex; flex-wrap: wrap; gap: 10rpx; }
.reason-chip { font-size: 21rpx; color: #e6a23c; background: #fdf6ec; padding: 4rpx 14rpx; border-radius: 8rpx; }
.clamp { display: block; margin-top: 14rpx; line-height: 1.6; }
.foot { text-align: center; padding: 28rpx 0 8rpx; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 40rpx; box-sizing: border-box; display: flex; flex-direction: column; max-height: 84vh; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 12rpx; }
.sheet-scroll { flex: 1; max-height: 62vh; }
.f-sec { padding: 18rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.f-sec:last-child { border-bottom: none; }
.f-label-row { display: flex; align-items: center; justify-content: space-between; }
.f-label { display: block; font-size: 26rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 14rpx; }
.f-label-row .f-label { margin-bottom: 0; }
.f-chips { display: flex; flex-wrap: wrap; gap: 14rpx; }
.f-chip { font-size: 24rpx; color: #5f7375; background: #f2f8f8; padding: 10rpx 22rpx; border-radius: 24rpx; }
.f-chip.on { color: #0aa59c; background: #e8f8f7; font-weight: 600; }
.f-salary { display: flex; gap: 16rpx; }
.f-salary picker { flex: 1; }
.pick-box { background: #f2f8f8; border-radius: 12rpx; padding: 16rpx 18rpx; font-size: 25rpx; color: #1f2d2f; text-align: center; }
.adv-badge { font-size: 21rpx; color: #8fa2a3; background: #f4f4f5; padding: 4rpx 14rpx; border-radius: 8rpx; }
.adv-badge.on { color: #e6a23c; background: #fdf6ec; }
.adv-tip { display: block; margin-top: 12rpx; font-size: 22rpx; color: #e6a23c; }
.f-input { margin-top: 14rpx; border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 0 20rpx; height: 72rpx; font-size: 26rpx; }
.sheet-foot { display: flex; gap: 16rpx; margin-top: 20rpx; }
.sheet-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 28rpx; border-radius: 14rpx; margin: 0; }
.sheet-btn.ghost { background: #f2f8f8; color: #5f7375; }
</style>
