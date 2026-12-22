<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后再发布职位</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="loading" class="card tip">加载中...</view>

    <template v-else>
      <view v-if="closed" class="card tip">
        <text class="tip-title">该职位已关闭，不可编辑</text>
        <text class="muted small mt8">可复制职位后重新发布</text>
        <button type="primary" size="mini" class="mt" @click="goBack">返回职位列表</button>
      </view>

      <template v-else>
        <view class="card form-card">
          <view class="f-row">
            <text class="f-label required">职位名称</text>
            <input v-model="form.title" class="f-input" maxlength="100" placeholder="如：高级Java开发工程师" />
          </view>

          <view class="f-row">
            <text class="f-label required">职位分类</text>
            <picker mode="selector" :range="categoryLabels" :value="categoryIdx" @change="onCategoryChange">
              <view class="f-picker">
                <text :class="form.categoryId ? 'f-value' : 'placeholder'">{{ categoryText }}</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label required">薪资范围</text>
            <view class="salary-row">
              <picker mode="selector" :range="minLabels" :value="minIdx" @change="onMinChange">
                <view class="f-picker salary-pick">
                  <text class="f-value">{{ form.salaryMin }} 元</text>
                  <text class="arrow">›</text>
                </view>
              </picker>
              <text class="dash">—</text>
              <picker mode="selector" :range="maxLabels" :value="maxIdx" @change="onMaxChange">
                <view class="f-picker salary-pick">
                  <text class="f-value">{{ form.salaryMax }} 元</text>
                  <text class="arrow">›</text>
                </view>
              </picker>
            </view>
          </view>

          <view class="f-row">
            <text class="f-label">薪资月数</text>
            <picker mode="selector" :range="monthLabels" :value="monthIdx" @change="onMonthChange">
              <view class="f-picker">
                <text class="f-value">{{ form.salaryMonths }} 薪</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label required">工作城市</text>
            <picker mode="selector" :range="cityLabels" :value="cityIdx" @change="onCityChange">
              <view class="f-picker">
                <text :class="form.cityCode ? 'f-value' : 'placeholder'">{{ cityText }}</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label">商圈</text>
            <input v-model="form.businessArea" class="f-input" maxlength="50" placeholder="选填，如：张江" />
          </view>

          <view class="f-row">
            <text class="f-label">详细地址</text>
            <input v-model="form.address" class="f-input" maxlength="255" placeholder="选填，工作地址" />
          </view>

          <view class="f-row">
            <text class="f-label">经验要求</text>
            <picker mode="selector" :range="expLabels" :value="expIdx" @change="onExpChange">
              <view class="f-picker">
                <text class="f-value">{{ expLabels[expIdx] }}</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label">学历要求</text>
            <picker mode="selector" :range="degreeLabels" :value="degreeIdx" @change="onDegreeChange">
              <view class="f-picker">
                <text class="f-value">{{ degreeLabels[degreeIdx] }}</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row half-row">
            <view class="half">
              <text class="f-label">工作性质</text>
              <picker mode="selector" :range="typeLabels" :value="typeIdx" @change="onTypeChange">
                <view class="f-picker">
                  <text class="f-value">{{ typeLabels[typeIdx] }}</text>
                  <text class="arrow">›</text>
                </view>
              </picker>
            </view>
            <view class="half">
              <text class="f-label">招聘人数</text>
              <input v-model="headcountText" class="f-input" type="number" maxlength="3" placeholder="1" />
            </view>
          </view>

          <view class="f-block">
            <text class="f-label">福利标签</text>
            <view class="chips">
              <text
                v-for="b in benefitChoices"
                :key="b"
                class="chip"
                :class="{ on: form.benefits.includes(b) }"
                @click="toggleBenefit(b)"
              >{{ b }}</text>
            </view>
            <view class="custom-row">
              <input v-model="customBenefit" class="f-input custom-input" maxlength="30" placeholder="自定义福利，如：免费三餐" @confirm="addCustomBenefit" />
              <text class="add-link" @click="addCustomBenefit">添加</text>
            </view>
            <text class="muted small">已选 {{ form.benefits.length }}/20 个</text>
          </view>

          <view class="f-block">
            <text class="f-label required">职位描述</text>
            <textarea v-model="form.description" class="f-textarea" maxlength="20000" placeholder="请填写岗位职责、任职要求等" />
            <text class="muted small">{{ (form.description || '').length }}/20000</text>
          </view>
        </view>

        <view v-if="editingId && canSubmitOnSave" class="card switch-card">
          <view class="switch-row">
            <view class="switch-main">
              <text class="f-label">保存并提交审核</text>
              <text class="muted small">开启后将提交平台审核，审核通过后自动上线</text>
            </view>
            <switch :checked="form.submit" color="#0aa59c" @change="onSubmitToggle" />
          </view>
        </view>

        <view class="save-bar">
          <button size="mini" class="save-btn ghost" :disabled="saving" @click="save(false)">{{ editingId ? '保存修改' : '存为草稿' }}</button>
          <button type="primary" size="mini" class="save-btn" :disabled="saving" @click="save(true)">{{ saving ? '保存中...' : editingId ? (canSubmitOnSave && form.submit ? '保存并提交审核' : '保存修改') : '保存并提交审核' }}</button>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { jobApi, recruiterJobApi } from '@/api/job'
import { RESUME_CITIES } from '@/utils/resume'
import {
  JOB_EXP_OPTIONS,
  JOB_DEGREE_OPTIONS,
  JOB_TYPE_OPTIONS,
  JOB_SALARY_OPTIONS,
  SALARY_MONTH_OPTIONS,
  JOB_BENEFIT_OPTIONS
} from '@/utils/recruiter'

const store = useUserStore()

interface CatOption { id: string; label: string }
const categories = ref<CatOption[]>([])
const loading = ref(false)
const saving = ref(false)
const editingId = ref('')
const closed = ref(false)
const started = ref(false)

const form = reactive<any>({
  title: '',
  categoryId: '',
  salaryMin: 10000,
  salaryMax: 20000,
  salaryMonths: 12,
  cityCode: '310100',
  districtCode: '',
  businessArea: '',
  address: '',
  lng: null as number | null,
  lat: null as number | null,
  experienceCode: '0',
  degreeCode: '0',
  jobType: 1,
  headcount: 1,
  benefits: [] as string[],
  description: '',
  submit: true
})
const headcountText = ref('1')
const customBenefit = ref('')
const customExtras = ref<string[]>([])

const canSubmitOnSave = computed(() => {
  if (!editingId.value) return true
  return currentStatus.value !== undefined && [0, 3, 4, 6].includes(Number(currentStatus.value))
})
const currentStatus = ref<number | undefined>(undefined)

const categoryLabels = computed(() => categories.value.map((c) => c.label))
const categoryIdx = computed(() => {
  const i = categories.value.findIndex((c) => String(c.id) === String(form.categoryId))
  return i < 0 ? 0 : i
})
const categoryText = computed(() => {
  const c = categories.value.find((x) => String(x.id) === String(form.categoryId))
  return c ? c.label : '请选择职位分类'
})

const minOptions = computed(() => {
  const a = [...JOB_SALARY_OPTIONS]
  const v = Number(form.salaryMin)
  if (v && !a.includes(v)) { a.push(v); a.sort((x, y) => x - y) }
  return a
})
const maxOptions = computed(() => {
  const a = [...JOB_SALARY_OPTIONS]
  const v = Number(form.salaryMax)
  if (v && !a.includes(v)) { a.push(v); a.sort((x, y) => x - y) }
  return a
})
const minLabels = computed(() => minOptions.value.map((n) => n + ' 元'))
const maxLabels = computed(() => maxOptions.value.map((n) => n + ' 元'))
const minIdx = computed(() => Math.max(0, minOptions.value.indexOf(Number(form.salaryMin))))
const maxIdx = computed(() => Math.max(0, maxOptions.value.indexOf(Number(form.salaryMax))))

const monthLabels = SALARY_MONTH_OPTIONS.map((n) => n + ' 薪')
const monthIdx = computed(() => Math.max(0, SALARY_MONTH_OPTIONS.indexOf(Number(form.salaryMonths))))
const cityLabels = RESUME_CITIES.map((c) => c.name)
const cityIdx = computed(() => Math.max(0, RESUME_CITIES.findIndex((c) => c.code === String(form.cityCode))))
const cityText = computed(() => {
  const c = RESUME_CITIES.find((x) => x.code === String(form.cityCode))
  return c ? c.name : '请选择城市'
})
const expLabels = JOB_EXP_OPTIONS.map((o) => o.label)
const expIdx = computed(() => Math.max(0, JOB_EXP_OPTIONS.findIndex((o) => o.value === String(form.experienceCode))))
const degreeLabels = JOB_DEGREE_OPTIONS.map((o) => o.label)
const degreeIdx = computed(() => Math.max(0, JOB_DEGREE_OPTIONS.findIndex((o) => o.value === String(form.degreeCode))))
const typeLabels = JOB_TYPE_OPTIONS.map((o) => o.label)
const typeIdx = computed(() => Math.max(0, JOB_TYPE_OPTIONS.findIndex((o) => o.value === Number(form.jobType))))

const benefitChoices = computed(() => {
  const arr = [...JOB_BENEFIT_OPTIONS]
  for (const b of [...form.benefits, ...customExtras.value]) {
    if (b && !arr.includes(b)) arr.push(b)
  }
  return arr
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goBack() {
  uni.navigateBack()
}

function onCategoryChange(e: any) {
  const i = Number(e.detail.value)
  const c = categories.value[i]
  if (c) form.categoryId = c.id
}
function onMinChange(e: any) {
  form.salaryMin = minOptions.value[Number(e.detail.value)] || form.salaryMin
}
function onMaxChange(e: any) {
  form.salaryMax = maxOptions.value[Number(e.detail.value)] || form.salaryMax
}
function onMonthChange(e: any) {
  form.salaryMonths = SALARY_MONTH_OPTIONS[Number(e.detail.value)] || 12
}
function onCityChange(e: any) {
  const c = RESUME_CITIES[Number(e.detail.value)]
  if (c) form.cityCode = c.code
}
function onExpChange(e: any) {
  const o = JOB_EXP_OPTIONS[Number(e.detail.value)]
  if (o) form.experienceCode = o.value
}
function onDegreeChange(e: any) {
  const o = JOB_DEGREE_OPTIONS[Number(e.detail.value)]
  if (o) form.degreeCode = o.value
}
function onTypeChange(e: any) {
  const o = JOB_TYPE_OPTIONS[Number(e.detail.value)]
  if (o) form.jobType = o.value
}
function onSubmitToggle(e: any) {
  form.submit = !!e.detail.value
}
function toggleBenefit(b: string) {
  const i = form.benefits.indexOf(b)
  if (i >= 0) form.benefits.splice(i, 1)
  else if (form.benefits.length < 20) form.benefits.push(b)
  else uni.showToast({ title: '最多选择20个福利标签', icon: 'none' })
}
function addCustomBenefit() {
  const v = (customBenefit.value || '').trim()
  if (!v) return
  if (v.length > 30) {
    uni.showToast({ title: '福利标签最多30字', icon: 'none' })
    return
  }
  if (!form.benefits.includes(v)) {
    if (form.benefits.length >= 20) {
      uni.showToast({ title: '最多选择20个福利标签', icon: 'none' })
      return
    }
    form.benefits.push(v)
    if (!customExtras.value.includes(v)) customExtras.value.push(v)
  }
  customBenefit.value = ''
}

function applyDetail(d: any) {
  currentStatus.value = d.status
  if (Number(d.status) === 5) {
    closed.value = true
    return
  }
  form.title = d.title || ''
  form.categoryId = d.categoryId != null ? String(d.categoryId) : ''
  form.salaryMin = Number(d.salaryMin) || 10000
  form.salaryMax = Number(d.salaryMax) || 20000
  form.salaryMonths = Number(d.salaryMonths) || 12
  form.cityCode = d.cityCode || ''
  form.districtCode = d.districtCode || ''
  form.businessArea = d.businessArea || ''
  form.address = d.address || ''
  form.lng = d.lng != null ? Number(d.lng) : null
  form.lat = d.lat != null ? Number(d.lat) : null
  form.experienceCode = d.experienceCode != null ? String(d.experienceCode) : '0'
  form.degreeCode = d.degreeCode != null ? String(d.degreeCode) : '0'
  form.jobType = Number(d.jobType) || 1
  form.headcount = Number(d.headcount) || 1
  headcountText.value = String(form.headcount)
  form.benefits = Array.isArray(d.benefits) ? [...d.benefits] : []
  form.description = d.description || ''
  form.submit = false
}

function validate(): string {
  if (!form.title || !String(form.title).trim()) return '请填写职位名称'
  if (String(form.title).trim().length > 100) return '职位名称不能超过100字'
  if (!form.categoryId) return '请选择职位分类'
  const smin = Number(form.salaryMin)
  const smax = Number(form.salaryMax)
  if (!smin || !smax || smin <= 0 || smax <= 0) return '请选择薪资范围'
  if (smax < smin) return '最高薪资不能低于最低薪资'
  if (smax > 1000000) return '最高薪资不能超过1000000元'
  if (!form.cityCode) return '请选择工作城市'
  const hc = Number(headcountText.value)
  if (!Number.isInteger(hc) || hc < 1 || hc > 999) return '招聘人数需为1-999的整数'
  if (!form.description || !String(form.description).trim()) return '请填写职位描述'
  if (String(form.description).length > 20000) return '职位描述不能超过20000字'
  return ''
}

async function save(withSubmit: boolean) {
  if (saving.value) return
  const err = validate()
  if (err) {
    uni.showToast({ title: err, icon: 'none' })
    return
  }
  const hc = Number(headcountText.value)
  form.headcount = hc
  const payload: any = {
    title: String(form.title).trim(),
    categoryId: form.categoryId,
    salaryMin: Number(form.salaryMin),
    salaryMax: Number(form.salaryMax),
    salaryMonths: Number(form.salaryMonths) || 12,
    cityCode: form.cityCode,
    districtCode: form.districtCode || '',
    businessArea: (form.businessArea || '').trim(),
    address: (form.address || '').trim(),
    lng: form.lng,
    lat: form.lat,
    experienceCode: form.experienceCode,
    degreeCode: form.degreeCode,
    jobType: Number(form.jobType) || 1,
    headcount: hc,
    benefits: form.benefits,
    description: String(form.description).trim(),
    submit: editingId.value ? (canSubmitOnSave.value && form.submit && withSubmit) : withSubmit
  }
  saving.value = true
  try {
    if (editingId.value) {
      await recruiterJobApi.update(editingId.value, payload)
      uni.showToast({ title: payload.submit ? '已保存并提交审核' : '已保存修改', icon: 'success' })
    } else {
      await recruiterJobApi.create(payload)
      uni.showToast({ title: payload.submit ? '已提交审核' : '已保存草稿', icon: 'success' })
    }
    setTimeout(() => uni.navigateBack(), 500)
  } catch {
    /* toast 已提示 */
  } finally {
    saving.value = false
  }
}

async function init(id: string) {
  loading.value = true
  try {
    if (!store.me) {
      try { await store.fetchMe() } catch { /* ignore */ }
    }
    try {
      const tree = await jobApi.categoriesTree()
      const flat: CatOption[] = []
      for (const p of tree || []) {
        for (const c of p.children || []) flat.push({ id: String(c.id), label: `${p.name} / ${c.name}` })
      }
      categories.value = flat
    } catch {
      categories.value = []
    }
    if (id) {
      editingId.value = id
      const d = await recruiterJobApi.detail(id)
      applyDetail(d || {})
    }
  } catch {
    /* toast 已提示 */
  } finally {
    loading.value = false
  }
}

onLoad((query: any) => {
  if (started.value) return
  started.value = true
  const id = query && query.id ? String(query.id) : ''
  init(id)
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 170rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 16rpx 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.mt { margin-top: 28rpx; }
.mt8 { margin-top: 10rpx; }
.form-card { padding-bottom: 10rpx; }
.f-row { display: flex; align-items: center; justify-content: space-between; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; gap: 20rpx; }
.f-label { font-size: 27rpx; color: #1f2d2f; flex-shrink: 0; }
.f-label.required::before { content: '*'; color: #f56c6c; margin-right: 6rpx; }
.f-input { flex: 1; text-align: right; font-size: 27rpx; color: #1f2d2f; min-height: 44rpx; }
.f-picker { display: flex; align-items: center; justify-content: flex-end; min-height: 44rpx; }
.f-value { font-size: 27rpx; color: #1f2d2f; text-align: right; }
.placeholder { font-size: 27rpx; color: #a9b8b9; }
.arrow { color: #a9b8b9; font-size: 28rpx; margin-left: 10rpx; }
.salary-row { display: flex; align-items: center; gap: 10rpx; }
.salary-pick { padding: 0 4rpx; }
.dash { color: #8fa2a3; font-size: 24rpx; }
.f-row.half-row { align-items: flex-start; }
.half { flex: 1; display: flex; flex-direction: column; gap: 12rpx; min-width: 0; }
.half .f-input { text-align: left; border: 1rpx solid #e4e7ed; border-radius: 10rpx; padding: 10rpx 16rpx; }
.f-block { padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; display: flex; flex-direction: column; gap: 14rpx; }
.f-block:last-child { border-bottom: none; }
.chips { display: flex; flex-wrap: wrap; gap: 12rpx; }
.chip { font-size: 24rpx; color: #5f7375; background: #f2f8f8; padding: 8rpx 20rpx; border-radius: 24rpx; }
.chip.on { color: #fff; background: #0aa59c; }
.custom-row { display: flex; align-items: center; gap: 16rpx; }
.custom-input { text-align: left; border: 1rpx solid #e4e7ed; border-radius: 10rpx; padding: 10rpx 16rpx; height: 60rpx; }
.add-link { font-size: 25rpx; color: #0aa59c; flex-shrink: 0; padding: 8rpx 12rpx; }
.f-textarea { width: 100%; box-sizing: border-box; min-height: 240rpx; font-size: 26rpx; color: #1f2d2f; line-height: 1.6; background: #f3f9f9; border-radius: 12rpx; padding: 18rpx; }
.switch-card { padding: 8rpx 28rpx; }
.switch-row { display: flex; align-items: center; justify-content: space-between; gap: 20rpx; padding: 16rpx 0; }
.switch-main { display: flex; flex-direction: column; gap: 6rpx; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); display: flex; gap: 20rpx; }
.save-btn { flex: 1; height: 84rpx; line-height: 84rpx; font-size: 29rpx; border-radius: 16rpx; margin: 0; }
.save-btn.ghost { background: #f2f8f8; color: #5f7375; }
</style>
