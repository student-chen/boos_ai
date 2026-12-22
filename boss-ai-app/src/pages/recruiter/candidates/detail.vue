<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看候选人详情</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="loading && !data" class="card tip">加载中...</view>

    <template v-else-if="data">
      <view class="card hero">
        <view class="hero-head">
          <view class="avatar">
            <image v-if="candidate.avatar" :src="candidate.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ (candidate.name || candidate.nickname || '候')[0] }}</text>
          </view>
          <view class="hero-main">
            <view class="name-row">
              <text class="name">{{ candidate.name || candidate.nickname || '候选人' }}</text>
              <text class="status-tag" :style="{ color: appStatusColor(data.status) }">{{ data.statusText || appStatusText(data.status) }}</text>
            </view>
            <text class="muted small">{{ metaText }}</text>
            <text v-if="candidate.phone" class="muted small mt6">联系电话：{{ candidate.phone }}</text>
          </view>
        </view>
        <view class="job-box">
          <text class="job-title">{{ data.job?.title || '目标职位' }}</text>
          <text class="muted small">{{ data.job?.salaryText || '' }}{{ data.job?.cityName ? ' · ' + data.job.cityName : '' }}</text>
        </view>
        <view v-if="data.greeting" class="greeting">
          <text class="greeting-label">打招呼语</text>
          <text class="greeting-text">{{ data.greeting }}</text>
        </view>
        <text v-if="candidate.advantage || candidate.selfIntro" class="para">{{ candidate.advantage || candidate.selfIntro }}</text>
      </view>

      <template v-if="resumeData">
        <view class="card">
          <text class="sec-title">求职意向</text>
          <view v-if="!(resumeData.intentions || []).length" class="empty">未填写求职意向</view>
          <view v-for="it in resumeData.intentions || []" :key="it.id" class="intent-row">
            <text class="intent-title">{{ it.cityName || cityLabel(it.cityCode) }} · {{ it.categoryName || it.categoryId }}</text>
            <text class="muted small">{{ it.salaryText || '面议' }} · {{ it.jobTypeText || jobTypeText(it.jobType) }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">工作经历</text>
          <view v-if="!(resumeData.works || []).length" class="empty">暂无工作经历</view>
          <view v-for="w in resumeData.works || []" :key="w.id" class="exp-item">
            <view class="exp-head">
              <text class="exp-title">{{ w.companyName }}</text>
              <text class="exp-time">{{ w.startYm }} ~ {{ Number(w.isCurrent) === 1 ? '至今' : w.endYm || '' }}</text>
            </view>
            <text class="exp-sub">{{ w.positionTitle }}<text v-if="w.department"> · {{ w.department }}</text></text>
            <text v-if="w.description" class="para">{{ w.description }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">项目经历</text>
          <view v-if="!(resumeData.projects || []).length" class="empty">暂无项目经历</view>
          <view v-for="p in resumeData.projects || []" :key="p.id" class="exp-item">
            <view class="exp-head">
              <text class="exp-title">{{ p.projectName }}</text>
              <text class="exp-time">{{ p.startYm }} ~ {{ p.endYm || '至今' }}</text>
            </view>
            <text v-if="p.roleName" class="exp-sub">{{ p.roleName }}</text>
            <text v-if="p.description" class="para">{{ p.description }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">教育经历</text>
          <view v-if="!(resumeData.educations || []).length" class="empty">暂无教育经历</view>
          <view v-for="e in resumeData.educations || []" :key="e.id" class="exp-item">
            <view class="exp-head">
              <text class="exp-title">{{ e.school }}</text>
              <text class="exp-time">{{ e.startYm }} ~ {{ e.endYm || '至今' }}</text>
            </view>
            <text class="exp-sub">{{ e.degreeText || e.degreeCode }}<text v-if="e.major"> · {{ e.major }}</text></text>
            <text v-if="e.description" class="para">{{ e.description }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">技能标签</text>
          <view v-if="!(resumeData.skills || []).length" class="empty">暂无技能标签</view>
          <view v-else class="skill-chips">
            <text v-for="s in resumeData.skills || []" :key="s.id" class="skill-chip">{{ s.skillName }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">附件简历</text>
          <view v-if="!(resumeData.attachments || []).length" class="empty">暂无附件简历</view>
          <view v-for="a in resumeData.attachments || []" :key="a.id" class="att-row">
            <text class="att-name">{{ a.fileName }}</text>
            <text v-if="Number(a.isDefault) === 1" class="default-tag">默认</text>
          </view>
        </view>
      </template>

      <view class="card">
        <text class="sec-title">面试记录</text>
        <view v-if="!(data.interviews || []).length" class="empty">尚未发起面试</view>
        <view v-for="iv in data.interviews || []" :key="iv.id" class="iv-row" @click="openInterview(iv)">
          <view class="iv-main">
            <text class="iv-title">第 {{ iv.round }} 轮 · {{ iv.interviewTypeText || interviewTypeText(iv.interviewType) }}</text>
            <text class="muted small">{{ shortTime(iv.startTime) }} · {{ iv.durationMin }} 分钟</text>
          </view>
          <text class="iv-status">{{ iv.statusText || ivStatusText(iv.status) }}</text>
          <text class="arrow">›</text>
        </view>
      </view>

      <view class="card">
        <text class="sec-title">状态时间线</text>
        <view v-if="!(data.timeline || []).length" class="empty">暂无记录</view>
        <view v-for="(t, i) in data.timeline || []" :key="i" class="tl-row">
          <view class="tl-dot" />
          <view class="tl-main">
            <view class="tl-head">
              <text class="tl-status">{{ t.statusText || appStatusText(t.status) }}</text>
              <text class="muted small">{{ shortTime(t.createdAt) }}</text>
            </view>
            <text class="muted small">{{ t.operatorRoleText || '' }}{{ t.remark ? ' · ' + t.remark : '' }}</text>
          </view>
        </view>
      </view>

      <view class="save-bar">
        <button size="mini" class="bar-btn ghost" :disabled="chatting" @click="startChat">沟通</button>
        <button size="mini" class="bar-btn ghost" @click="goInterview">发起面试</button>
        <button type="primary" size="mini" class="bar-btn" :disabled="!statusOptions.length" @click="openStatusSheet">状态变更</button>
      </view>

      <view v-if="sheetVisible" class="mask" @click="sheetVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">变更求职进展</text>
          <text class="muted small">当前状态：{{ data.statusText || appStatusText(data.status) }}</text>
          <view class="sheet-actions">
            <text
              v-for="op in statusOptions"
              :key="op.to"
              class="sheet-act"
              :class="{ warn: op.to === 5 || op.to === 6, ok: op.to === 4, disabled: updating }"
              @click="doUpdateStatus(op.to)"
            >{{ op.label }}</text>
          </view>
          <input v-model="remark" class="sheet-input" maxlength="200" placeholder="备注（选填）" />
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn" @click="sheetVisible = false">取消</button>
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
import { recruiterApplicationApi } from '@/api/application'
import { imApi } from '@/api/im'
import { appStatusColor, appStatusText, ivStatusText, interviewTypeText, shortTime } from '@/utils/progress'
import { appStatusActions } from '@/utils/recruiter'
import { cityLabel } from '@/utils/resume'

const store = useUserStore()

const appId = ref('')
const data = ref<any>(null)
const loading = ref(false)
const chatting = ref(false)
const sheetVisible = ref(false)
const remark = ref('')
const updating = ref(false)

const candidate = computed(() => data.value?.candidate || {})
const resumeData = computed(() => data.value?.resume || null)
const statusOptions = computed(() => (data.value ? appStatusActions(data.value.status, data.value.status) : []))
const metaText = computed(() => {
  const c = candidate.value
  return [
    c.gender === 1 ? '男' : c.gender === 2 ? '女' : '',
    c.age ? `${c.age}岁` : '',
    c.workYearsText || '',
    c.degreeText || '',
    c.cityName || ''
  ].filter(Boolean).join(' · ')
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function noop() {}
function openInterview(iv: any) {
  uni.navigateTo({ url: `/pages/recruiter/interviews/detail?id=${iv.id}` })
}
function goInterview() {
  uni.navigateTo({ url: `/pages/recruiter/interviews/edit?applicationId=${appId.value}` })
}

async function load() {
  if (!store.token || !appId.value) return
  loading.value = true
  try {
    const d = await recruiterApplicationApi.detail(appId.value)
    data.value = d
    if (d && Number(d.status) === 0) {
      try {
        await recruiterApplicationApi.markViewed(appId.value)
        const d2 = await recruiterApplicationApi.detail(appId.value)
        data.value = d2
      } catch {
        /* ignore */
      }
    }
  } catch {
    /* toast 已提示 */
  } finally {
    loading.value = false
  }
}

async function startChat() {
  if (chatting.value || !data.value) return
  const jobId = data.value.job?.id
  const userId = candidate.value.userId || data.value.userId
  if (!jobId || !userId) {
    uni.showToast({ title: '缺少职位或候选人信息', icon: 'none' })
    return
  }
  chatting.value = true
  try {
    const r = await imApi.createConversation({ jobId: String(jobId), userId: String(userId) })
    const cid = String((r && r.convId) || (r && r.conversation && r.conversation.convId) || '')
    if (!cid) {
      uni.showToast({ title: '创建会话失败', icon: 'none' })
      return
    }
    uni.navigateTo({ url: `/pages/im/chat?convId=${cid}&role=recruiter` })
  } catch {
    /* toast 已提示 */
  } finally {
    chatting.value = false
  }
}

function openStatusSheet() {
  if (!statusOptions.value.length) {
    uni.showToast({ title: '当前状态暂无可变更操作', icon: 'none' })
    return
  }
  remark.value = ''
  sheetVisible.value = true
}

async function doUpdateStatus(to: number) {
  if (updating.value) return
  const label = statusOptions.value.find((o: any) => o.to === to)?.label || '变更'
  updating.value = true
  try {
    await recruiterApplicationApi.updateStatus(appId.value, { toStatus: to, remark: remark.value.trim() || undefined })
    sheetVisible.value = false
    uni.showToast({ title: `已${label}`, icon: 'success' })
    await load()
  } catch {
    /* toast 已提示 */
  } finally {
    updating.value = false
  }
}

onLoad((query: any) => {
  appId.value = query && query.id ? String(query.id) : ''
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
.mt6 { margin-top: 6rpx; }
.hero-head { display: flex; align-items: center; }
.avatar { width: 100rpx; height: 100rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 40rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 100rpx; height: 100rpx; }
.hero-main { margin-left: 22rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.name-row { display: flex; align-items: center; justify-content: space-between; gap: 12rpx; }
.name { font-size: 34rpx; font-weight: 700; color: #1f2d2f; }
.status-tag { font-size: 24rpx; font-weight: 600; flex-shrink: 0; }
.job-box { margin-top: 20rpx; background: #f0f8f8; border-radius: 12rpx; padding: 18rpx 20rpx; display: flex; flex-direction: column; gap: 6rpx; }
.job-title { font-size: 27rpx; font-weight: 600; color: #0aa59c; }
.greeting { margin-top: 18rpx; background: #f0f8f8; border-radius: 12rpx; padding: 16rpx 20rpx; display: flex; flex-direction: column; gap: 8rpx; }
.greeting-label { font-size: 22rpx; color: #8fa2a3; }
.greeting-text { font-size: 26rpx; color: #5f7375; line-height: 1.6; }
.para { display: block; margin-top: 14rpx; font-size: 26rpx; color: #5f7375; line-height: 1.7; white-space: pre-wrap; }
.sec-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 14rpx; }
.empty { font-size: 25rpx; color: #a8abb2; padding: 8rpx 0; }
.intent-row { padding: 14rpx 0; border-bottom: 1rpx solid #f2f8f8; display: flex; flex-direction: column; gap: 6rpx; }
.intent-row:last-child { border-bottom: none; }
.intent-title { font-size: 27rpx; font-weight: 600; color: #1f2d2f; }
.exp-item { padding: 16rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.exp-item:last-child { border-bottom: none; }
.exp-head { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.exp-title { font-size: 28rpx; font-weight: 600; color: #1f2d2f; flex: 1; }
.exp-time { font-size: 23rpx; color: #8fa2a3; flex-shrink: 0; }
.exp-sub { display: block; margin-top: 8rpx; font-size: 25rpx; color: #0aa59c; }
.skill-chips { display: flex; flex-wrap: wrap; gap: 14rpx; }
.skill-chip { font-size: 24rpx; color: #0aa59c; background: #e8f8f7; padding: 8rpx 20rpx; border-radius: 24rpx; }
.att-row { display: flex; align-items: center; gap: 12rpx; padding: 12rpx 0; }
.att-name { font-size: 26rpx; color: #1f2d2f; flex: 1; word-break: break-all; }
.default-tag { font-size: 21rpx; color: #67c23a; background: #f0f9eb; padding: 4rpx 14rpx; border-radius: 8rpx; flex-shrink: 0; }
.iv-row { display: flex; align-items: center; gap: 12rpx; padding: 18rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.iv-row:last-child { border-bottom: none; }
.iv-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.iv-title { font-size: 27rpx; font-weight: 600; color: #1f2d2f; }
.iv-status { font-size: 24rpx; color: #e6a23c; flex-shrink: 0; }
.arrow { color: #a9b8b9; font-size: 30rpx; }
.tl-row { display: flex; gap: 16rpx; padding: 14rpx 0; }
.tl-dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #0aa59c; margin-top: 10rpx; flex-shrink: 0; }
.tl-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.tl-head { display: flex; justify-content: space-between; align-items: center; gap: 12rpx; }
.tl-status { font-size: 26rpx; font-weight: 600; color: #1f2d2f; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); display: flex; gap: 16rpx; }
.bar-btn { flex: 1; height: 80rpx; line-height: 80rpx; font-size: 28rpx; border-radius: 14rpx; margin: 0; }
.bar-btn.ghost { background: #f2f8f8; color: #5f7375; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; display: flex; flex-direction: column; gap: 20rpx; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.sheet-actions { display: flex; flex-wrap: wrap; gap: 16rpx; }
.sheet-act { font-size: 27rpx; color: #0aa59c; background: #e8f8f7; padding: 14rpx 30rpx; border-radius: 12rpx; }
.sheet-act.ok { color: #67c23a; background: #f0f9eb; }
.sheet-act.warn { color: #f56c6c; background: #fef0f0; }
.sheet-act.disabled { opacity: 0.5; }
.sheet-input { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 16rpx 20rpx; font-size: 27rpx; height: 76rpx; }
.sheet-foot { display: flex; justify-content: flex-end; }
.sheet-btn { margin: 0; }
</style>
