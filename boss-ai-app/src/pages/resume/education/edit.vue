<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后编辑教育经历</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="loading" class="card tip">加载中...</view>

      <template v-else>
        <view class="card">
          <view class="field">
            <text class="label">学校名称</text>
            <input v-model="form.school" class="input" maxlength="128" placeholder="请输入学校名称" />
          </view>
          <view class="field">
            <text class="label">专业</text>
            <input v-model="form.major" class="input" maxlength="100" placeholder="请输入专业名称" />
          </view>
          <view class="field">
            <text class="label">学历</text>
            <picker mode="selector" :range="degreeNames" :value="degreeIndex" @change="onDegreeChange">
              <view class="picker">{{ degreeNames[degreeIndex] }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="label">入学时间</text>
            <picker mode="date" fields="month" :value="form.startYm || '2016-09'" @change="onStartChange">
              <view class="picker" :class="{ placeholder: !form.startYm }">{{ form.startYm || '请选择入学年月' }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="label">毕业时间</text>
            <picker mode="date" fields="month" :value="form.endYm || form.startYm || '2020-06'" @change="onEndChange">
              <view class="picker" :class="{ placeholder: !form.endYm }">{{ form.endYm || '请选择毕业年月（可留空）' }}</view>
            </picker>
            <text v-if="form.endYm" class="clear-btn" @click="form.endYm = ''">清空</text>
          </view>
          <view class="field col">
            <text class="label">在校经历</text>
            <textarea v-model="form.description" class="textarea" maxlength="1000" placeholder="奖学金、社团、竞赛等在校经历，最多 1000 字" />
          </view>
        </view>

        <view class="save-bar">
          <button v-if="editId" size="mini" class="del-btn" @click="remove">删除</button>
          <button type="primary" class="save-btn" :disabled="saving" @click="save">{{ saving ? '保存中...' : '保存' }}</button>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'
import { DEGREE_OPTIONS } from '@/utils/resume'

const store = useUserStore()
const editId = ref('')
const loading = ref(false)
const saving = ref(false)
const loadedOnce = ref(false)
const form = reactive<any>({
  school: '',
  major: '',
  degreeCode: '4',
  startYm: '',
  endYm: '',
  description: ''
})

const degreeNames = DEGREE_OPTIONS.map((o) => o.name)
const degreeIndex = computed(() => {
  const i = DEGREE_OPTIONS.findIndex((o) => o.code === String(form.degreeCode))
  return i >= 0 ? i : 3
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function onDegreeChange(e: any) {
  form.degreeCode = DEGREE_OPTIONS[Number(e.detail.value)]?.code || '4'
}
function onStartChange(e: any) {
  form.startYm = String(e.detail.value || '').slice(0, 7)
}
function onEndChange(e: any) {
  form.endYm = String(e.detail.value || '').slice(0, 7)
}

async function load() {
  if (!store.token || loadedOnce.value) return
  loading.value = true
  try {
    if (editId.value) {
      const agg = await resumeApi.getMyResume()
      const row = (agg?.educations || []).find((x: any) => String(x.id) === editId.value)
      if (!row) {
        uni.showToast({ title: '教育经历不存在', icon: 'none' })
        setTimeout(() => uni.navigateBack(), 400)
        return
      }
      form.school = row.school || ''
      form.major = row.major || ''
      form.degreeCode = String(row.degreeCode || '4')
      form.startYm = row.startYm || ''
      form.endYm = row.endYm || ''
      form.description = row.description || ''
    }
    loadedOnce.value = true
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function save() {
  if (saving.value) return
  const school = String(form.school || '').trim()
  if (!school) {
    uni.showToast({ title: '请输入学校名称', icon: 'none' })
    return
  }
  if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(String(form.startYm || ''))) {
    uni.showToast({ title: '请选择入学时间', icon: 'none' })
    return
  }
  if (form.endYm && !/^\d{4}-(0[1-9]|1[0-2])$/.test(String(form.endYm))) {
    uni.showToast({ title: '毕业时间格式应为 YYYY-MM', icon: 'none' })
    return
  }
  saving.value = true
  try {
    const payload = {
      school,
      major: String(form.major || '').trim(),
      degreeCode: String(form.degreeCode || '4'),
      startYm: form.startYm,
      endYm: form.endYm || null,
      description: form.description || ''
    }
    if (editId.value) await resumeApi.updateEducation(editId.value, payload)
    else await resumeApi.addEducation(payload)
    uni.showToast({ title: '已保存', icon: 'success' })
    setTimeout(() => uni.navigateBack(), 400)
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

function remove() {
  uni.showModal({
    title: '删除教育经历',
    content: '确定删除这条教育经历？',
    confirmText: '删除',
    confirmColor: '#f56c6c',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await resumeApi.deleteEducation(editId.value)
        uni.showToast({ title: '已删除', icon: 'success' })
        setTimeout(() => uni.navigateBack(), 400)
      } catch {
        /* 已 toast */
      }
    }
  })
}

onLoad((q) => {
  editId.value = q && q.id ? String(q.id) : ''
})
onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 170rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.field { display: flex; align-items: center; padding: 26rpx 0; border-bottom: 1rpx solid #edf4f4; }
.field.col { flex-direction: column; align-items: stretch; }
.field:last-child { border-bottom: none; }
.label { width: 160rpx; font-size: 28rpx; color: #5f7375; flex-shrink: 0; }
.field.col .label { width: auto; margin-bottom: 16rpx; }
.input { flex: 1; height: 72rpx; line-height: 72rpx; padding: 0 20rpx; background: #f2f8f8; border-radius: 12rpx; font-size: 28rpx; }
picker { flex: 1; }
.picker { height: 72rpx; line-height: 72rpx; padding: 0 20rpx; background: #f2f8f8; border-radius: 12rpx; font-size: 28rpx; color: #1f2d2f; }
.picker.placeholder { color: #a8abb2; }
.clear-btn { margin-left: 16rpx; font-size: 25rpx; color: #8fa2a3; flex-shrink: 0; }
.textarea { width: 100%; min-height: 200rpx; padding: 20rpx; box-sizing: border-box; background: #f2f8f8; border-radius: 12rpx; font-size: 27rpx; line-height: 1.6; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; display: flex; gap: 20rpx; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); }
.save-btn { flex: 1; height: 84rpx; line-height: 84rpx; font-size: 30rpx; border-radius: 16rpx; }
.del-btn { width: 180rpx; height: 84rpx; line-height: 84rpx; font-size: 28rpx; border-radius: 16rpx; background: #fef0f0; color: #f56c6c; border: none; }
</style>
