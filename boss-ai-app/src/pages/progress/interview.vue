<template>
  <view class="page" :class="{ 'has-bar': canAct }">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看面试详情</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>
    <view v-else-if="loading && !detail" class="card tip">加载中...</view>

    <template v-else-if="detail">
      <view class="card">
        <view class="row1">
          <text class="title">{{ detail.jobTitle || '面试邀请' }}</text>
          <text class="status" :style="{ color: ivStatusColor(detail.status) }">{{ detail.statusText || ivStatusText(detail.status) }}</text>
        </view>
        <text class="muted-line">{{ detail.companyName || '' }} · 第 {{ detail.round }} 轮 · {{ detail.interviewTypeText || interviewTypeText(detail.interviewType) }}</text>
        <view class="time-box">
          <text class="time-big">{{ shortTime(detail.startTime) }}</text>
          <text class="muted-line">时长 {{ detail.durationMin }} 分钟 · 编号 {{ detail.interviewNo }}</text>
        </view>
      </view>

      <view class="card">
        <view class="section-title">面试信息</view>
        <view v-if="detail.address" class="kv"><text class="k">面试地址</text><text class="v">{{ detail.address }}</text></view>
        <view v-if="detail.meetingUrl" class="kv"><text class="k">会议链接</text><text class="v link" @click="copyText(detail.meetingUrl)">{{ detail.meetingUrl }}</text></view>
        <view v-if="detail.contactName || detail.contactPhone" class="kv">
          <text class="k">联系人</text>
          <text class="v">{{ detail.contactName || '' }} {{ detail.contactPhone || '' }}</text>
        </view>
        <view v-if="detail.recruiterName" class="kv"><text class="k">招聘者</text><text class="v">{{ detail.recruiterName }}</text></view>
        <view v-if="detail.remark" class="kv"><text class="k">面试备注</text><text class="v">{{ detail.remark }}</text></view>
        <view v-if="detail.applicationStatusText" class="kv"><text class="k">求职进展</text><text class="v">{{ detail.applicationStatusText }}</text></view>
        <view v-if="detail.declineReason" class="kv"><text class="k">拒绝/取消原因</text><text class="v danger">{{ detail.declineReason }}</text></view>
        <view v-if="detail.rescheduleTime" class="kv">
          <text class="k">申请改期</text>
          <text class="v">{{ shortTime(detail.rescheduleTime) }} {{ detail.rescheduleRemark || '' }}</text>
        </view>
      </view>

      <view v-if="detail.address || hasLocation || detail.contactPhone || detail.meetingUrl" class="card ops-card">
        <button v-if="detail.address" class="op-btn" plain @click="copyText(detail.address)">复制地址</button>
        <button v-if="hasLocation" class="op-btn" plain @click="openMap">打开地图</button>
        <button v-if="detail.contactPhone" class="op-btn" plain @click="callContact">拨打联系人</button>
        <button v-if="detail.meetingUrl" class="op-btn" plain @click="copyText(detail.meetingUrl)">复制会议链接</button>
      </view>

      <view v-if="canAct" class="bottom-actions">
        <button v-if="Number(detail.status) === 0" class="btn" type="success" :loading="acting" @click="onAccept">接受邀请</button>
        <button v-if="Number(detail.status) === 0 || Number(detail.status) === 3" class="btn" type="warn" plain :loading="acting" @click="openSheet('decline')">拒绝</button>
        <button v-if="Number(detail.status) === 0 || Number(detail.status) === 1" class="btn" type="primary" plain :loading="acting" @click="openSheet('reschedule')">申请改期</button>
      </view>

      <view v-if="sheet" class="mask" @click="closeSheet">
        <view class="sheet" @click.stop>
          <view class="sheet-head">
            <text class="sheet-title">{{ sheet === 'decline' ? '拒绝面试邀请' : '申请改期' }}</text>
            <text class="sheet-close" @click="closeSheet">×</text>
          </view>
          <view class="sheet-body">
            <template v-if="sheet === 'decline'">
              <textarea v-model="declineReason" class="input area" maxlength="255" placeholder="请填写拒绝原因（选填）" />
              <text class="hint">拒绝后面试状态变为「已拒绝」，招聘者会收到通知。</text>
            </template>
            <template v-else>
              <view class="pick-row">
                <picker mode="date" :value="rsDate" :start="today" @change="onDateChange">
                  <view class="pick">{{ rsDate || '选择日期' }}</view>
                </picker>
                <picker mode="time" :value="rsTime" @change="onTimeChange">
                  <view class="pick">{{ rsTime || '选择时间' }}</view>
                </picker>
              </view>
              <textarea v-model="rsRemark" class="input area" maxlength="255" placeholder="改期说明（选填）" />
              <text class="hint">提交后招聘者会收到改期申请，面试状态变为「改期申请中」。</text>
            </template>
          </view>
          <view class="sheet-foot">
            <button class="btn" plain :disabled="acting" @click="closeSheet">取消</button>
            <button class="btn" :type="sheetBtnType" :loading="acting" @click="submitSheet">{{ sheet === 'decline' ? '确认拒绝' : '提交申请' }}</button>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { applicationApi } from '@/api/application'
import { ivStatusColor, ivStatusText, interviewTypeText, shortTime } from '@/utils/progress'

const store = useUserStore()
const detail = ref<any>(null)
const loading = ref(false)
const acting = ref(false)
const sheet = ref<'' | 'decline' | 'reschedule'>('')
const declineReason = ref('')
const rsDate = ref('')
const rsTime = ref('')
const rsRemark = ref('')
let id = ''

const today = computed(() => dateStr(0))
const canAct = computed(() => {
  const st = Number(detail.value?.status)
  return detail.value && (st === 0 || st === 1 || st === 3)
})
const sheetBtnType = computed(() => (sheet.value === 'decline' ? 'warn' : 'primary'))
const hasLocation = computed(() => {
  const d = detail.value
  return !!d && d.lng != null && d.lat != null && d.lng !== '' && d.lat !== ''
})

function dateStr(offsetDays = 0) {
  const d = new Date(Date.now() + offsetDays * 86400000)
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

async function load() {
  if (!store.token || !id) return
  loading.value = true
  try {
    detail.value = await applicationApi.myInterviewDetail(id)
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

function copyText(text: string) {
  if (!text) return
  uni.setClipboardData({
    data: text,
    success: () => uni.showToast({ title: '已复制', icon: 'none' })
  })
}

function callContact() {
  const phone = detail.value?.contactPhone
  if (!phone) return
  uni.makePhoneCall({ phoneNumber: String(phone) })
}

function openMap() {
  const d = detail.value
  if (!d) return
  uni.openLocation({
    latitude: Number(d.lat),
    longitude: Number(d.lng),
    name: d.companyName || d.jobTitle || '面试地点',
    address: d.address || '',
    scale: 16,
    fail: () => uni.showToast({ title: '打开地图失败', icon: 'none' })
  })
}

function onAccept() {
  if (acting.value) return
  uni.showModal({
    title: '接受面试邀请',
    content: `确认接受 ${shortTime(detail.value?.startTime)} 的面试邀请？`,
    confirmText: '确认接受',
    cancelText: '再想想',
    success: async (res: any) => {
      if (!res.confirm) return
      acting.value = true
      try {
        await applicationApi.acceptInterview(id)
        uni.showToast({ title: '已接受面试邀请', icon: 'success' })
        await load()
      } catch {
        /* 已 toast */
      } finally {
        acting.value = false
      }
    }
  })
}

function openSheet(mode: 'decline' | 'reschedule') {
  if (acting.value) return
  if (mode === 'decline') {
    declineReason.value = ''
  } else {
    rsDate.value = dateStr(1)
    rsTime.value = '10:00'
    rsRemark.value = ''
  }
  sheet.value = mode
}

function closeSheet() {
  if (acting.value) return
  sheet.value = ''
}

function onDateChange(e: any) {
  rsDate.value = String(e?.detail?.value || '')
}

function onTimeChange(e: any) {
  rsTime.value = String(e?.detail?.value || '')
}

async function submitSheet() {
  if (acting.value || !sheet.value) return
  if (sheet.value === 'decline') {
    acting.value = true
    try {
      await applicationApi.declineInterview(id, { reason: declineReason.value.trim() || undefined })
      sheet.value = ''
      uni.showToast({ title: '已拒绝面试邀请', icon: 'none' })
      await load()
    } catch {
      /* 已 toast */
    } finally {
      acting.value = false
    }
    return
  }
  if (!rsDate.value || !rsTime.value) {
    uni.showToast({ title: '请选择期望的日期和时间', icon: 'none' })
    return
  }
  const when = new Date(`${rsDate.value}T${rsTime.value}:00`)
  if (isNaN(when.getTime()) || when.getTime() <= Date.now()) {
    uni.showToast({ title: '改期时间必须晚于当前时间', icon: 'none' })
    return
  }
  acting.value = true
  try {
    await applicationApi.rescheduleInterview(id, {
      rescheduleTime: `${rsDate.value} ${rsTime.value}:00`,
      rescheduleRemark: rsRemark.value.trim() || undefined
    })
    sheet.value = ''
    uni.showToast({ title: '已提交改期申请', icon: 'none' })
    await load()
  } catch {
    /* 已 toast */
  } finally {
    acting.value = false
  }
}

onLoad((q: any) => {
  id = String((q && q.id) || '')
})

onShow(() => {
  load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.page.has-bar { padding-bottom: 180rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-bottom: 20rpx; }
.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.row1 { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 32rpx; font-weight: 700; flex: 1; margin-right: 16rpx; }
.status { font-size: 27rpx; font-weight: 600; flex-shrink: 0; }
.muted-line { display: block; margin-top: 10rpx; color: #8fa2a3; font-size: 24rpx; }
.time-box { margin-top: 22rpx; padding: 22rpx 24rpx; background: #f2f8f8; border-radius: 14rpx; }
.time-big { font-size: 38rpx; font-weight: 700; color: #1f2d2f; display: block; }
.section-title { font-size: 29rpx; font-weight: 600; margin-bottom: 8rpx; }
.kv { display: flex; justify-content: space-between; align-items: flex-start; padding: 18rpx 0; border-bottom: 1rpx solid #f2f8f8; font-size: 26rpx; }
.kv:last-child { border-bottom: none; }
.k { color: #8fa2a3; flex-shrink: 0; margin-right: 20rpx; }
.v { color: #1f2d2f; text-align: right; word-break: break-all; }
.v.link { color: #0aa59c; }
.v.danger { color: #f56c6c; }
.ops-card { display: flex; flex-wrap: wrap; gap: 16rpx; }
.op-btn { flex: 1 1 44%; margin: 0 !important; font-size: 25rpx; line-height: 68rpx; height: 68rpx; padding: 0 8rpx; }
.bottom-actions { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx calc(20rpx + env(safe-area-inset-bottom)); display: flex; gap: 16rpx; box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05); }
.bottom-actions .btn { flex: 1; margin: 0; font-size: 27rpx; padding: 0 8rpx; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); z-index: 99; display: flex; align-items: flex-end; }
.sheet { width: 100%; background: #fff; border-radius: 28rpx 28rpx 0 0; max-height: 82vh; display: flex; flex-direction: column; padding-bottom: env(safe-area-inset-bottom); }
.sheet-head { display: flex; justify-content: space-between; align-items: center; padding: 28rpx 32rpx; border-bottom: 1rpx solid #edf4f4; }
.sheet-title { font-size: 32rpx; font-weight: 600; }
.sheet-close { font-size: 44rpx; color: #8fa2a3; line-height: 1; padding: 0 8rpx; }
.sheet-body { padding: 24rpx 32rpx 8rpx; }
.input { background: #f2f8f8; border-radius: 12rpx; padding: 20rpx 22rpx; font-size: 27rpx; width: 100%; box-sizing: border-box; }
.area { height: 160rpx; }
.hint { display: block; margin-top: 14rpx; font-size: 22rpx; color: #8fa2a3; line-height: 1.6; }
.pick-row { display: flex; gap: 16rpx; margin-bottom: 18rpx; }
.pick-row picker { flex: 1; }
.pick { background: #f2f8f8; border-radius: 12rpx; padding: 20rpx 0; text-align: center; font-size: 27rpx; color: #1f2d2f; }
.sheet-foot { display: flex; gap: 16rpx; padding: 20rpx 32rpx 24rpx; }
.sheet-foot .btn { flex: 1; margin: 0; font-size: 28rpx; }
</style>
