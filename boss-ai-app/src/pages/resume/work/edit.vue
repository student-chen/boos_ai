<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后编辑工作经历</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="loading" class="card tip">加载中...</view>

      <template v-else>
        <view class="card">
          <view class="field">
            <text class="label">公司名称</text>
            <input v-model="form.companyName" class="input" maxlength="128" placeholder="请输入公司名称" />
          </view>
          <view class="field">
            <text class="label">职位名称</text>
            <input v-model="form.positionTitle" class="input" maxlength="100" placeholder="请输入职位名称" />
          </view>
          <view class="field">
            <text class="label">部门</text>
            <input v-model="form.department" class="input" maxlength="100" placeholder="请输入所属部门（选填）" />
          </view>
          <view class="field">
            <text class="label">入职时间</text>
            <picker mode="date" fields="month" :value="form.startYm || '2020-07'" @change="onStartChange">
              <view class="picker" :class="{ placeholder: !form.startYm }">{{ form.startYm || '请选择入职年月' }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="label">至今在职</text>
            <switch :checked="!!form.isCurrent" color="#0aa59c" style="transform: scale(0.85);" @change="onCurrentChange" />
          </view>
          <view v-if="!form.isCurrent" class="field">
            <text class="label">离职时间</text>
            <picker mode="date" fields="month" :value="form.endYm || form.startYm || '2023-06'" @change="onEndChange">
              <view class="picker" :class="{ placeholder: !form.endYm }">{{ form.endYm || '请选择离职年月（可留空）' }}</view>
            </picker>
            <text v-if="form.endYm" class="clear-btn" @click="form.endYm = ''">清空</text>
          </view>
          <view class="field col">
            <text class="label">工作描述</text>
            <textarea v-model="form.description" class="textarea" maxlength="5000" placeholder="工作职责、项目成果与业绩，最多 5000 字" />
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
import { reactive, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'

const store = useUserStore()
const editId = ref('')
const loading = ref(false)
const saving = ref(false)
const loadedOnce = ref(false)
const form = reactive<any>({
  companyName: '',
  positionTitle: '',
  department: '',
  startYm: '',
  endYm: '',
  isCurrent: false,
  description: ''
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function onStartChange(e: any) {
  form.startYm = String(e.detail.value || '').slice(0, 7)
}
function onEndChange(e: any) {
  form.endYm = String(e.detail.value || '').slice(0, 7)
}
function onCurrentChange(e: any) {
  form.isCurrent = !!e.detail.value
  if (form.isCurrent) form.endYm = ''
}

async function load() {
  if (!store.token || loadedOnce.value) return
  loading.value = true
  try {
    if (editId.value) {
      const agg = await resumeApi.getMyResume()
      const row = (agg?.works || []).find((x: any) => String(x.id) === editId.value)
      if (!row) {
        uni.showToast({ title: '工作经历不存在', icon: 'none' })
        setTimeout(() => uni.navigateBack(), 400)
        return
      }
      form.companyName = row.companyName || ''
      form.positionTitle = row.positionTitle || ''
      form.department = row.department || ''
      form.startYm = row.startYm || ''
      form.endYm = row.endYm || ''
      form.isCurrent = Number(row.isCurrent) === 1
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
  const companyName = String(form.companyName || '').trim()
  const positionTitle = String(form.positionTitle || '').trim()
  if (!companyName) {
    uni.showToast({ title: '请输入公司名称', icon: 'none' })
    return
  }
  if (!positionTitle) {
    uni.showToast({ title: '请输入职位名称', icon: 'none' })
    return
  }
  if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(String(form.startYm || ''))) {
    uni.showToast({ title: '请选择入职时间', icon: 'none' })
    return
  }
  if (!form.isCurrent && form.endYm && !/^\d{4}-(0[1-9]|1[0-2])$/.test(String(form.endYm))) {
    uni.showToast({ title: '离职时间格式应为 YYYY-MM', icon: 'none' })
    return
  }
  saving.value = true
  try {
    const payload = {
      companyName,
      positionTitle,
      department: String(form.department || '').trim(),
      startYm: form.startYm,
      endYm: form.isCurrent ? null : form.endYm || null,
      isCurrent: form.isCurrent ? 1 : 0,
      description: form.description || ''
    }
    if (editId.value) await resumeApi.updateWork(editId.value, payload)
    else await resumeApi.addWork(payload)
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
    title: '删除工作经历',
    content: '确定删除这条工作经历？',
    confirmText: '删除',
    confirmColor: '#f56c6c',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await resumeApi.deleteWork(editId.value)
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
.textarea { width: 100%; min-height: 220rpx; padding: 20rpx; box-sizing: border-box; background: #f2f8f8; border-radius: 12rpx; font-size: 27rpx; line-height: 1.6; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; display: flex; gap: 20rpx; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); }
.save-btn { flex: 1; height: 84rpx; line-height: 84rpx; font-size: 30rpx; border-radius: 16rpx; }
.del-btn { width: 180rpx; height: 84rpx; line-height: 84rpx; font-size: 28rpx; border-radius: 16rpx; background: #fef0f0; color: #f56c6c; border: none; }
</style>
