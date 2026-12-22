<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看面试详情</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="loading && !data" class="card tip">加载中...</view>

    <template v-else-if="data">
      <view class="card hero">
        <view class="hero-head">
          <text class="hero-title">{{ data.jobTitle || '面试安排' }}</text>
          <text class="hero-status" :style="{ color: ivStatusColor(data.status) }">{{ data.statusText || ivStatusText(data.status) }}</text>
        </view>
        <view class="hero-meta">
          <text class="tag">{{ data.interviewTypeText || interviewTypeText(data.interviewType) }}</text>
          <text class="tag">第 {{ data.round }} 轮</text>
          <text class="muted small">{{ data.companyName || '' }}</text>
        </view>
        <view class="time-box">
          <text class="time-text">{{ shortTime(data.startTime) }}</text>
          <text class="muted small">{{ data.durationMin }} 分钟 · {{ data.interviewNo }}</text>
        </view>
        <view v-if="data.address" class="info-row">
          <text class="info-label">面试地址</text>
          <text class="info-value">{{ data.address }}</text>
          <text class="copy-btn" @click="copyText(data.address)">复制</text>
        </view>
        <view v-if="data.meetingUrl" class="info-row">
          <text class="info-label">会议链接</text>
          <text class="info-value">{{ data.meetingUrl }}</text>
          <text class="copy-btn" @click="copyText(data.meetingUrl)">复制</text>
        </view>
        <view class="info-row">
          <text class="info-label">联系人</text>
          <text class="info-value">{{ data.contactName || '-' }} {{ data.contactPhone || '' }}</text>
          <text v-if="data.contactPhone" class="copy-btn" @click="callPhone(data.contactPhone)">拨打</text>
        </view>
        <view v-if="data.remark" class="info-row">
          <text class="info-label">备注</text>
          <text class="info-value">{{ data.remark }}</text>
        </view>
        <view v-if="data.declineReason" class="warn-box">
          <text class="warn-text">取消/拒绝原因：{{ data.declineReason }}</text>
        </view>
        <view v-if="data.rescheduleTime" class="warn-box">
          <text class="warn-text">候选人申请改期至：{{ shortTime(data.rescheduleTime) }}{{ data.rescheduleRemark ? '（' + data.rescheduleRemark + '）' : '' }}</text>
        </view>
      </view>

      <view class="card">
        <view class="sec-head">
          <text class="sec-title">候选人</text>
          <text class="link" @click="goCandidate">查看投递详情 ›</text>
        </view>
        <view class="cand-row">
          <view class="avatar">
            <image v-if="data.candidate?.avatar" :src="data.candidate.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ (data.candidate?.nickname || '候')[0] }}</text>
          </view>
          <view class="cand-main">
            <text class="cand-name">{{ data.candidate?.nickname || '候选人' }}</text>
            <text class="muted small">联系电话：{{ data.candidate?.phone || '暂无' }}</text>
          </view>
          <text class="app-status">{{ data.applicationStatusText || appStatusText(data.applicationStatus) }}</text>
        </view>
      </view>

      <view class="card">
        <text class="sec-title">面试反馈</text>
        <view v-if="!(data.feedbacks || []).length" class="empty">暂无面试反馈</view>
        <view v-for="f in data.feedbacks || []" :key="f.id" class="fb-item">
          <view class="fb-head">
            <text class="fb-who">{{ f.interviewerName || '面试官' }} · {{ f.resultText || fbResultText(f.result) }}</text>
            <text class="muted small">{{ shortTime(f.createdAt) }}</text>
          </view>
          <view v-if="f.rating" class="stars">
            <text v-for="n in 5" :key="n" class="star" :class="{ on: n <= Number(f.rating) }">★</text>
            <text class="muted small">{{ f.rating }} 分</text>
          </view>
          <text v-if="f.comment" class="fb-comment">{{ f.comment }}</text>
        </view>
      </view>

      <view class="save-bar">
        <button v-if="canEdit" size="mini" class="bar-btn ghost" @click="goEdit">改期</button>
        <button v-if="Number(data.status) === 1" size="mini" class="bar-btn ghost" @click="onComplete">完成</button>
        <button v-if="canCancel" size="mini" class="bar-btn ghost" @click="openCancel">取消</button>
        <button v-if="canFeedback" type="primary" size="mini" class="bar-btn" @click="openFeedback">提交反馈</button>
      </view>

      <view v-if="cancelVisible" class="mask" @click="cancelVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">取消面试</text>
          <text class="muted small">取消后求职进展将回到沟通中，候选人会收到通知</text>
          <input v-model="cancelReason" class="sheet-input" maxlength="255" placeholder="取消原因（选填）" />
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn" :disabled="cancelling" @click="cancelVisible = false">再想想</button>
            <button size="mini" type="warn" class="sheet-btn" :disabled="cancelling" @click="doCancel">{{ cancelling ? '取消中...' : '确认取消' }}</button>
          </view>
        </view>
      </view>

      <view v-if="fbVisible" class="mask" @click="fbVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">填写面试反馈</text>
          <view class="fb-results">
            <text
              v-for="o in FB_RESULT_OPTIONS"
              :key="o.value"
              class="fb-res"
              :class="{ on: fb.result === o.value, pass: o.value === 1, hold: o.value === 2, fail: o.value === 3 }"
              @click="fb.result = o.value"
            >{{ o.label }}</text>
          </view>
          <view class="rating-row">
            <text class="muted small">评分</text>
            <view class="stars">
              <text v-for="n in 5" :key="n" class="star big" :class="{ on: n <= fb.rating }" @click="fb.rating = n">★</text>
            </view>
            <text class="muted small">{{ fb.rating }} 分</text>
          </view>
          <textarea v-model="fb.comment" class="sheet-textarea" maxlength="1000" placeholder="面试评语（选填）" />
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn" :disabled="fbSaving" @click="fbVisible = false">取消</button>
            <button type="primary" size="mini" class="sheet-btn" :disabled="fbSaving" @click="doFeedback">{{ fbSaving ? '提交中...' : '提交反馈' }}</button>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { recruiterApplicationApi } from '@/api/application'
import { appStatusText, ivStatusColor, ivStatusText, interviewTypeText, shortTime } from '@/utils/progress'
import { FB_RESULT_OPTIONS, fbResultText } from '@/utils/recruiter'

const store = useUserStore()

const ivId = ref('')
const data = ref<any>(null)
const loading = ref(false)
const autoFeedback = ref(false)
const fbAutoOpened = ref(false)

const cancelVisible = ref(false)
const cancelReason = ref('')
const cancelling = ref(false)

const fbVisible = ref(false)
const fbSaving = ref(false)
const fb = reactive<any>({ result: 1, rating: 5, comment: '' })

const canEdit = computed(() => data.value && [0, 1, 3].includes(Number(data.value.status)))
const canCancel = computed(() => data.value && ![4, 5].includes(Number(data.value.status)))
const myFeedback = computed(() => {
  const rid = store.me?.recruiter?.id
  if (rid == null) return null
  return (data.value?.feedbacks || []).find((f: any) => String(f.interviewerId) === String(rid)) || null
})
const canFeedback = computed(() => data.value && Number(data.value.status) !== 4 && !myFeedback.value)

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function noop() {}
function goEdit() {
  uni.navigateTo({ url: `/pages/recruiter/interviews/edit?id=${ivId.value}` })
}
function goCandidate() {
  const aid = data.value?.applicationId
  if (!aid) return
  uni.navigateTo({ url: `/pages/recruiter/candidates/detail?id=${aid}` })
}
function copyText(text: string) {
  uni.setClipboardData({
    data: text,
    success: () => uni.showToast({ title: '已复制', icon: 'none' })
  })
}
function callPhone(phone: string) {
  uni.makePhoneCall({ phoneNumber: phone })
}

function openCancel() {
  cancelReason.value = ''
  cancelVisible.value = true
}

async function doCancel() {
  if (cancelling.value) return
  cancelling.value = true
  try {
    await recruiterApplicationApi.cancelInterview(ivId.value, { reason: cancelReason.value.trim() || undefined })
    cancelVisible.value = false
    uni.showToast({ title: '面试已取消', icon: 'success' })
    await load()
  } catch {
    /* toast 已提示 */
  } finally {
    cancelling.value = false
  }
}

function onComplete() {
  uni.showModal({
    title: '完成面试',
    content: '确认将该面试标记为已完成？',
    confirmText: '确认完成',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await recruiterApplicationApi.completeInterview(ivId.value)
        uni.showToast({ title: '已标记完成', icon: 'success' })
        await load()
      } catch {
        /* toast 已提示 */
      }
    }
  })
}

function openFeedback() {
  fb.result = 1
  fb.rating = 5
  fb.comment = ''
  fbVisible.value = true
}

async function doFeedback() {
  if (fbSaving.value) return
  if (![1, 2, 3].includes(Number(fb.result))) {
    uni.showToast({ title: '请选择面试结果', icon: 'none' })
    return
  }
  fbSaving.value = true
  try {
    await recruiterApplicationApi.interviewFeedback(ivId.value, {
      result: Number(fb.result),
      rating: Number(fb.rating) || 5,
      comment: String(fb.comment || '').trim()
    })
    fbVisible.value = false
    uni.showToast({ title: '反馈已提交', icon: 'success' })
    await load()
  } catch {
    /* toast 已提示 */
  } finally {
    fbSaving.value = false
  }
}

async function load() {
  if (!store.token || !ivId.value) return
  loading.value = true
  try {
    if (!store.me) {
      try { await store.fetchMe() } catch { /* ignore */ }
    }
    const d = await recruiterApplicationApi.interviewDetail(ivId.value)
    data.value = d
    if (autoFeedback.value && !fbAutoOpened.value && d && Number(d.status) !== 4) {
      const rid = store.me?.recruiter?.id
      const mine = rid != null && (d.feedbacks || []).some((f: any) => String(f.interviewerId) === String(rid))
      if (!mine) {
        fbAutoOpened.value = true
        openFeedback()
      }
    }
  } catch {
    /* toast 已提示 */
  } finally {
    loading.value = false
  }
}

onLoad((query: any) => {
  ivId.value = query && query.id ? String(query.id) : ''
  autoFeedback.value = !!(query && String(query.fb) === '1')
})

onShow(() => {
  if (!store.token) return
  load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 180rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.mt { margin-top: 28rpx; }
.hero-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 14rpx; }
.hero-title { font-size: 32rpx; font-weight: 700; color: #1f2d2f; flex: 1; }
.hero-status { font-size: 25rpx; font-weight: 600; flex-shrink: 0; }
.hero-meta { margin-top: 14rpx; display: flex; align-items: center; gap: 10rpx; flex-wrap: wrap; }
.tag { font-size: 22rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.time-box { margin-top: 18rpx; background: #f0f8f8; border-radius: 12rpx; padding: 18rpx 20rpx; display: flex; flex-direction: column; gap: 6rpx; }
.time-text { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.info-row { margin-top: 16rpx; display: flex; align-items: flex-start; gap: 14rpx; }
.info-label { font-size: 25rpx; color: #8fa2a3; width: 110rpx; flex-shrink: 0; }
.info-value { font-size: 26rpx; color: #1f2d2f; flex: 1; line-height: 1.5; word-break: break-all; }
.copy-btn { font-size: 23rpx; color: #0aa59c; flex-shrink: 0; padding: 2rpx 10rpx; }
.warn-box { margin-top: 16rpx; background: #fdf6ec; border-radius: 10rpx; padding: 14rpx 18rpx; }
.warn-text { font-size: 24rpx; color: #e6a23c; line-height: 1.5; }
.sec-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14rpx; }
.sec-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.link { font-size: 24rpx; color: #0aa59c; }
.cand-row { display: flex; align-items: center; gap: 16rpx; }
.avatar { width: 80rpx; height: 80rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 32rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 80rpx; height: 80rpx; }
.cand-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.cand-name { font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.app-status { font-size: 24rpx; color: #0aa59c; flex-shrink: 0; }
.empty { font-size: 25rpx; color: #a8abb2; padding: 8rpx 0; }
.fb-item { padding: 18rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.fb-item:last-child { border-bottom: none; }
.fb-head { display: flex; justify-content: space-between; align-items: center; gap: 12rpx; }
.fb-who { font-size: 27rpx; font-weight: 600; color: #1f2d2f; }
.stars { margin-top: 8rpx; display: flex; align-items: center; gap: 4rpx; }
.star { font-size: 26rpx; color: #dcdfe6; }
.star.big { font-size: 42rpx; padding: 0 6rpx; }
.star.on { color: #f7ba2a; }
.fb-comment { display: block; margin-top: 8rpx; font-size: 26rpx; color: #5f7375; line-height: 1.6; white-space: pre-wrap; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); display: flex; gap: 14rpx; }
.bar-btn { flex: 1; height: 80rpx; line-height: 80rpx; font-size: 27rpx; border-radius: 14rpx; margin: 0; }
.bar-btn.ghost { background: #f2f8f8; color: #5f7375; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; display: flex; flex-direction: column; gap: 20rpx; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.sheet-input { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 16rpx 20rpx; font-size: 27rpx; height: 76rpx; }
.sheet-textarea { width: 100%; box-sizing: border-box; border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 16rpx 20rpx; font-size: 27rpx; min-height: 160rpx; }
.sheet-foot { display: flex; justify-content: flex-end; gap: 16rpx; }
.sheet-btn { margin: 0; }
.fb-results { display: flex; gap: 16rpx; }
.fb-res { flex: 1; text-align: center; font-size: 27rpx; color: #5f7375; background: #f2f8f8; padding: 16rpx 0; border-radius: 12rpx; }
.fb-res.pass.on { background: #f0f9eb; color: #67c23a; font-weight: 600; }
.fb-res.hold.on { background: #fdf6ec; color: #e6a23c; font-weight: 600; }
.fb-res.fail.on { background: #fef0f0; color: #f56c6c; font-weight: 600; }
.rating-row { display: flex; align-items: center; gap: 12rpx; }
</style>
