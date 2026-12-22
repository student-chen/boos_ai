<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后提交举报</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else-if="submitted">
      <view class="card success">
        <view class="success-badge">✓</view>
        <text class="success-title">举报已提交</text>
        <text class="muted small mt8">我们会对举报内容进行核实处理，感谢你的监督</text>
        <view class="info-box">
          <view class="info-row"><text class="muted">举报编号</text><text class="mono">{{ result.reportNo }}</text></view>
          <view class="info-row"><text class="muted">处理状态</text><text>{{ result.statusText || '待处理' }}</text></view>
          <view class="info-row"><text class="muted">提交时间</text><text>{{ result.createdAt || '—' }}</text></view>
        </view>
        <button type="primary" class="mt" @click="goBack">返回</button>
      </view>
    </template>

    <template v-else>
      <view v-if="invalid" class="card tip">
        <text class="tip-title">举报参数有误</text>
        <text class="muted small mt8">请从职位、企业或聊天页面重新进入举报</text>
        <button size="mini" class="mt" @click="goBack">返回</button>
      </view>

      <template v-else>
        <view class="card target-card">
          <text class="target-type">{{ targetTypeText }}</text>
          <text class="target-title">{{ title || `#${targetId}` }}</text>
        </view>

        <view class="card">
          <view class="sec-title">举报原因 <text class="req">*</text></view>
          <view class="reason-list">
            <view v-for="r in REPORT_REASONS" :key="r.code" :class="['reason-item', reasonCode === r.code ? 'active' : '']" @click="reasonCode = r.code">
              <view :class="['radio', reasonCode === r.code ? 'checked' : '']"><view v-if="reasonCode === r.code" class="radio-dot"></view></view>
              <text class="reason-label">{{ r.label }}</text>
            </view>
          </view>
        </view>

        <view class="card">
          <view class="sec-title">补充描述</view>
          <textarea v-model="description" class="textarea" maxlength="1000" placeholder="请详细描述问题，便于我们更快核实（选填，最多 1000 字）" />
          <text class="counter">{{ description.length }}/1000</text>

          <view class="sec-title mt">证据图片（选填，最多 6 张）</view>
          <view class="img-grid">
            <view v-for="(img, idx) in evidence" :key="img" class="img-item">
              <image :src="img" class="img" mode="aspectFill" @click="preview(idx)" />
              <text class="img-del" @click="removeImage(idx)">×</text>
            </view>
            <view v-if="evidence.length < 6" class="img-add" @click="pickImages">
              <text class="img-add-plus">＋</text>
              <text class="img-add-text">{{ uploading ? '上传中...' : '添加图片' }}</text>
            </view>
          </view>
          <text class="hint">支持 jpg / png / webp，单张不超过 10MB</text>
        </view>

        <view class="submit-bar">
          <button type="primary" :loading="submitting" :disabled="submitting || uploading" @click="submit">提交举报</button>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { userApi } from '@/api/user'
import { fileApi } from '@/api/file'
import { uploadFile } from '@/utils/upload'
import { REPORT_REASONS, TARGET_TYPE_TEXT } from '@/utils/content'

const store = useUserStore()
const targetType = ref(0)
const targetId = ref('')
const title = ref('')
const reasonCode = ref('')
const description = ref('')
const evidence = ref<string[]>([])
const uploading = ref(false)
const submitting = ref(false)
const submitted = ref(false)
const result = ref<any>({})

const invalid = computed(() => {
  if (targetType.value < 1 || targetType.value > 5) return true
  if (!targetId.value || !/^[0-9A-Za-z_-]{1,40}$/.test(targetId.value)) return true
  return false
})
const targetTypeText = computed(() => TARGET_TYPE_TEXT[targetType.value] || '举报对象')

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goBack() {
  const pages = getCurrentPages()
  if (pages && pages.length > 1) {
    uni.navigateBack()
  } else {
    uni.switchTab({ url: '/pages/index/index' })
  }
}

function preview(idx: number) {
  uni.previewImage({ urls: evidence.value, current: evidence.value[idx] })
}
function removeImage(idx: number) {
  evidence.value.splice(idx, 1)
}

function pickImages() {
  if (uploading.value) return
  const remain = 6 - evidence.value.length
  if (remain <= 0) {
    uni.showToast({ title: '最多上传 6 张图片', icon: 'none' })
    return
  }
  uni.chooseImage({
    count: remain,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: async (res: any) => {
      const paths: string[] = res?.tempFilePaths || []
      const files: any[] = res?.tempFiles || []
      if (!paths.length) return
      uploading.value = true
      uni.showLoading({ title: '上传中...' })
      let shown = false
      try {
        for (let i = 0; i < paths.length; i++) {
          if (evidence.value.length >= 6) break
          const rawPath = String(paths[i] || '')
          if (!rawPath) continue
          const file = files[i] || {}
          const base = String(file.name || rawPath.split('?')[0].split('/').pop() || '')
          const ext = base.indexOf('.') >= 0 ? (base.split('.').pop() || '').toLowerCase() : 'jpg'
          if (['jpg', 'jpeg', 'png', 'webp'].indexOf(ext) < 0) {
            uni.showToast({ title: '仅支持 jpg / png / webp 图片', icon: 'none' })
            continue
          }
          const size = Number(file.size) || 0
          if (size > 10 * 1024 * 1024) {
            uni.showToast({ title: '单张图片需在 10MB 以内', icon: 'none' })
            continue
          }
          const up = await uploadFile(rawPath, 'feedback')
          let url = up.url || ''
          if (!url && up.fileId != null) {
            const info = await fileApi.fileUrl(up.fileId)
            url = (info && info.url) || ''
          }
          if (!url) {
            uni.showToast({ title: '图片上传失败，未获取到访问地址', icon: 'none' })
            continue
          }
          evidence.value.push(url)
        }
        shown = true
      } catch {
        /* 已 toast */
      } finally {
        if (!shown) uni.hideLoading()
        uploading.value = false
      }
    }
  })
}

async function submit() {
  if (submitting.value) return
  if (!reasonCode.value) {
    uni.showToast({ title: '请选择举报原因', icon: 'none' })
    return
  }
  const desc = description.value.trim()
  if (desc.length > 1000) {
    uni.showToast({ title: '补充描述最多 1000 字', icon: 'none' })
    return
  }
  submitting.value = true
  try {
    const res = await userApi.submitReport({
      targetType: targetType.value,
      targetId: targetId.value,
      reasonCode: reasonCode.value,
      description: desc || undefined,
      evidence: evidence.value.length ? [...evidence.value] : undefined
    })
    result.value = res || {}
    submitted.value = true
    uni.showToast({ title: '举报已提交', icon: 'success' })
  } catch {
    /* 已 toast */
  } finally {
    submitting.value = false
  }
}

onLoad((options: any) => {
  targetType.value = Number(options?.targetType) || 0
  targetId.value = String(options?.targetId || '')
  let t = String(options?.title || '')
  try {
    t = decodeURIComponent(t)
  } catch {
    /* keep raw */
  }
  title.value = t
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 140rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 26rpx; }
.mt8 { margin-top: 10rpx; }
.muted { color: #8fa2a3; font-size: 25rpx; }
.small { font-size: 24rpx; }
.target-card { margin-top: 0; display: flex; flex-direction: column; }
.target-type { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; align-self: flex-start; }
.target-title { margin-top: 14rpx; font-size: 30rpx; font-weight: 600; color: #1f2d2f; word-break: break-all; }
.sec-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.req { color: #f56c6c; }
.reason-list { margin-top: 8rpx; }
.reason-item { display: flex; align-items: center; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; }
.reason-item:last-child { border-bottom: none; }
.radio { width: 36rpx; height: 36rpx; border-radius: 50%; border: 2rpx solid #dcdfe6; display: flex; align-items: center; justify-content: center; box-sizing: border-box; flex-shrink: 0; }
.radio.checked { border-color: #0aa59c; }
.radio-dot { width: 20rpx; height: 20rpx; border-radius: 50%; background: #0aa59c; }
.reason-label { margin-left: 18rpx; font-size: 28rpx; color: #1f2d2f; }
.reason-item.active .reason-label { color: #0aa59c; font-weight: 600; }
.textarea { margin-top: 16rpx; width: 100%; height: 200rpx; box-sizing: border-box; background: #f2f8f8; border-radius: 12rpx; padding: 20rpx 22rpx; font-size: 27rpx; }
.counter { display: block; text-align: right; font-size: 22rpx; color: #a9b8b9; margin-top: 8rpx; }
.img-grid { margin-top: 16rpx; display: flex; flex-wrap: wrap; gap: 16rpx; }
.img-item { position: relative; width: 150rpx; height: 150rpx; border-radius: 12rpx; overflow: hidden; }
.img { width: 150rpx; height: 150rpx; }
.img-del { position: absolute; top: 0; right: 0; width: 40rpx; height: 40rpx; line-height: 36rpx; text-align: center; background: rgba(0, 0, 0, 0.55); color: #fff; font-size: 30rpx; border-bottom-left-radius: 12rpx; }
.img-add { width: 150rpx; height: 150rpx; border-radius: 12rpx; border: 2rpx dashed #dcdfe6; display: flex; flex-direction: column; align-items: center; justify-content: center; background: #f3f9f9; }
.img-add-plus { font-size: 44rpx; color: #8fa2a3; line-height: 1; }
.img-add-text { margin-top: 8rpx; font-size: 22rpx; color: #8fa2a3; }
.hint { display: block; margin-top: 12rpx; font-size: 22rpx; color: #8fa2a3; }
.submit-bar { position: fixed; left: 0; right: 0; bottom: 0; padding: 20rpx 24rpx calc(20rpx + env(safe-area-inset-bottom)); background: #fff; box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05); }
.success { display: flex; flex-direction: column; align-items: center; padding: 56rpx 32rpx; margin-top: 8rpx; }
.success-badge { width: 110rpx; height: 110rpx; border-radius: 50%; background: #f0f9eb; color: #67c23a; font-size: 56rpx; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.success-title { margin-top: 22rpx; font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.info-box { margin-top: 32rpx; width: 100%; border-top: 1rpx solid #edf4f4; padding-top: 12rpx; }
.info-row { display: flex; justify-content: space-between; align-items: center; padding: 16rpx 0; font-size: 27rpx; color: #1f2d2f; }
.mono { font-family: monospace; font-size: 26rpx; }
</style>
