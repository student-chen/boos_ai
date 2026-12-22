<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后提交意见反馈</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="card">
        <view class="sec-title">提交反馈</view>
        <textarea v-model="form.content" class="textarea" maxlength="1000" placeholder="请描述你遇到的问题或建议（1-1000 字）" />
        <text class="counter">{{ form.content.length }}/1000</text>

        <view class="img-grid">
          <view v-for="(img, idx) in form.images" :key="img" class="img-item">
            <image :src="img" class="img" mode="aspectFill" @click="preview(idx)" />
            <text class="img-del" @click="removeImage(idx)">×</text>
          </view>
          <view v-if="form.images.length < 6" class="img-add" @click="pickImages">
            <text class="img-add-plus">＋</text>
            <text class="img-add-text">{{ uploading ? '上传中...' : '添加图片' }}</text>
          </view>
        </view>
        <text class="hint">最多上传 6 张图片，支持 jpg / png / webp，单张不超过 10MB</text>

        <input v-model="form.contact" class="input" maxlength="100" placeholder="联系方式（选填，手机号或邮箱）" />
        <button type="primary" class="mt" :loading="submitting" :disabled="submitting || uploading" @click="submit">提交反馈</button>
      </view>

      <view class="list-head">
        <text class="sec-title">我的反馈</text>
        <text class="muted small">共 {{ total }} 条</text>
      </view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!list.length" class="card tip">
        <text class="tip-title">暂无反馈记录</text>
        <text class="muted small mt8">提交反馈后可在此查看处理进度与回复</text>
      </view>

      <view v-for="f in list" :key="f.id" class="fb-card">
        <view class="fb-head">
          <text class="fb-status" :class="statusClass(f.status)">{{ f.statusText || statusText(f.status) }}</text>
          <text class="muted small">{{ shortTime(f.createdAt) }}</text>
        </view>
        <text class="fb-content">{{ f.content }}</text>
        <view v-if="f.images && f.images.length" class="fb-imgs">
          <image v-for="(img, i) in f.images" :key="i" :src="img" class="fb-img" mode="aspectFill" @click="previewList(f.images, i)" />
        </view>
        <text v-if="f.contact" class="muted small fb-contact">联系方式：{{ f.contact }}</text>
        <view v-if="f.reply" class="reply-box">
          <text class="reply-title">官方回复</text>
          <text class="reply-text">{{ f.reply }}</text>
          <text v-if="f.repliedAt" class="muted small">{{ shortTime(f.repliedAt) }}</text>
        </view>
      </view>

      <view v-if="list.length && hasMore" class="more-wrap">
        <button size="mini" :loading="loadingMore" :disabled="loadingMore" @click="loadMore">加载更多</button>
      </view>
      <view v-else-if="list.length" class="more-end">没有更多了</view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { userApi } from '@/api/user'
import { fileApi } from '@/api/file'
import { uploadFile } from '@/utils/upload'
import { shortTime } from '@/utils/resume'

const store = useUserStore()
const submitting = ref(false)
const uploading = ref(false)
const loading = ref(false)
const loadingMore = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const hasMore = ref(false)
const form = reactive<{ content: string; contact: string; images: string[] }>({ content: '', contact: '', images: [] })

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function statusText(s: any) {
  switch (Number(s)) {
    case 0: return '待处理'
    case 1: return '处理中'
    case 2: return '已处理'
    case 3: return '已关闭'
    default: return '已提交'
  }
}
function statusClass(s: any) {
  switch (Number(s)) {
    case 2: return 'ok'
    case 3: return 'closed'
    default: return ''
  }
}

function preview(idx: number) {
  previewList(form.images, idx)
}
function previewList(urls: string[], idx: number) {
  uni.previewImage({ urls, current: urls[idx] })
}

function removeImage(idx: number) {
  form.images.splice(idx, 1)
}

function pickImages() {
  if (uploading.value) return
  const remain = 6 - form.images.length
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
          if (form.images.length >= 6) break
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
          form.images.push(url)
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
  const content = String(form.content || '').trim()
  if (!content) {
    uni.showToast({ title: '请输入反馈内容', icon: 'none' })
    return
  }
  if (content.length > 1000) {
    uni.showToast({ title: '反馈内容最多 1000 字', icon: 'none' })
    return
  }
  submitting.value = true
  try {
    await userApi.submitFeedback({
      content,
      images: form.images.length ? [...form.images] : undefined,
      contact: String(form.contact || '').trim() || undefined
    })
    form.content = ''
    form.contact = ''
    form.images = []
    uni.showToast({ title: '反馈已提交', icon: 'success' })
    await load(true)
  } catch {
    /* 已 toast */
  } finally {
    submitting.value = false
  }
}

async function load(reset = false) {
  if (!store.token) return
  if (reset) {
    pageNum.value = 1
    hasMore.value = false
  }
  loading.value = true
  try {
    const res = await userApi.myFeedback({ pageNum: pageNum.value, pageSize })
    const rows = res?.list || []
    list.value = pageNum.value === 1 ? rows : list.value.concat(rows)
    total.value = Number(res?.total) || 0
    hasMore.value = typeof res?.hasMore === 'boolean' ? res.hasMore : list.value.length < total.value
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  if (loadingMore.value || !hasMore.value) return
  loadingMore.value = true
  try {
    pageNum.value += 1
    const res = await userApi.myFeedback({ pageNum: pageNum.value, pageSize })
    const rows = res?.list || []
    list.value = list.value.concat(rows)
    total.value = Number(res?.total) || total.value
    hasMore.value = typeof res?.hasMore === 'boolean' ? res.hasMore : list.value.length < total.value
  } catch {
    pageNum.value = Math.max(1, pageNum.value - 1)
  } finally {
    loadingMore.value = false
  }
}

onShow(() => {
  if (store.token) load(true)
})

onPullDownRefresh(async () => {
  await load(true)
  uni.stopPullDownRefresh()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 56rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 24rpx; }
.mt8 { margin-top: 10rpx; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.textarea { margin-top: 18rpx; width: 100%; height: 220rpx; box-sizing: border-box; background: #f2f8f8; border-radius: 12rpx; padding: 20rpx 22rpx; font-size: 27rpx; }
.counter { display: block; text-align: right; font-size: 22rpx; color: #a9b8b9; margin-top: 8rpx; }
.img-grid { margin-top: 18rpx; display: flex; flex-wrap: wrap; gap: 16rpx; }
.img-item { position: relative; width: 150rpx; height: 150rpx; border-radius: 12rpx; overflow: hidden; }
.img { width: 150rpx; height: 150rpx; }
.img-del { position: absolute; top: 0; right: 0; width: 40rpx; height: 40rpx; line-height: 36rpx; text-align: center; background: rgba(0, 0, 0, 0.55); color: #fff; font-size: 30rpx; border-bottom-left-radius: 12rpx; }
.img-add { width: 150rpx; height: 150rpx; border-radius: 12rpx; border: 2rpx dashed #dcdfe6; display: flex; flex-direction: column; align-items: center; justify-content: center; background: #f3f9f9; }
.img-add-plus { font-size: 44rpx; color: #8fa2a3; line-height: 1; }
.img-add-text { margin-top: 8rpx; font-size: 22rpx; color: #8fa2a3; }
.hint { display: block; margin-top: 12rpx; font-size: 22rpx; color: #8fa2a3; }
.input { margin-top: 20rpx; background: #f2f8f8; border-radius: 12rpx; padding: 20rpx 22rpx; font-size: 27rpx; }
.list-head { margin-top: 32rpx; display: flex; justify-content: space-between; align-items: baseline; }
.fb-card { background: #fff; border-radius: 16rpx; padding: 26rpx 28rpx; margin-top: 18rpx; }
.fb-head { display: flex; justify-content: space-between; align-items: center; }
.fb-status { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 8rpx; background: #e8f8f7; color: #0aa59c; }
.fb-status.ok { background: #f0f9eb; color: #67c23a; }
.fb-status.closed { background: #f4f4f5; color: #8fa2a3; }
.fb-content { display: block; margin-top: 16rpx; font-size: 27rpx; color: #1f2d2f; line-height: 1.6; white-space: pre-wrap; }
.fb-imgs { margin-top: 14rpx; display: flex; flex-wrap: wrap; gap: 12rpx; }
.fb-img { width: 130rpx; height: 130rpx; border-radius: 10rpx; }
.fb-contact { display: block; margin-top: 12rpx; }
.reply-box { margin-top: 18rpx; background: #f2f8f8; border-radius: 12rpx; padding: 18rpx 20rpx; display: flex; flex-direction: column; }
.reply-title { font-size: 24rpx; font-weight: 600; color: #0aa59c; }
.reply-text { margin: 10rpx 0; font-size: 25rpx; color: #1f2d2f; line-height: 1.6; white-space: pre-wrap; }
.more-wrap { margin-top: 28rpx; display: flex; justify-content: center; }
.more-end { margin-top: 28rpx; text-align: center; font-size: 23rpx; color: #a9b8b9; }
</style>
