<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后安排面试</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="loading" class="card tip">加载中...</view>

    <template v-else>
      <view v-if="locked" class="card tip">
        <text class="tip-title">该面试当前状态不可修改</text>
        <button type="primary" size="mini" class="mt" @click="goBack">返回</button>
      </view>

      <template v-else>
        <view v-if="editingId" class="notice-card">
          <text class="notice-text">修改面试安排后，面试状态将重置为待确认，候选人会收到通知</text>
        </view>

        <view class="card summary-card">
          <view class="sum-row">
            <text class="sum-label">候选人</text>
            <text class="sum-value">{{ candidateText || '—' }}</text>
          </view>
          <view class="sum-row">
            <text class="sum-label">应聘职位</text>
            <text class="sum-value">{{ jobText || '—' }}</text>
          </view>
          <view v-if="appStatusTextText" class="sum-row">
            <text class="sum-label">求职进展</text>
            <text class="sum-value">{{ appStatusTextText }}</text>
          </view>
        </view>

        <view class="card form-card">
          <view class="f-row">
            <text class="f-label">面试轮次</text>
            <picker mode="selector" :range="roundLabels" :value="roundIdx" @change="onRoundChange">
              <view class="f-picker">
                <text class="f-value">第 {{ form.round }} 轮</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label required">面试形式</text>
            <picker mode="selector" :range="typeLabels" :value="typeIdx" @change="onTypeChange">
              <view class="f-picker">
                <text class="f-value">{{ typeLabels[typeIdx] }}</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label required">面试日期</text>
            <picker mode="date" :value="form.date" :start="minDate" @change="onDateChange">
              <view class="f-picker">
                <text :class="form.date ? 'f-value' : 'placeholder'">{{ form.date || '请选择日期' }}</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label required">开始时间</text>
            <picker mode="time" :value="form.time" @change="onTimeChange">
              <view class="f-picker">
                <text :class="form.time ? 'f-value' : 'placeholder'">{{ form.time || '请选择时间' }}</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label">面试时长</text>
            <picker mode="selector" :range="durationLabels" :value="durationIdx" @change="onDurationChange">
              <view class="f-picker">
                <text class="f-value">{{ form.durationMin }} 分钟</text>
                <text class="arrow">›</text>
              </view>
            </picker>
          </view>

          <view class="f-row">
            <text class="f-label">{{ form.interviewType === 1 ? '面试地址' : '面试地址（选填）' }}</text>
            <input v-model="form.address" class="f-input" maxlength="255" :placeholder="form.interviewType === 1 ? '请填写现场面试地址' : '选填'" />
          </view>

          <view class="f-row">
            <text class="f-label">{{ form.interviewType === 2 ? '会议链接' : '会议链接（选填）' }}</text>
            <input v-model="form.meetingUrl" class="f-input" maxlength="500" :placeholder="form.interviewType === 2 ? 'https://...' : '选填'" />
          </view>

          <view class="f-row">
            <text class="f-label required">联系人</text>
            <input v-model="form.contactName" class="f-input" maxlength="64" placeholder="面试联系人姓名" />
          </view>

          <view class="f-row">
            <text class="f-label required">联系电话</text>
            <input v-model="form.contactPhone" class="f-input" type="number" maxlength="20" placeholder="联系人手机号" />
          </view>

          <view class="f-block">
            <text class="f-label">备注</text>
            <textarea v-model="form.remark" class="f-textarea" maxlength="500" placeholder="给候选人的面试说明（选填）" />
          </view>
        </view>

        <view class="save-bar">
          <button size="mini" class="save-btn ghost" :disabled="saving" @click="goBack">取消</button>
          <button type="primary" size="mini" class="save-btn" :disabled="saving" @click="submit">{{ saving ? '提交中...' : editingId ? '保存修改' : '发送面试邀请' }}</button>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { recruiterApplicationApi } from '@/api/application'
import { appStatusText } from '@/utils/progress'
import { DURATION_OPTIONS, IV_TYPE_OPTIONS, ROUND_OPTIONS } from '@/utils/recruiter'

const store = useUserStore()

const editingId = ref('')
const applicationId = ref('')
const loading = ref(false)
const saving = ref(false)
const locked = ref(false)
const started = ref(false)

const candidateText = ref('')
const jobText = ref('')
const appStatusTextText = ref('')
const minDate = ref('')

const form = reactive<any>({
  round: 1,
  interviewType: 2,
  date: '',
  time: '',
  durationMin: 60,
  address: '',
  meetingUrl: '',
  contactName: '',
  contactPhone: '',
  remark: ''
})

function pad(n: number) {
  return n < 10 ? '0' + n : String(n)
}
function fmtDate(d: Date) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

const roundLabels = ROUND_OPTIONS.map((n) => `第 ${n} 轮`)
const roundIdx = computed(() => Math.max(0, ROUND_OPTIONS.indexOf(Number(form.round))))
const typeLabels = IV_TYPE_OPTIONS.map((o) => o.label)
const typeIdx = computed(() => Math.max(0, IV_TYPE_OPTIONS.findIndex((o) => o.value === Number(form.interviewType))))
const durationLabels = DURATION_OPTIONS.map((n) => n + ' 分钟')
const durationIdx = computed(() => Math.max(0, DURATION_OPTIONS.indexOf(Number(form.durationMin))))

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goBack() {
  uni.navigateBack()
}

function onRoundChange(e: any) {
  form.round = ROUND_OPTIONS[Number(e.detail.value)] || 1
}
function onTypeChange(e: any) {
  const o = IV_TYPE_OPTIONS[Number(e.detail.value)]
  if (o) form.interviewType = o.value
}
function onDateChange(e: any) {
  form.date = String(e.detail.value || '')
}
function onTimeChange(e: any) {
  form.time = String(e.detail.value || '')
}
function onDurationChange(e: any) {
  form.durationMin = DURATION_OPTIONS[Number(e.detail.value)] || 60
}

function parseStart(): Date | null {
  if (!form.date || !form.time) return null
  const s = `${form.date} ${form.time}:00`.replace(/-/g, '/')
  const d = new Date(s)
  if (isNaN(d.getTime())) return null
  return d
}

function validate(): string {
  if (!form.date) return '请选择面试日期'
  if (!form.time) return '请选择开始时间'
  const st = parseStart()
  if (!st) return '面试时间格式不正确'
  if (st.getTime() <= Date.now()) return '面试时间必须晚于当前时间'
  if (Number(form.durationMin) < 15 || Number(form.durationMin) > 480) return '面试时长应在15-480分钟之间'
  if (!String(form.contactName || '').trim()) return '请填写面试联系人'
  const phone = String(form.contactPhone || '').trim()
  if (!phone) return '请填写联系电话'
  if (!/^1[3-9]\d{9}$/.test(phone)) return '请填写正确的手机号'
  return ''
}

async function submit() {
  if (saving.value) return
  const err = validate()
  if (err) {
    uni.showToast({ title: err, icon: 'none' })
    return
  }
  const payload: any = {
    round: Number(form.round) || 1,
    interviewType: Number(form.interviewType) || 1,
    startTime: `${form.date} ${form.time}:00`,
    durationMin: Number(form.durationMin) || 60,
    address: String(form.address || '').trim(),
    meetingUrl: String(form.meetingUrl || '').trim(),
    contactName: String(form.contactName || '').trim(),
    contactPhone: String(form.contactPhone || '').trim(),
    remark: String(form.remark || '').trim()
  }
  saving.value = true
  try {
    if (editingId.value) {
      await recruiterApplicationApi.updateInterview(editingId.value, payload)
      uni.showToast({ title: '面试已更新', icon: 'success' })
    } else {
      payload.applicationId = applicationId.value
      await recruiterApplicationApi.createInterview(payload)
      uni.showToast({ title: '面试邀请已发出', icon: 'success' })
    }
    setTimeout(() => uni.navigateBack(), 500)
  } catch {
    /* toast 已提示 */
  } finally {
    saving.value = false
  }
}

async function init(mode: 'create' | 'edit', id: string) {
  loading.value = true
  const now = new Date()
  minDate.value = fmtDate(now)
  try {
    if (!store.me) {
      try { await store.fetchMe() } catch { /* ignore */ }
    }
    if (mode === 'edit') {
      editingId.value = id
      uni.setNavigationBarTitle({ title: '修改面试安排' })
      const d = await recruiterApplicationApi.interviewDetail(id)
      candidateText.value = d?.candidate?.nickname || d?.candidate?.name || ''
      jobText.value = d?.jobTitle || ''
      appStatusTextText.value = d?.applicationStatusText || (d?.applicationStatus != null ? appStatusText(d.applicationStatus) : '')
      if (![0, 1, 3].includes(Number(d?.status))) {
        locked.value = true
        return
      }
      form.round = Number(d?.round) || 1
      form.interviewType = Number(d?.interviewType) || 1
      const st = d?.startTime ? String(d.startTime) : ''
      if (st) {
        const sp = st.replace('T', ' ').split(' ')
        form.date = sp[0] || ''
        form.time = sp[1] ? sp[1].slice(0, 5) : ''
      } else {
        const tm = new Date(now.getTime() + 24 * 3600 * 1000)
        form.date = fmtDate(tm)
        form.time = '10:00'
      }
      form.durationMin = Number(d?.durationMin) || 60
      form.address = d?.address || ''
      form.meetingUrl = d?.meetingUrl || ''
      form.contactName = d?.contactName || ''
      form.contactPhone = d?.contactPhone || ''
      form.remark = d?.remark || ''
    } else {
      applicationId.value = id
      uni.setNavigationBarTitle({ title: '发起面试' })
      const d = await recruiterApplicationApi.detail(id)
      candidateText.value = d?.candidate?.name || d?.candidate?.nickname || ''
      jobText.value = d?.job?.title || ''
      appStatusTextText.value = d?.statusText || (d?.status != null ? appStatusText(d.status) : '')
      const existing = (d?.interviews || []).length
      form.round = Math.min(10, existing + 1)
      form.interviewType = 2
      const tm = new Date(now.getTime() + 24 * 3600 * 1000)
      form.date = fmtDate(tm)
      form.time = '10:00'
      form.durationMin = 60
      form.contactName = store.me?.recruiter?.realName || store.me?.nickname || ''
      form.contactPhone = ''
      form.remark = ''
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
  if (query && query.id) init('edit', String(query.id))
  else init('create', query && query.applicationId ? String(query.applicationId) : '')
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 170rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 16rpx 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.mt { margin-top: 28rpx; }
.notice-card { margin-top: 20rpx; background: #fdf6ec; color: #e6a23c; border-radius: 14rpx; padding: 18rpx 24rpx; }
.notice-text { font-size: 24rpx; line-height: 1.5; }
.summary-card { padding: 10rpx 28rpx; }
.sum-row { display: flex; justify-content: space-between; align-items: center; gap: 20rpx; padding: 16rpx 0; border-bottom: 1rpx solid #edf4f4; }
.sum-row:last-child { border-bottom: none; }
.sum-label { font-size: 26rpx; color: #8fa2a3; flex-shrink: 0; }
.sum-value { font-size: 27rpx; color: #1f2d2f; text-align: right; }
.form-card { padding-bottom: 10rpx; }
.f-row { display: flex; align-items: center; justify-content: space-between; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; gap: 20rpx; }
.f-label { font-size: 27rpx; color: #1f2d2f; flex-shrink: 0; }
.f-label.required::before { content: '*'; color: #f56c6c; margin-right: 6rpx; }
.f-input { flex: 1; text-align: right; font-size: 27rpx; color: #1f2d2f; min-height: 44rpx; }
.f-picker { display: flex; align-items: center; justify-content: flex-end; min-height: 44rpx; }
.f-value { font-size: 27rpx; color: #1f2d2f; text-align: right; }
.placeholder { font-size: 27rpx; color: #a9b8b9; }
.arrow { color: #a9b8b9; font-size: 28rpx; margin-left: 10rpx; }
.f-block { padding: 22rpx 0; display: flex; flex-direction: column; gap: 14rpx; }
.f-textarea { width: 100%; box-sizing: border-box; min-height: 160rpx; font-size: 26rpx; color: #1f2d2f; line-height: 1.6; background: #f3f9f9; border-radius: 12rpx; padding: 18rpx; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); display: flex; gap: 20rpx; }
.save-btn { flex: 1; height: 84rpx; line-height: 84rpx; font-size: 29rpx; border-radius: 16rpx; margin: 0; }
.save-btn.ghost { background: #f2f8f8; color: #5f7375; }
</style>
