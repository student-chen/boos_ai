<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理附件简历</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="top-bar">
        <text class="top-title">附件简历（{{ list.length }}/5）</text>
        <view class="upload-btn" :class="{ disabled: uploading || list.length >= 5 }" @click="pickFile">{{ uploading ? '上传中...' : '＋ 上传附件' }}</view>
      </view>

      <view class="notice">
        <text class="notice-text">支持 pdf / doc / docx，单个不超过 20MB，最多 5 个。附件上传至平台文件服务保存，招聘者获得授权后可在线预览或下载。</text>
      </view>

      <view v-if="loading && !data" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">暂无附件简历</text>
        <text class="muted small mt8">上传附件简历，方便招聘者快速了解你</text>
        <button type="primary" size="mini" class="mt" @click="pickFile">上传附件</button>
      </view>

      <view v-for="a in list" :key="a.id" class="item-card">
        <view class="ic-head">
          <text class="ic-title">{{ a.fileName }}</text>
          <text v-if="Number(a.isDefault) === 1" class="default-tag">默认</text>
        </view>
        <view class="ic-meta">
          <text class="tag">{{ String(a.fileType || '').toUpperCase() }}</text>
          <text class="tag" :class="{ ok: Number(a.parseStatus) === 1 }">{{ Number(a.parseStatus) === 1 ? '已解析' : '解析中' }}</text>
          <text class="muted">{{ attachmentSizeText(a.fileSize) }} · {{ shortTime(a.createdAt) }}</text>
        </view>
        <view class="ic-actions">
          <text v-if="Number(a.isDefault) !== 1" class="act primary" @click="setDefault(a)">设为默认</text>
          <text class="act primary" @click="reparse(a)">重新解析</text>
          <text class="act danger" @click="remove(a)">删除</text>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'
import { attachmentSizeText, shortTime } from '@/utils/resume'
import { uploadFile } from '@/utils/upload'

const store = useUserStore()
const loading = ref(false)
const uploading = ref(false)
const data = ref<any>(null)
const list = computed<any[]>(() => data.value?.attachments || [])

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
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

function pickFile() {
  if (uploading.value) return
  if (list.value.length >= 5) {
    uni.showToast({ title: '最多上传 5 个附件简历', icon: 'none' })
    return
  }
  const anyUni = uni as any
  const choose = anyUni.chooseFile || anyUni.chooseMessageFile
  if (typeof choose !== 'function') {
    uni.showToast({ title: '当前端不支持文件选择，请在 H5 或 App 端上传', icon: 'none' })
    return
  }
  choose({
    count: 1,
    extension: ['pdf', 'doc', 'docx'],
    success: async (res: any) => {
      const f = res?.tempFiles?.[0]
      if (!f) return
      const rawPath = String(f.path || f.tempFilePath || '')
      const name = String(f.name || rawPath.split('/').pop() || 'resume.pdf')
      const size = Number(f.size) || 0
      const ext = (name.split('.').pop() || '').toLowerCase()
      if (['pdf', 'doc', 'docx'].indexOf(ext) < 0) {
        uni.showToast({ title: '仅支持 pdf/doc/docx 格式的简历附件', icon: 'none' })
        return
      }
      if (size <= 0 || size > 20 * 1024 * 1024) {
        uni.showToast({ title: '附件大小需在 20MB 以内', icon: 'none' })
        return
      }
      uploading.value = true
      try {
        const up = await uploadFile(rawPath, 'resume_attachment')
        await resumeApi.addAttachment({
          fileId: up.fileId,
          fileName: up.fileName || name,
          objectKey: up.objectKey,
          fileType: up.fileType || ext,
          fileSize: Number(up.size) || size
        })
        uni.showToast({ title: '附件已上传', icon: 'success' })
        await load()
      } catch {
        /* 已 toast */
      } finally {
        uploading.value = false
      }
    },
    fail: () => {
      /* 用户取消 */
    }
  })
}

async function setDefault(a: any) {
  try {
    await resumeApi.defaultAttachment(String(a.id))
    uni.showToast({ title: '已设为默认附件', icon: 'success' })
    await load()
  } catch {
    /* 已 toast */
  }
}

async function reparse(a: any) {
  try {
    await resumeApi.reparseAttachment(String(a.id))
    uni.showToast({ title: '已重新解析', icon: 'success' })
    await load()
  } catch {
    /* 已 toast */
  }
}

function remove(a: any) {
  uni.showModal({
    title: '删除附件简历',
    content: `确定删除「${a.fileName}」？`,
    confirmText: '删除',
    confirmColor: '#f56c6c',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await resumeApi.deleteAttachment(String(a.id))
        uni.showToast({ title: '已删除', icon: 'success' })
        await load()
      } catch {
        /* 已 toast */
      }
    }
  })
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 24rpx; }
.mt { margin-top: 28rpx; }
.mt8 { margin-top: 10rpx; }
.top-bar { display: flex; justify-content: space-between; align-items: center; }
.top-title { font-size: 32rpx; font-weight: 700; }
.upload-btn { font-size: 26rpx; color: #0aa59c; padding: 10rpx 22rpx; background: #e8f8f7; border-radius: 32rpx; font-weight: 600; }
.upload-btn.disabled { color: #a9b8b9; background: #f4f4f5; }
.notice { margin-top: 20rpx; background: #fdf6ec; border-radius: 12rpx; padding: 18rpx 22rpx; }
.notice-text { font-size: 23rpx; color: #b88230; line-height: 1.6; }
.item-card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.ic-head { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.ic-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; flex: 1; word-break: break-all; }
.default-tag { font-size: 22rpx; color: #67c23a; background: #f0f9eb; padding: 4rpx 14rpx; border-radius: 8rpx; flex-shrink: 0; }
.ic-meta { margin-top: 14rpx; display: flex; gap: 14rpx; align-items: center; flex-wrap: wrap; }
.tag { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.tag.ok { color: #67c23a; background: #f0f9eb; }
.ic-actions { margin-top: 20rpx; padding-top: 18rpx; border-top: 1rpx solid #edf4f4; display: flex; justify-content: flex-end; }
.act { margin-left: 36rpx; font-size: 26rpx; }
.act.primary { color: #0aa59c; font-weight: 600; }
.act.danger { color: #f56c6c; }
</style>
