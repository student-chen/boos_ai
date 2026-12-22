<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看候选人简历</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后查看简历</text>
    </view>

    <view v-else-if="loading && !micro" class="card tip">加载中...</view>

    <view v-else-if="errMsg && !micro" class="card tip">
      <text class="tip-title">{{ errMsg }}</text>
      <button size="mini" class="mt" @click="goBack">返回</button>
    </view>

    <template v-else-if="micro">
      <view class="card hero">
        <view class="hero-head">
          <view class="avatar">
            <image v-if="micro.avatar" :src="micro.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ (micro.maskedName || micro.nickname || '候')[0] }}</text>
          </view>
          <view class="hero-main">
            <view class="name-row">
              <text class="name">{{ micro.maskedName || micro.nickname || '候选人' }}</text>
              <text v-if="micro.top" class="top-tag">置顶</text>
            </view>
            <text class="muted small">{{ metaText }}</text>
            <text v-if="micro.activeText" class="active-text">{{ micro.activeText }}</text>
            <text class="muted small mt4">简历更新：{{ shortTime(micro.refreshedAt) }}</text>
          </view>
        </view>
        <view v-if="micro.hasAttachment" class="att-hint">
          <text class="small">该候选人已上传附件简历，查看完整简历后可查看 / 下载</text>
        </view>
      </view>

      <view v-if="micro.expected" class="card">
        <text class="sec-title">期望职位</text>
        <view class="intent-row">
          <text class="intent-title">{{ micro.expected.cityName || cityLabel(micro.expected.cityCode) }} · {{ micro.expected.categoryName || '不限职位' }}</text>
          <text class="muted small">{{ micro.expected.salaryText || '面议' }} · {{ jobTypeText(micro.expected.jobType) }}</text>
        </view>
      </view>

      <view v-if="micro.advantage" class="card">
        <text class="sec-title">个人优势</text>
        <text class="para">{{ micro.advantage }}</text>
      </view>

      <view v-if="micro.selfIntro" class="card">
        <text class="sec-title">自我介绍</text>
        <text class="para">{{ micro.selfIntro }}</text>
      </view>

      <view v-if="(micro.skills || []).length" class="card">
        <text class="sec-title">技能标签</text>
        <view class="skill-chips">
          <text v-for="s in micro.skills" :key="s" class="skill-chip">{{ s }}</text>
        </view>
      </view>

      <view v-if="favorite" class="card">
        <view class="fav-head">
          <text class="sec-title">我的收藏备注</text>
          <text class="link" @click="openFavSheet">编辑</text>
        </view>
        <view v-if="(favorite.tags || []).length" class="skill-chips">
          <text v-for="t in favorite.tags" :key="t" class="fav-tag">{{ t }}</text>
        </view>
        <text class="para">{{ favorite.note || '暂无备注' }}</text>
        <text v-if="favorite.jobTitle" class="muted small">关联职位：{{ favorite.jobTitle }}</text>
      </view>

      <template v-if="!full">
        <view class="card lock">
          <text class="sec-title">完整简历</text>
          <text class="muted small">查看后可解锁联系方式、工作经历、项目经历、教育经历与附件简历</text>
          <view class="lock-tip">首次查看消耗 1 直豆，7 天内重复查看免费</view>
          <view class="lock-row">
            <text class="lock-label">当前直豆余额</text>
            <text class="coin">{{ quota.coinBalance ?? 0 }} 直豆</text>
          </view>
          <button type="primary" class="lock-btn" :disabled="viewing" @click="confirmView">
            {{ viewing ? '正在解锁...' : '查看完整简历（消耗 1 直豆）' }}
          </button>
        </view>
      </template>

      <template v-else>
        <view class="card charge-card">
          <text class="small">{{ full.coinCharged ? '已消耗 1 直豆查看完整简历' : '7 天内已查看过该候选人，本次免费' }}</text>
          <text class="muted small">剩余直豆：{{ quota.coinBalance ?? 0 }} · 下载券：{{ quota.downloadCoupons ?? 0 }}</text>
        </view>

        <view class="card hero">
          <view class="hero-head">
            <view class="avatar">
              <image v-if="basic.avatar" :src="basic.avatar" class="avatar-img" mode="aspectFill" />
              <text v-else>{{ (basic.name || '候')[0] }}</text>
            </view>
            <view class="hero-main">
              <view class="name-row">
                <text class="name">{{ basic.name || '未设置姓名' }}</text>
                <text class="status-tag">{{ jobStatusText(basic.jobStatus) }}</text>
              </view>
              <text class="muted small">{{ basicMeta }}</text>
            </view>
          </view>
          <view v-if="basic.phone || basic.email" class="contact-box">
            <text v-if="basic.phone" class="contact-line">电话：{{ basic.phone }}</text>
            <text v-if="basic.email" class="contact-line">邮箱：{{ basic.email }}</text>
          </view>
          <text v-if="basic.advantage" class="para">{{ basic.advantage }}</text>
          <text v-if="basic.selfIntro" class="para">{{ basic.selfIntro }}</text>
        </view>

        <view class="card">
          <text class="sec-title">求职意向</text>
          <view v-if="!intentions.length" class="empty">未填写求职意向</view>
          <view v-for="it in intentions" :key="it.id" class="intent-row">
            <text class="intent-title">{{ it.cityName || cityLabel(it.cityCode) }} · {{ it.categoryName || it.categoryId }}</text>
            <text class="muted small">{{ it.salaryText || '面议' }} · {{ jobTypeText(it.jobType) }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">工作经历</text>
          <view v-if="!works.length" class="empty">暂无工作经历</view>
          <view v-for="w in works" :key="w.id" class="exp-item">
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
          <view v-if="!projects.length" class="empty">暂无项目经历</view>
          <view v-for="p in projects" :key="p.id" class="exp-item">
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
          <view v-if="!educations.length" class="empty">暂无教育经历</view>
          <view v-for="e in educations" :key="e.id" class="exp-item">
            <view class="exp-head">
              <text class="exp-title">{{ e.school }}</text>
              <text class="exp-time">{{ e.startYm }} ~ {{ e.endYm || '至今' }}</text>
            </view>
            <text class="exp-sub">{{ e.degreeText || degreeLabel(e.degreeCode) }}<text v-if="e.major"> · {{ e.major }}</text></text>
            <text v-if="e.description" class="para">{{ e.description }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">技能标签</text>
          <view v-if="!fullSkills.length" class="empty">暂无技能标签</view>
          <view v-else class="skill-chips">
            <text v-for="s in fullSkills" :key="s.id" class="skill-chip">{{ s.skillName }} · {{ skillLevelText(s.level) }}</text>
          </view>
        </view>

        <view class="card">
          <text class="sec-title">附件简历</text>
          <view v-if="!attachments.length" class="empty">暂无附件简历</view>
          <view v-for="a in attachments" :key="a.id" class="att-row">
            <view class="att-main">
              <text class="att-name">{{ a.fileName }}</text>
              <text class="muted small">{{ attachmentSizeText(a.fileSize) }}{{ Number(a.isDefault) === 1 ? ' · 默认简历' : '' }}</text>
            </view>
            <view class="att-actions">
              <text class="att-btn" @click="onAccessAttachment(a)">查看</text>
              <text class="att-btn primary" @click="onDownloadAttachment(a)">下载</text>
            </view>
          </view>
          <text v-if="attachments.length" class="muted small att-note">查看附件需已与候选人建立沟通 / 投递关系；下载附件消耗 1 张下载券</text>
        </view>
      </template>

      <view class="save-bar">
        <button size="mini" class="bar-btn ghost" @click="toggleFavorite">
          {{ favorite ? '已收藏' : '收藏' }}
        </button>
        <button size="mini" class="bar-btn ghost" :disabled="chatting" @click="startChat">
          {{ chatting ? '创建会话中...' : '沟通' }}
        </button>
        <button v-if="!full" type="primary" size="mini" class="bar-btn" :disabled="viewing" @click="confirmView">
          {{ viewing ? '解锁中...' : '查看完整简历' }}
        </button>
        <button v-else size="mini" class="bar-btn ghost" @click="openFavSheet">编辑备注</button>
      </view>

      <view v-if="favSheetVisible" class="mask" @click="favSheetVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">收藏备注</text>
          <text class="muted small">最多 10 个标签，每个不超过 20 字；备注不超过 500 字</text>
          <view class="fav-tags">
            <text v-for="(t, i) in favTags" :key="t" class="fav-tag" @click="removeFavTag(i)">{{ t }} ×</text>
            <text v-for="t in quickTags" :key="'q' + t" class="quick-tag" @click="addQuickTag(t)">+ {{ t }}</text>
          </view>
          <view class="tag-input-row">
            <input v-model="tagInput" class="sheet-input flex1" maxlength="20" placeholder="输入标签后点击添加" @confirm="addFavTag" />
            <button size="mini" class="tag-add-btn" @click="addFavTag">添加</button>
          </view>
          <textarea v-model="favNote" class="sheet-textarea" maxlength="500" placeholder="填写对候选人的备注（选填）" />
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn ghost" @click="favSheetVisible = false">取消</button>
            <button type="primary" size="mini" class="sheet-btn" :disabled="favSaving" @click="saveFavorite">
              {{ favSaving ? '保存中...' : '保存收藏' }}
            </button>
          </view>
        </view>
      </view>

      <view v-if="jobSheetVisible" class="mask" @click="jobSheetVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">选择沟通职位</text>
          <text class="muted small">将以内推该职位的方式发起沟通</text>
          <view v-if="!chatJobOptions.length" class="empty">暂无在线职位，请先发布并上线职位</view>
          <view v-for="j in chatJobOptions" :key="j.id" class="job-option" @click="doCreateConversation(j.id)">
            <text class="job-option-title">{{ j.title }}</text>
            <text class="arrow">›</text>
          </view>
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn ghost" @click="jobSheetVisible = false">取消</button>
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
import { talentApi } from '@/api/resume'
import { recruiterApplicationApi } from '@/api/application'
import { recruiterJobApi } from '@/api/job'
import { imApi } from '@/api/im'
import {
  attachmentSizeText,
  cityLabel,
  degreeLabel,
  genderText,
  jobStatusText,
  jobTypeText,
  shortTime,
  skillLevelText,
  workYearsText
} from '@/utils/resume'

const store = useUserStore()

const userId = ref('')
const fromJobId = ref('')
const loading = ref(false)
const viewing = ref(false)
const micro = ref<any>(null)
const full = ref<any>(null)
const quota = ref<any>({})
const favorite = ref<any>(null)
const errMsg = ref('')

const favSheetVisible = ref(false)
const favNote = ref('')
const favTags = ref<string[]>([])
const tagInput = ref('')
const favSaving = ref(false)
const quickTags = ['经验匹配', '沟通积极', '可立即到岗', '待联系', '重点跟进']

const chatJobOptions = ref<any[]>([])
const jobsLoaded = ref(false)
const jobSheetVisible = ref(false)
const chatting = ref(false)

const basic = computed(() => (full.value && full.value.basic) || {})
const intentions = computed<any[]>(() => (full.value && full.value.intentions) || [])
const works = computed<any[]>(() => (full.value && full.value.works) || [])
const projects = computed<any[]>(() => (full.value && full.value.projects) || [])
const educations = computed<any[]>(() => (full.value && full.value.educations) || [])
const fullSkills = computed<any[]>(() => (full.value && full.value.skills) || [])
const attachments = computed<any[]>(() => (full.value && full.value.attachments) || [])

const metaText = computed(() => {
  const m = micro.value || {}
  return [
    m.gender === 1 ? '男' : m.gender === 2 ? '女' : '',
    m.age ? `${m.age}岁` : '',
    m.workYearsText || '',
    m.degreeText || '',
    m.cityName || cityLabel(m.currentCityCode),
    m.jobStatusText || ''
  ]
    .filter(Boolean)
    .join(' · ')
})

const basicMeta = computed(() => {
  const b = basic.value
  return [
    genderText(b.gender),
    b.age ? `${b.age}岁` : '',
    workYearsText(b.workYearsCode),
    degreeLabel(b.highestDegreeCode),
    b.currentCityName || cityLabel(b.currentCityCode)
  ]
    .filter(Boolean)
    .join(' · ')
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goBack() {
  uni.navigateBack()
}
function noop() {}
function goVip() {
  uni.navigateTo({ url: '/pages/vip/index' })
}

async function loadQuota() {
  try {
    quota.value = (await talentApi.viewsQuota()) || {}
  } catch {
    /* ignore */
  }
}

async function loadFavorite() {
  try {
    const res = await recruiterApplicationApi.favorites({ pageNum: 1, pageSize: 50 })
    const rows = (res && res.list) || []
    favorite.value = rows.find((f: any) => String(f.userId) === userId.value) || null
  } catch {
    /* ignore */
  }
}

async function loadMicro() {
  if (!store.token || !userId.value) return
  loading.value = true
  errMsg.value = ''
  try {
    micro.value = await talentApi.micro(userId.value)
  } catch (e: any) {
    errMsg.value = (e && e.message) || '简历不存在或不可查看'
  } finally {
    loading.value = false
  }
}

async function loadAll() {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      return
    }
  }
  if (store.me && !store.isRecruiter) return
  if (!userId.value) {
    errMsg.value = '缺少候选人参数'
    return
  }
  loadQuota()
  loadFavorite()
  if (!micro.value || !full.value) loadMicro()
}

function confirmView() {
  if (viewing.value || !micro.value) return
  const m = micro.value
  const name = m.maskedName || m.nickname || '该候选人'
  uni.showModal({
    title: '查看完整简历',
    content: `首次查看「${name}」的完整简历将消耗 1 直豆，7 天内重复查看免费。当前余额 ${quota.value.coinBalance ?? 0} 直豆，确认查看？`,
    confirmText: '确认查看',
    success: (r) => {
      if (r.confirm) doView()
    }
  })
}

async function doView() {
  if (viewing.value) return
  viewing.value = true
  try {
    const payload: any = {}
    if (fromJobId.value) payload.jobId = fromJobId.value
    const res = await talentApi.view(userId.value, payload)
    full.value = res
    loadQuota()
    if (res && res.coinCharged) {
      uni.showToast({ title: '已消耗 1 直豆查看简历', icon: 'none' })
    }
  } catch (e: any) {
    if (e && Number(e.code) === 26001) {
      uni.showModal({
        title: '直豆不足',
        content: '查看完整简历需要 1 直豆，当前余额不足，可前往会员中心获取直豆。',
        confirmText: '去会员中心',
        success: (r) => {
          if (r.confirm) goVip()
        }
      })
    }
  } finally {
    viewing.value = false
  }
}

function openExternal(url: string) {
  if (!url) return
  try {
    if (typeof window !== 'undefined' && typeof (window as any).open === 'function') {
      ;(window as any).open(url, '_blank')
      return
    }
  } catch {
    /* ignore */
  }
  try {
    const plus = (globalThis as any).plus
    if (plus && plus.runtime && typeof plus.runtime.openURL === 'function') {
      plus.runtime.openURL(url)
      return
    }
  } catch {
    /* ignore */
  }
  uni.setClipboardData({ data: url })
}

function onAccessAttachment(a: any) {
  uni.showModal({
    title: '查看附件简历',
    content: `将获取「${a.fileName}」的临时查看链接（需与候选人存在沟通 / 投递关系），确认查看？`,
    confirmText: '确认查看',
    success: async (r) => {
      if (!r.confirm) return
      try {
        const res = await talentApi.attachmentAccess(userId.value, String(a.id))
        if (res && res.url) {
          openExternal(String(res.url))
          uni.showToast({ title: '链接有效期 ' + (res.expireSeconds || 300) + ' 秒', icon: 'none' })
        }
      } catch {
        /* toast 已提示 */
      }
    }
  })
}

function onDownloadAttachment(a: any) {
  const coupons = Number(quota.value.downloadCoupons) || 0
  uni.showModal({
    title: '下载附件简历',
    content: `下载「${a.fileName}」将消耗 1 张下载券（当前剩余 ${coupons} 张），确认下载？`,
    confirmText: '确认下载',
    success: async (r) => {
      if (!r.confirm) return
      try {
        const res = await talentApi.downloadAttachment(String(a.id))
        if (res && res.downloadUrl) {
          openExternal(String(res.downloadUrl))
          uni.showToast({ title: '已下载，消耗 1 张下载券', icon: 'none' })
        }
        loadQuota()
      } catch (e: any) {
        if (e && Number(e.code) === 26001) {
          uni.showModal({
            title: '下载券不足',
            content: '当前下载券不足，开通招聘套餐可获得下载券。',
            confirmText: '去会员中心',
            success: (m) => {
              if (m.confirm) goVip()
            }
          })
        }
      }
    }
  })
}

function openFavSheet() {
  favNote.value = favorite.value?.note || ''
  favTags.value = [...((favorite.value && favorite.value.tags) || [])]
  tagInput.value = ''
  favSheetVisible.value = true
}

function addFavTag() {
  const t = tagInput.value.trim().slice(0, 20)
  if (!t) return
  if (favTags.value.includes(t)) {
    tagInput.value = ''
    return
  }
  if (favTags.value.length >= 10) {
    uni.showToast({ title: '最多添加 10 个标签', icon: 'none' })
    return
  }
  favTags.value.push(t)
  tagInput.value = ''
}
function addQuickTag(t: string) {
  if (favTags.value.includes(t)) return
  if (favTags.value.length >= 10) {
    uni.showToast({ title: '最多添加 10 个标签', icon: 'none' })
    return
  }
  favTags.value.push(t)
}
function removeFavTag(i: number) {
  favTags.value.splice(i, 1)
}

async function saveFavorite() {
  if (favSaving.value || !userId.value) return
  const note = favNote.value.trim()
  if (note.length > 500) {
    uni.showToast({ title: '备注最多 500 字', icon: 'none' })
    return
  }
  favSaving.value = true
  const isUpdate = !!favorite.value
  try {
    const tags = [...favTags.value]
    let res: any
    if (isUpdate) {
      res = await recruiterApplicationApi.updateFavorite(userId.value, { note, tags })
    } else {
      const payload: any = { userId: userId.value, note, tags }
      if (fromJobId.value) payload.jobId = fromJobId.value
      res = await recruiterApplicationApi.addFavorite(payload)
    }
    if (res && typeof res === 'object' && res.userId) {
      favorite.value = res
    } else {
      await loadFavorite()
    }
    favSheetVisible.value = false
    uni.showToast({ title: isUpdate ? '已更新收藏' : '已收藏候选人', icon: 'success' })
  } catch {
    /* toast 已提示 */
  } finally {
    favSaving.value = false
  }
}

async function toggleFavorite() {
  if (favorite.value) {
    uni.showModal({
      title: '取消收藏',
      content: '确认将该候选人移出收藏？',
      confirmText: '取消收藏',
      success: async (r) => {
        if (!r.confirm) return
        try {
          await recruiterApplicationApi.removeFavorite(userId.value)
          favorite.value = null
          uni.showToast({ title: '已取消收藏', icon: 'none' })
        } catch {
          /* toast 已提示 */
        }
      }
    })
    return
  }
  openFavSheet()
}

async function loadOnlineJobs() {
  if (jobsLoaded.value) return
  jobsLoaded.value = true
  try {
    const res = await recruiterJobApi.list({ pageNum: 1, pageSize: 50, status: '2' })
    const rows = ((res && res.list) || []).filter((j: any) => j && j.id)
    chatJobOptions.value = rows.map((j: any) => ({ id: String(j.id), title: j.title || '未命名职位' }))
  } catch {
    chatJobOptions.value = []
  }
}

async function startChat() {
  if (chatting.value) return
  if (fromJobId.value) {
    await doCreateConversation(fromJobId.value)
    return
  }
  await loadOnlineJobs()
  if (!chatJobOptions.value.length) {
    uni.showToast({ title: '暂无在线职位，请先发布并上线职位', icon: 'none' })
    return
  }
  if (chatJobOptions.value.length === 1) {
    await doCreateConversation(chatJobOptions.value[0].id)
    return
  }
  jobSheetVisible.value = true
}

async function doCreateConversation(jobId: string) {
  if (chatting.value) return
  chatting.value = true
  jobSheetVisible.value = false
  try {
    const r = await imApi.createConversation({ jobId: String(jobId), userId: userId.value })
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

onLoad((query: any) => {
  userId.value = query && query.userId ? String(query.userId) : ''
  fromJobId.value = query && query.jobId ? String(query.jobId) : ''
})

onShow(() => {
  loadAll()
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
.mt4 { margin-top: 4rpx; }
.mt8 { margin-top: 10rpx; }
.hero-head { display: flex; align-items: center; }
.avatar { width: 100rpx; height: 100rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 40rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 100rpx; height: 100rpx; }
.hero-main { margin-left: 22rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.name-row { display: flex; align-items: center; gap: 12rpx; flex-wrap: wrap; }
.name { font-size: 34rpx; font-weight: 700; color: #1f2d2f; }
.top-tag { font-size: 20rpx; color: #e6a23c; background: #fdf6ec; padding: 2rpx 12rpx; border-radius: 8rpx; }
.status-tag { font-size: 21rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.active-text { margin-top: 6rpx; font-size: 22rpx; color: #67c23a; }
.att-hint { margin-top: 18rpx; background: #f0f8f8; border-radius: 12rpx; padding: 14rpx 18rpx; color: #5f7375; }
.contact-box { margin-top: 18rpx; background: #f0f8f8; border-radius: 12rpx; padding: 16rpx 20rpx; display: flex; flex-direction: column; gap: 8rpx; }
.contact-line { font-size: 26rpx; color: #1f2d2f; }
.para { display: block; margin-top: 12rpx; font-size: 26rpx; color: #5f7375; line-height: 1.7; white-space: pre-wrap; }
.sec-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 14rpx; }
.empty { font-size: 25rpx; color: #a8abb2; padding: 8rpx 0; }
.intent-row { padding: 14rpx 0; display: flex; flex-direction: column; gap: 6rpx; }
.intent-title { font-size: 27rpx; font-weight: 600; color: #1f2d2f; }
.exp-item { padding: 16rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.exp-item:last-child { border-bottom: none; }
.exp-head { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.exp-title { font-size: 28rpx; font-weight: 600; color: #1f2d2f; flex: 1; }
.exp-time { font-size: 23rpx; color: #8fa2a3; flex-shrink: 0; }
.exp-sub { display: block; margin-top: 8rpx; font-size: 25rpx; color: #0aa59c; }
.skill-chips { display: flex; flex-wrap: wrap; gap: 14rpx; }
.skill-chip { font-size: 24rpx; color: #0aa59c; background: #e8f8f7; padding: 8rpx 20rpx; border-radius: 24rpx; }
.fav-head { display: flex; justify-content: space-between; align-items: baseline; }
.link { font-size: 25rpx; color: #0aa59c; }
.fav-tag { font-size: 23rpx; color: #e6a23c; background: #fdf6ec; padding: 6rpx 16rpx; border-radius: 20rpx; }
.lock-tip { margin-top: 18rpx; background: #fdf6ec; color: #e6a23c; font-size: 24rpx; padding: 14rpx 18rpx; border-radius: 12rpx; }
.lock-row { margin-top: 16rpx; display: flex; justify-content: space-between; align-items: center; font-size: 26rpx; }
.lock-label { color: #5f7375; }
.coin { color: #e6a23c; font-weight: 700; }
.lock-btn { margin-top: 22rpx; height: 80rpx; line-height: 80rpx; font-size: 28rpx; border-radius: 14rpx; }
.charge-card { display: flex; flex-direction: column; gap: 8rpx; background: #f0f9eb; }
.charge-card .small { color: #67c23a; }
.att-row { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; padding: 16rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.att-row:last-of-type { border-bottom: none; }
.att-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.att-name { font-size: 26rpx; color: #1f2d2f; word-break: break-all; }
.att-actions { display: flex; gap: 14rpx; flex-shrink: 0; }
.att-btn { font-size: 24rpx; color: #0aa59c; background: #e8f8f7; padding: 10rpx 24rpx; border-radius: 24rpx; }
.att-btn.primary { color: #fff; background: #0aa59c; }
.att-note { display: block; margin-top: 12rpx; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); display: flex; gap: 16rpx; }
.bar-btn { flex: 1; height: 80rpx; line-height: 80rpx; font-size: 28rpx; border-radius: 14rpx; margin: 0; }
.bar-btn.ghost { background: #f2f8f8; color: #5f7375; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; display: flex; flex-direction: column; gap: 20rpx; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.fav-tags { display: flex; flex-wrap: wrap; gap: 14rpx; }
.quick-tag { font-size: 23rpx; color: #8fa2a3; background: #f2f8f8; padding: 6rpx 16rpx; border-radius: 20rpx; }
.tag-input-row { display: flex; align-items: center; gap: 14rpx; }
.flex1 { flex: 1; }
.tag-add-btn { margin: 0; height: 72rpx; line-height: 72rpx; font-size: 26rpx; }
.sheet-input { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 0 20rpx; font-size: 27rpx; height: 72rpx; box-sizing: border-box; }
.sheet-textarea { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 16rpx 20rpx; font-size: 27rpx; width: 100%; height: 160rpx; box-sizing: border-box; }
.sheet-foot { display: flex; gap: 16rpx; }
.sheet-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 28rpx; border-radius: 14rpx; margin: 0; }
.sheet-btn.ghost { background: #f2f8f8; color: #5f7375; }
.job-option { display: flex; justify-content: space-between; align-items: center; padding: 22rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.job-option:last-of-type { border-bottom: none; }
.job-option-title { font-size: 28rpx; color: #1f2d2f; font-weight: 600; }
.arrow { color: #a9b8b9; font-size: 30rpx; }
</style>
