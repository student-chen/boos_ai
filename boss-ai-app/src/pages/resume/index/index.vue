<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理在线简历</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="loading && !data" class="card tip">加载中...</view>

      <template v-else-if="data">
        <view class="hero">
          <view class="hero-left">
            <view class="ring" :style="ringStyle">
              <view class="ring-inner">
                <text class="ring-num">{{ completeness }}%</text>
                <text class="ring-label">完整度</text>
              </view>
            </view>
            <view class="hero-info">
              <view class="title-row">
                <text class="resume-title">{{ resume.title || '我的简历' }}</text>
                <text class="edit-link" @click="openTitle">修改</text>
              </view>
              <view class="title-row mt8">
                <text v-if="resume.topUntil" class="tag" :class="{ on: isTop }">{{ isTop ? '置顶中 · 至 ' + shortTime(resume.topUntil) : '置顶已过期' }}</text>
                <text v-if="resume.refreshedAt" class="muted small">刷新于 {{ shortTime(resume.refreshedAt) }}</text>
              </view>
              <view class="title-row mt8">
                <text class="muted small">对招聘者公开</text>
                <switch :checked="isOpen" color="#0aa59c" style="transform: scale(0.75);" @change="onVisibility" />
              </view>
            </view>
          </view>
          <view class="hero-actions">
            <view class="act-btn primary" @click="openPreview">预览简历</view>
            <view class="act-btn" @click="onRefresh">{{ refreshing ? '刷新中...' : '刷新简历' }}</view>
            <view class="act-btn warn" @click="onTop">{{ topLoading ? '置顶中...' : '置顶简历' }}</view>
            <view class="act-btn" @click="openViews">谁看过我</view>
          </view>
        </view>

        <view class="card list">
          <view v-for="s in sections" :key="s.key" class="row" @click="nav(s.url)">
            <view class="row-main">
              <view class="row-head">
                <text class="row-title">{{ s.title }}</text>
                <text class="row-badge" :class="{ done: s.done }">{{ s.badge }}</text>
              </view>
              <text class="row-desc">{{ s.desc }}</text>
            </view>
            <text class="arrow">›</text>
          </view>
        </view>

        <view class="tip-text">
          <text class="muted small">每日可免费刷新 1 次（会员可享更多）；置顶消耗置顶卡或会员置顶次数；简历公开后可被招聘者搜索查看。</text>
        </view>
      </template>

      <view v-if="titleVisible" class="mask" @click="titleVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">修改简历名称</text>
          <input v-model="titleDraft" class="sheet-input" maxlength="100" placeholder="请输入简历名称" />
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn" @click="titleVisible = false">取消</button>
            <button size="mini" type="primary" class="sheet-btn" :disabled="titleSaving" @click="saveTitle">{{ titleSaving ? '保存中...' : '保存' }}</button>
          </view>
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
import { cityLabel, degreeLabel, genderText, isTopActive, jobStatusText, shortTime, workYearsText } from '@/utils/resume'

const store = useUserStore()

const loading = ref(false)
const data = ref<any>(null)
const refreshing = ref(false)
const topLoading = ref(false)
const titleVisible = ref(false)
const titleDraft = ref('')
const titleSaving = ref(false)

const resume = computed(() => data.value?.resume || {})
const completeness = computed(() => Math.max(0, Math.min(100, Number(resume.value.completeness) || 0)))
const isOpen = computed(() => Number(resume.value.isOpen) === 1)
const isTop = computed(() => isTopActive(resume.value.topUntil))
const ringStyle = computed(() => {
  const p = completeness.value
  return { background: `conic-gradient(#0aa59c 0% ${p}%, #e4e7ed ${p}% 100%)` }
})

const sections = computed(() => {
  const d = data.value || {}
  const b = d.basic || {}
  const has = (arr: any) => Array.isArray(arr) && arr.length > 0
  const basicDone = !!(b.name && b.currentCityCode && b.workYearsCode && b.highestDegreeCode)
  const intents = d.intentions || []
  const edus = d.educations || []
  const works = d.works || []
  const projects = d.projects || []
  const skills = d.skills || []
  const atts = d.attachments || []
  return [
    {
      key: 'basic',
      title: '基本信息',
      desc: basicDone
        ? [b.name, genderText(b.gender), workYearsText(b.workYearsCode), degreeLabel(b.highestDegreeCode), jobStatusText(b.jobStatus)].filter(Boolean).join(' · ')
        : '完善姓名、所在城市、工作年限与最高学历',
      badge: basicDone ? '已完善' : '待完善',
      done: basicDone,
      url: '/pages/resume/basic/index'
    },
    {
      key: 'intention',
      title: '求职意向',
      desc: has(intents)
        ? `${intents[0].cityName || cityLabel(intents[0].cityCode)} · ${intents[0].categoryName || ''} · ${intents[0].salaryText || '面议'}`
        : '最多 3 条，可标记默认意向',
      badge: `${intents.length}/3`,
      done: has(intents),
      url: '/pages/resume/intention/index'
    },
    {
      key: 'education',
      title: '教育经历',
      desc: has(edus) ? `${edus[0].school} · ${edus[0].major || ''} · ${edus[0].degreeText || degreeLabel(edus[0].degreeCode)}` : '最多 10 条',
      badge: `${edus.length}/10`,
      done: has(edus),
      url: '/pages/resume/education/index'
    },
    {
      key: 'work',
      title: '工作经历',
      desc: has(works) ? `${works[0].companyName} · ${works[0].positionTitle}` : '最多 20 条',
      badge: `${works.length}/20`,
      done: has(works),
      url: '/pages/resume/work/index'
    },
    {
      key: 'project',
      title: '项目经历',
      desc: has(projects) ? `${projects[0].projectName} · ${projects[0].roleName || ''}` : '最多 20 条',
      badge: `${projects.length}/20`,
      done: has(projects),
      url: '/pages/resume/project/index'
    },
    {
      key: 'skill',
      title: '技能标签',
      desc: has(skills) ? skills.map((s: any) => s.skillName).join(' / ') : '推荐 + 自定义，最多 20 个',
      badge: `${skills.length}/20`,
      done: has(skills),
      url: '/pages/resume/skill/index'
    },
    {
      key: 'attachment',
      title: '附件简历',
      desc: has(atts) ? `${atts[0].fileName} · ${atts[0].parseStatus === 1 ? '已解析' : '解析中'}` : '支持 pdf/doc/docx，不超过 20MB，最多 5 个',
      badge: `${atts.length}/5`,
      done: has(atts),
      url: '/pages/resume/attachment/index'
    }
  ]
})

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function nav(url: string) {
  uni.navigateTo({ url })
}
function openPreview() {
  uni.navigateTo({ url: '/pages/resume/preview/index' })
}
function openViews() {
  uni.navigateTo({ url: '/pages/resume/views/index' })
}
function noop() {
  /* 阻止冒泡 */
}

async function load() {
  if (!store.token) return
  if (loading.value) return
  loading.value = true
  try {
    data.value = await resumeApi.getMyResume()
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

function openTitle() {
  titleDraft.value = resume.value.title || ''
  titleVisible.value = true
}

async function saveTitle() {
  const title = titleDraft.value.trim()
  if (!title) {
    uni.showToast({ title: '请输入简历名称', icon: 'none' })
    return
  }
  if (titleSaving.value) return
  titleSaving.value = true
  try {
    data.value = await resumeApi.updateTitle(title)
    titleVisible.value = false
    uni.showToast({ title: '已保存', icon: 'success' })
  } catch {
    /* 已 toast */
  } finally {
    titleSaving.value = false
  }
}

async function onVisibility(e: any) {
  const val = !!e.detail.value
  try {
    const r = await resumeApi.updateVisibility(val)
    if (data.value?.resume) data.value.resume.isOpen = Number(r?.isOpen ?? (val ? 1 : 0))
    uni.showToast({ title: val ? '已对招聘者公开' : '已隐藏简历', icon: 'none' })
  } catch {
    await load()
  }
}

async function onRefresh() {
  if (refreshing.value) return
  refreshing.value = true
  try {
    const r = await resumeApi.refresh()
    const tip = r && r.refreshRemaining !== undefined ? `（今日剩余 ${r.refreshRemaining} 次）` : ''
    uni.showToast({ title: `简历已刷新${tip}`, icon: 'none' })
    await load()
  } catch {
    /* 已 toast */
  } finally {
    refreshing.value = false
  }
}

function onTop() {
  if (topLoading.value) return
  uni.showModal({
    title: '置顶简历',
    content: '置顶将消耗 1 张置顶卡或本月会员置顶次数，确认置顶？',
    confirmText: '确认置顶',
    cancelText: '取消',
    success: async (res: any) => {
      if (!res.confirm) return
      topLoading.value = true
      try {
        const r = await resumeApi.top()
        let tip = ''
        if (r?.byCard) tip = '（已使用置顶卡）'
        else if (r?.byMembership && r?.resumeTopRemaining !== undefined) tip = `（本月会员置顶剩余 ${r.resumeTopRemaining} 次）`
        uni.showToast({ title: `置顶成功，有效期至 ${shortTime(r?.topUntil)}${tip}`, icon: 'none' })
        await load()
      } catch {
        /* 已 toast */
      } finally {
        topLoading.value = false
      }
    }
  })
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.hero { background: #fff; border-radius: 16rpx; padding: 28rpx; }
.hero-left { display: flex; align-items: center; }
.ring { width: 150rpx; height: 150rpx; border-radius: 50%; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.ring-inner { width: 118rpx; height: 118rpx; border-radius: 50%; background: #fff; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.ring-num { font-size: 34rpx; font-weight: 700; color: #0aa59c; line-height: 1.1; }
.ring-label { font-size: 20rpx; color: #8fa2a3; margin-top: 4rpx; }
.hero-info { flex: 1; margin-left: 24rpx; min-width: 0; }
.title-row { display: flex; align-items: center; flex-wrap: wrap; gap: 12rpx; }
.mt8 { margin-top: 10rpx; }
.resume-title { font-size: 32rpx; font-weight: 700; color: #1f2d2f; }
.edit-link { font-size: 24rpx; color: #0aa59c; }
.tag { font-size: 22rpx; padding: 4rpx 14rpx; border-radius: 8rpx; background: #f4f4f5; color: #8fa2a3; }
.tag.on { background: #fef0f0; color: #f56c6c; }
.muted { color: #8fa2a3; }
.small { font-size: 23rpx; }
.hero-actions { display: flex; flex-wrap: wrap; gap: 16rpx; margin-top: 26rpx; }
.act-btn { flex: 1; min-width: 140rpx; text-align: center; font-size: 26rpx; padding: 16rpx 0; border-radius: 12rpx; background: #f4f7fb; color: #0aa59c; }
.act-btn.primary { background: #0aa59c; color: #fff; font-weight: 600; }
.act-btn.warn { background: #fdf6ec; color: #e6a23c; }
.list { padding: 0 28rpx; }
.row { display: flex; align-items: center; padding: 26rpx 0; border-bottom: 1rpx solid #edf4f4; }
.row:last-child { border-bottom: none; }
.row-main { flex: 1; min-width: 0; }
.row-head { display: flex; align-items: center; gap: 14rpx; }
.row-title { font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.row-badge { font-size: 21rpx; padding: 2rpx 12rpx; border-radius: 8rpx; background: #fdf6ec; color: #e6a23c; }
.row-badge.done { background: #f0f9eb; color: #67c23a; }
.row-desc { display: block; margin-top: 8rpx; font-size: 24rpx; color: #8fa2a3; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.arrow { font-size: 34rpx; color: #a9b8b9; margin-left: 16rpx; }
.tip-text { margin-top: 24rpx; padding: 0 8rpx; line-height: 1.6; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); z-index: 90; display: flex; align-items: flex-end; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; }
.sheet-title { display: block; font-size: 31rpx; font-weight: 700; text-align: center; }
.sheet-input { margin-top: 28rpx; height: 84rpx; line-height: 84rpx; padding: 0 24rpx; background: #f2f8f8; border-radius: 12rpx; font-size: 28rpx; }
.sheet-foot { display: flex; gap: 20rpx; margin-top: 32rpx; }
.sheet-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 28rpx; }
</style>
