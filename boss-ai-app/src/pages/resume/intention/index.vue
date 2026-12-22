<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理求职意向</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="top-bar">
        <text class="top-title">求职意向（{{ intentions.length }}/3）</text>
        <view class="add-btn" :class="{ disabled: intentions.length >= 3 }" @click="openAdd">＋ 新增意向</view>
      </view>

      <view v-if="loading && !data" class="card tip">加载中...</view>
      <view v-else-if="!intentions.length" class="card tip">
        <text class="tip-title">暂无求职意向</text>
        <text class="muted small mt8">添加期望城市、职位与薪资，让招聘者更了解你</text>
        <button type="primary" size="mini" class="mt" @click="openAdd">新增意向</button>
      </view>

      <view v-for="it in intentions" :key="it.id" class="item-card">
        <view class="ic-head">
          <text class="ic-title">{{ it.cityName || cityLabel(it.cityCode) }} · {{ it.categoryName || it.categoryId }}</text>
          <text v-if="Number(it.isDefault) === 1" class="default-tag">默认</text>
        </view>
        <view class="ic-meta">
          <text class="tag">{{ it.salaryText || '面议' }}</text>
          <text class="tag">{{ jobTypeText(it.jobType) }}</text>
        </view>
        <view class="ic-actions">
          <text v-if="Number(it.isDefault) !== 1" class="act primary" @click="setDefault(it)">设为默认</text>
          <text class="act primary" @click="openEdit(it)">编辑</text>
          <text class="act danger" @click="remove(it)">删除</text>
        </view>
      </view>

      <view v-if="sheetVisible" class="mask" @click="sheetVisible = false">
        <view class="sheet" @click.stop="noop">
          <view class="sheet-head">
            <text class="sheet-title">{{ editingId ? '编辑求职意向' : '新增求职意向' }}</text>
            <text class="sheet-close" @click="sheetVisible = false">✕</text>
          </view>

          <view class="field">
            <text class="label">期望城市</text>
            <picker mode="selector" :range="cityNames" :value="cityIndex" @change="onCityChange">
              <view class="picker">{{ cityNames[cityIndex] }}</view>
            </picker>
          </view>

          <view class="field">
            <text class="label">职位分类</text>
            <picker mode="selector" :range="categoryLabels" :value="categoryIndex" @change="onCategoryChange">
              <view class="picker">{{ categoryLabels[categoryIndex] || '请选择职位分类' }}</view>
            </picker>
          </view>

          <view class="field">
            <text class="label">薪资范围</text>
            <view class="salary-row">
              <picker mode="selector" :range="salaryLabels" :value="salaryMinIndex" @change="onSalaryMinChange">
                <view class="picker salary-picker">{{ salaryLabels[salaryMinIndex] }}</view>
              </picker>
              <text class="dash">-</text>
              <picker mode="selector" :range="salaryLabels" :value="salaryMaxIndex" @change="onSalaryMaxChange">
                <view class="picker salary-picker">{{ salaryLabels[salaryMaxIndex] }}</view>
              </picker>
            </view>
          </view>

          <view class="field">
            <text class="label">工作类型</text>
            <view class="chips">
              <text v-for="t in JOB_TYPE_OPTIONS" :key="t.value" class="chip" :class="{ on: Number(form.jobType) === t.value }" @click="form.jobType = t.value">{{ t.name }}</text>
            </view>
          </view>

          <view class="field">
            <text class="label">设为默认</text>
            <switch :checked="!!form.isDefault" color="#0aa59c" style="transform: scale(0.85);" @change="onDefaultChange" />
          </view>

          <view class="sheet-foot">
            <button size="mini" class="sheet-btn" @click="sheetVisible = false">取消</button>
            <button size="mini" type="primary" class="sheet-btn" :disabled="saving" @click="save">{{ saving ? '保存中...' : '保存' }}</button>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'
import { jobApi } from '@/api/job'
import { cityLabel, JOB_TYPE_OPTIONS, RESUME_CITIES, SALARY_OPTIONS, salaryOptionText } from '@/utils/resume'

const store = useUserStore()

const loading = ref(false)
const saving = ref(false)
const data = ref<any>(null)
const categoryOptions = ref<{ id: string; label: string }[]>([])
const sheetVisible = ref(false)
const editingId = ref('')
const form = reactive<any>({
  cityCode: '310100',
  categoryId: '',
  salaryMin: 0,
  salaryMax: 0,
  jobType: 1,
  isDefault: false
})

const intentions = computed<any[]>(() => data.value?.intentions || [])
const cityNames = RESUME_CITIES.map((c) => c.name)
const cityIndex = computed(() => {
  const i = RESUME_CITIES.findIndex((c) => c.code === form.cityCode)
  return i >= 0 ? i : 1
})
const categoryLabels = computed(() => categoryOptions.value.map((o) => o.label))
const categoryIndex = computed(() => {
  const i = categoryOptions.value.findIndex((o) => o.id === String(form.categoryId))
  return i >= 0 ? i : 0
})
const salaryLabels = SALARY_OPTIONS.map((v) => salaryOptionText(v))
const salaryMinIndex = computed(() => {
  const i = SALARY_OPTIONS.indexOf(Number(form.salaryMin) || 0)
  return i >= 0 ? i : 0
})
const salaryMaxIndex = computed(() => {
  const i = SALARY_OPTIONS.indexOf(Number(form.salaryMax) || 0)
  return i >= 0 ? i : 0
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function noop() {
  /* 阻止冒泡 */
}

async function loadCategories() {
  if (categoryOptions.value.length) return
  try {
    const tree = (await jobApi.categoriesTree()) || []
    const out: { id: string; label: string }[] = []
    for (const g of tree) {
      const children = g.children || []
      if (children.length) {
        for (const c of children) out.push({ id: String(c.id), label: `${g.name} · ${c.name}` })
      } else {
        out.push({ id: String(g.id), label: String(g.name) })
      }
    }
    categoryOptions.value = out
  } catch {
    /* 已 toast */
  }
}

async function load() {
  if (!store.token) return
  loading.value = true
  try {
    data.value = await resumeApi.getMyResume()
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

function openAdd() {
  if (intentions.value.length >= 3) {
    uni.showToast({ title: '最多添加 3 条求职意向', icon: 'none' })
    return
  }
  editingId.value = ''
  const java = categoryOptions.value.find((o) => o.id === '18')
  form.cityCode = '310100'
  form.categoryId = java?.id || categoryOptions.value[0]?.id || ''
  form.salaryMin = 0
  form.salaryMax = 0
  form.jobType = 1
  form.isDefault = intentions.value.length === 0
  sheetVisible.value = true
}

function openEdit(it: any) {
  editingId.value = String(it.id)
  form.cityCode = it.cityCode || '310100'
  form.categoryId = String(it.categoryId || '')
  form.salaryMin = Number(it.salaryMin) || 0
  form.salaryMax = Number(it.salaryMax) || 0
  form.jobType = Number(it.jobType) || 1
  form.isDefault = Number(it.isDefault) === 1
  sheetVisible.value = true
}

function onCityChange(e: any) {
  form.cityCode = RESUME_CITIES[Number(e.detail.value)]?.code || '310100'
}
function onCategoryChange(e: any) {
  form.categoryId = categoryOptions.value[Number(e.detail.value)]?.id || ''
}
function onSalaryMinChange(e: any) {
  form.salaryMin = SALARY_OPTIONS[Number(e.detail.value)] ?? 0
}
function onSalaryMaxChange(e: any) {
  form.salaryMax = SALARY_OPTIONS[Number(e.detail.value)] ?? 0
}
function onDefaultChange(e: any) {
  form.isDefault = !!e.detail.value
}

function buildPayload() {
  return {
    cityCode: form.cityCode,
    categoryId: form.categoryId ? Number(form.categoryId) : null,
    salaryMin: Number(form.salaryMin) || 0,
    salaryMax: Number(form.salaryMax) || 0,
    jobType: Number(form.jobType) || 1,
    isDefault: form.isDefault ? 1 : 0
  }
}

async function save() {
  if (saving.value) return
  if (!form.cityCode) {
    uni.showToast({ title: '请选择期望城市', icon: 'none' })
    return
  }
  if (!form.categoryId) {
    uni.showToast({ title: '请选择职位分类', icon: 'none' })
    return
  }
  const min = Number(form.salaryMin) || 0
  const max = Number(form.salaryMax) || 0
  if (min > 0 && max > 0 && min > max) {
    uni.showToast({ title: '薪资下限不能大于上限', icon: 'none' })
    return
  }
  saving.value = true
  try {
    const payload = buildPayload()
    const res = editingId.value
      ? await resumeApi.updateIntention(editingId.value, payload)
      : await resumeApi.addIntention(payload)
    if (res) data.value = res
    else await load()
    sheetVisible.value = false
    uni.showToast({ title: '已保存', icon: 'success' })
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

async function setDefault(it: any) {
  if (Number(it.isDefault) === 1) return
  try {
    const res = await resumeApi.updateIntention(String(it.id), {
      cityCode: it.cityCode,
      categoryId: Number(it.categoryId),
      salaryMin: Number(it.salaryMin) || 0,
      salaryMax: Number(it.salaryMax) || 0,
      jobType: Number(it.jobType) || 1,
      isDefault: 1
    })
    if (res) data.value = res
    else await load()
    uni.showToast({ title: '已设为默认意向', icon: 'success' })
  } catch {
    /* 已 toast */
  }
}

function remove(it: any) {
  uni.showModal({
    title: '删除求职意向',
    content: '确定删除该求职意向？',
    confirmText: '删除',
    confirmColor: '#f56c6c',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        const r = await resumeApi.deleteIntention(String(it.id))
        if (r) data.value = r
        else await load()
        uni.showToast({ title: '已删除', icon: 'success' })
      } catch {
        /* 已 toast */
      }
    }
  })
}

onShow(async () => {
  if (!store.token) return
  await loadCategories()
  await load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; }
.small { font-size: 24rpx; }
.mt { margin-top: 28rpx; }
.mt8 { margin-top: 10rpx; }
.top-bar { display: flex; justify-content: space-between; align-items: center; }
.top-title { font-size: 32rpx; font-weight: 700; }
.add-btn { font-size: 26rpx; color: #0aa59c; padding: 10rpx 22rpx; background: #e8f8f7; border-radius: 32rpx; font-weight: 600; }
.add-btn.disabled { color: #a9b8b9; background: #f4f4f5; }
.item-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.ic-head { display: flex; justify-content: space-between; align-items: center; }
.ic-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; flex: 1; }
.default-tag { font-size: 22rpx; color: #67c23a; background: #f0f9eb; padding: 4rpx 14rpx; border-radius: 8rpx; flex-shrink: 0; }
.ic-meta { margin-top: 14rpx; display: flex; gap: 12rpx; flex-wrap: wrap; }
.tag { font-size: 23rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 16rpx; border-radius: 8rpx; }
.ic-actions { margin-top: 20rpx; padding-top: 18rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: flex-end; }
.act { margin-left: 36rpx; font-size: 26rpx; }
.act.primary { color: #0aa59c; font-weight: 600; }
.act.danger { color: #f56c6c; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); z-index: 90; display: flex; align-items: flex-end; }
.sheet { width: 100%; max-height: 86vh; overflow-y: auto; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 28rpx 28rpx 44rpx; box-sizing: border-box; }
.sheet-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8rpx; }
.sheet-title { font-size: 31rpx; font-weight: 700; }
.sheet-close { font-size: 32rpx; color: #8fa2a3; padding: 6rpx 12rpx; }
.field { display: flex; align-items: center; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; }
.field:last-of-type { border-bottom: none; }
.label { width: 150rpx; font-size: 27rpx; color: #5f7375; flex-shrink: 0; }
picker { flex: 1; }
.picker { height: 70rpx; line-height: 70rpx; padding: 0 20rpx; background: #f2f8f8; border-radius: 12rpx; font-size: 27rpx; color: #1f2d2f; flex: 1; }
.salary-row { flex: 1; display: flex; align-items: center; gap: 12rpx; }
.salary-picker { text-align: center; }
.dash { color: #8fa2a3; }
.chips { display: flex; gap: 14rpx; flex: 1; }
.chip { padding: 10rpx 28rpx; border-radius: 32rpx; background: #f4f4f5; color: #5f7375; font-size: 25rpx; }
.chip.on { background: #0aa59c; color: #fff; font-weight: 600; }
.sheet-foot { display: flex; gap: 20rpx; margin-top: 28rpx; }
.sheet-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 28rpx; }
</style>
