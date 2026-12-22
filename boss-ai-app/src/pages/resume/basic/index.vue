<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后完善基本信息</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="loading" class="card tip">加载中...</view>

      <template v-else>
        <view class="card">
          <view class="avatar-row">
            <view class="avatar">
              <image v-if="avatar" :src="avatar" class="avatar-img" mode="aspectFill" />
              <text v-else>{{ (form.nickname || '我')[0] }}</text>
            </view>
            <view class="avatar-info">
              <text class="avatar-name">{{ form.nickname || '未设置姓名' }}</text>
              <text class="muted small">头像上传将在接入文件服务后开放</text>
            </view>
          </view>

          <view class="field">
            <text class="label">姓名 / 昵称</text>
            <input v-model="form.nickname" class="input" maxlength="64" placeholder="请输入姓名或昵称" />
          </view>

          <view class="field">
            <text class="label">性别</text>
            <view class="chips">
              <text v-for="g in GENDERS" :key="g.value" class="chip" :class="{ on: Number(form.gender) === g.value }" @click="form.gender = g.value">{{ g.name }}</text>
            </view>
          </view>

          <view class="field">
            <text class="label">出生年份</text>
            <input v-model="form.birthYear" class="input" type="number" maxlength="4" placeholder="如 1998" />
          </view>

          <view class="field">
            <text class="label">所在城市</text>
            <picker mode="selector" :range="cityNames" :value="cityIndex" @change="onCityChange">
              <view class="picker">{{ form.currentCityCode ? cityNames[cityIndex] : '请选择城市' }}</view>
            </picker>
          </view>

          <view class="field">
            <text class="label">工作年限</text>
            <picker mode="selector" :range="workYearNames" :value="workYearIndex" @change="onWorkYearsChange">
              <view class="picker">{{ workYearNames[workYearIndex] }}</view>
            </picker>
          </view>

          <view class="field">
            <text class="label">最高学历</text>
            <picker mode="selector" :range="degreeNames" :value="degreeIndex" @change="onDegreeChange">
              <view class="picker">{{ degreeNames[degreeIndex] }}</view>
            </picker>
          </view>

          <view class="field">
            <text class="label">求职状态</text>
            <picker mode="selector" :range="jobStatusNames" :value="jobStatusIndex" @change="onJobStatusChange">
              <view class="picker">{{ jobStatusNames[jobStatusIndex] }}</view>
            </picker>
          </view>

          <view class="field col">
            <text class="label">个人优势</text>
            <textarea v-model="form.advantage" class="textarea" maxlength="1000" placeholder="突出你的核心竞争力，最多 1000 字" />
          </view>

          <view class="field col">
            <text class="label">自我介绍</text>
            <textarea v-model="form.selfIntro" class="textarea" maxlength="1000" placeholder="简要介绍你的经历与求职期望，最多 1000 字" />
          </view>
        </view>

        <view class="save-bar">
          <button type="primary" class="save-btn" :disabled="saving" @click="save">{{ saving ? '保存中...' : '保存基本信息' }}</button>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { authApi } from '@/api/auth'
import { resumeApi } from '@/api/resume'
import { DEGREE_OPTIONS, JOB_STATUS_OPTIONS, RESUME_CITIES, WORK_YEARS_OPTIONS } from '@/utils/resume'

const store = useUserStore()

const GENDERS = [
  { value: 0, name: '保密' },
  { value: 1, name: '男' },
  { value: 2, name: '女' }
]

const loading = ref(false)
const saving = ref(false)
const avatar = ref('')
const form = reactive<any>({
  nickname: '',
  gender: 0,
  birthYear: '',
  currentCityCode: '',
  workYearsCode: '0',
  highestDegreeCode: '4',
  jobStatus: 0,
  selfIntro: '',
  advantage: ''
})

const cityNames = RESUME_CITIES.map((c) => c.name)
const workYearNames = WORK_YEARS_OPTIONS.map((o) => o.name)
const degreeNames = DEGREE_OPTIONS.map((o) => o.name)
const jobStatusNames = JOB_STATUS_OPTIONS.map((o) => o.name)

const cityIndex = computed(() => {
  const i = RESUME_CITIES.findIndex((c) => c.code === form.currentCityCode)
  return i >= 0 ? i : 0
})
const workYearIndex = computed(() => {
  const i = WORK_YEARS_OPTIONS.findIndex((o) => o.code === String(form.workYearsCode))
  return i >= 0 ? i : 0
})
const degreeIndex = computed(() => {
  const i = DEGREE_OPTIONS.findIndex((o) => o.code === String(form.highestDegreeCode))
  return i >= 0 ? i : 3
})
const jobStatusIndex = computed(() => {
  const i = JOB_STATUS_OPTIONS.findIndex((o) => o.value === Number(form.jobStatus))
  return i >= 0 ? i : 0
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function onCityChange(e: any) {
  const idx = Number(e.detail.value)
  form.currentCityCode = RESUME_CITIES[idx]?.code || ''
}
function onWorkYearsChange(e: any) {
  const idx = Number(e.detail.value)
  form.workYearsCode = WORK_YEARS_OPTIONS[idx]?.code || '0'
}
function onDegreeChange(e: any) {
  const idx = Number(e.detail.value)
  form.highestDegreeCode = DEGREE_OPTIONS[idx]?.code || '4'
}
function onJobStatusChange(e: any) {
  const idx = Number(e.detail.value)
  form.jobStatus = JOB_STATUS_OPTIONS[idx]?.value ?? 0
}

async function load() {
  if (!store.token) return
  loading.value = true
  try {
    let me: any = store.me
    if (!me) {
      try {
        me = await store.fetchMe()
      } catch {
        me = null
      }
    }
    const agg = await resumeApi.getMyResume()
    const b = agg?.basic || {}
    avatar.value = b.avatar || me?.avatar || ''
    form.nickname = me?.nickname || b.name || ''
    form.gender = Number(me?.gender ?? b.gender ?? 0)
    const by = me?.birthYear ?? b.birthYear
    form.birthYear = by ? String(by) : ''
    form.currentCityCode = b.currentCityCode || ''
    form.workYearsCode = b.workYearsCode ? String(b.workYearsCode) : '0'
    form.highestDegreeCode = b.highestDegreeCode ? String(b.highestDegreeCode) : '4'
    form.jobStatus = Number(b.jobStatus ?? 0)
    form.selfIntro = b.selfIntro || ''
    form.advantage = b.advantage || ''
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function save() {
  if (saving.value) return
  const nickname = String(form.nickname || '').trim()
  if (!nickname) {
    uni.showToast({ title: '请输入姓名或昵称', icon: 'none' })
    return
  }
  const by = Number(String(form.birthYear || '').trim())
  if (!by || by < 1940 || by > 2015) {
    uni.showToast({ title: '出生年份需在 1940-2015 之间', icon: 'none' })
    return
  }
  if (!form.currentCityCode) {
    uni.showToast({ title: '请选择所在城市', icon: 'none' })
    return
  }
  saving.value = true
  try {
    await authApi.updateMe({ nickname, gender: Number(form.gender), birthYear: by })
    await authApi.updateProfile({
      currentCityCode: form.currentCityCode,
      workYearsCode: String(form.workYearsCode || '0'),
      highestDegreeCode: String(form.highestDegreeCode || '4'),
      jobStatus: Number(form.jobStatus || 0),
      selfIntro: form.selfIntro || '',
      advantage: form.advantage || ''
    })
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
    uni.showToast({ title: '已保存', icon: 'success' })
    setTimeout(() => uni.navigateBack(), 400)
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 160rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.avatar-row { display: flex; align-items: center; padding-bottom: 24rpx; border-bottom: 1rpx solid #edf4f4; }
.avatar { width: 112rpx; height: 112rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 44rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 112rpx; height: 112rpx; }
.avatar-info { margin-left: 24rpx; display: flex; flex-direction: column; }
.avatar-name { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.muted { color: #8fa2a3; }
.small { font-size: 23rpx; margin-top: 8rpx; }
.field { display: flex; align-items: center; padding: 26rpx 0; border-bottom: 1rpx solid #edf4f4; }
.field.col { flex-direction: column; align-items: stretch; }
.field:last-child { border-bottom: none; }
.label { width: 170rpx; font-size: 28rpx; color: #5f7375; flex-shrink: 0; }
.field.col .label { width: auto; margin-bottom: 16rpx; }
.input { flex: 1; height: 72rpx; line-height: 72rpx; padding: 0 20rpx; background: #f2f8f8; border-radius: 12rpx; font-size: 28rpx; }
.chips { display: flex; gap: 16rpx; }
.chip { padding: 10rpx 32rpx; border-radius: 32rpx; background: #f4f4f5; color: #5f7375; font-size: 26rpx; }
.chip.on { background: #0aa59c; color: #fff; font-weight: 600; }
picker { flex: 1; }
.picker { height: 72rpx; line-height: 72rpx; padding: 0 20rpx; background: #f2f8f8; border-radius: 12rpx; font-size: 28rpx; color: #1f2d2f; }
.textarea { width: 100%; min-height: 180rpx; padding: 20rpx; box-sizing: border-box; background: #f2f8f8; border-radius: 12rpx; font-size: 27rpx; line-height: 1.6; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); }
.save-btn { height: 84rpx; line-height: 84rpx; font-size: 30rpx; border-radius: 16rpx; }
</style>
