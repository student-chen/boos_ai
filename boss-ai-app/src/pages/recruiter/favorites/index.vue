<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看候选人收藏</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后查看候选人收藏</text>
    </view>

    <template v-else>
      <view class="top card">
        <text class="top-title">已收藏候选人</text>
        <text class="muted small">共 {{ total }} 人 · 支持备注与标签管理</text>
      </view>

      <view v-if="loading && !list.length" class="card tip">加载中...</view>
      <view v-else-if="!loading && !list.length" class="card tip">
        <text class="tip-title">暂无收藏的候选人</text>
        <text class="muted small mt8">可在人才搜索或推荐列表中收藏候选人</text>
        <button type="primary" size="mini" class="mt" @click="goTalent">去搜索人才</button>
      </view>

      <view v-for="f in list" :key="f.userId" class="card fav-card">
        <view class="fav-head" @click="openResume(f)">
          <view class="avatar">
            <image v-if="f.candidate && f.candidate.avatar" :src="f.candidate.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ ((f.candidate && (f.candidate.nickname || f.candidate.name)) || '候')[0] }}</text>
          </view>
          <view class="fav-main">
            <view class="fav-name-row">
              <text class="fav-name">{{ (f.candidate && (f.candidate.nickname || f.candidate.name)) || '候选人' }}</text>
              <text v-if="f.jobTitle" class="job-tag">{{ f.jobTitle }}</text>
            </view>
            <text class="muted small">{{ metaText(f.candidate) }}</text>
            <text class="muted small">收藏于 {{ shortTime(f.createdAt) }}{{ f.updatedAt && f.updatedAt !== f.createdAt ? ' · 更新 ' + shortTime(f.updatedAt) : '' }}</text>
          </view>
          <text class="arrow">›</text>
        </view>

        <view v-if="(f.tags || []).length" class="tags">
          <text v-for="t in f.tags" :key="t" class="tag">{{ t }}</text>
        </view>
        <view v-if="f.note" class="note">
          <text class="note-text">{{ f.note }}</text>
        </view>

        <view class="fav-actions">
          <text class="act" @click="openResume(f)">查看简历</text>
          <text class="act" @click="openEdit(f)">编辑备注</text>
          <text class="act warn" @click="onRemove(f)">取消收藏</text>
        </view>
      </view>

      <view v-if="list.length" class="foot muted small">{{ loading ? '加载中...' : hasNext ? '上拉加载更多' : '没有更多了' }}</view>

      <view v-if="editVisible" class="mask" @click="editVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">编辑备注</text>
          <text class="muted small">候选人：{{ editingName }} · 最多 10 个标签，每个不超过 20 字</text>
          <view class="edit-tags">
            <text v-for="(t, i) in editTags" :key="t" class="tag" @click="removeTag(i)">{{ t }} ×</text>
            <text v-for="t in quickTags" :key="'q' + t" class="quick-tag" @click="addQuickTag(t)">+ {{ t }}</text>
          </view>
          <view class="tag-input-row">
            <input v-model="tagInput" class="sheet-input flex1" maxlength="20" placeholder="输入标签后点击添加" @confirm="addTag" />
            <button size="mini" class="tag-add-btn" @click="addTag">添加</button>
          </view>
          <textarea v-model="editNote" class="sheet-textarea" maxlength="500" placeholder="填写对候选人的备注（选填）" />
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn ghost" @click="editVisible = false">取消</button>
            <button type="primary" size="mini" class="sheet-btn" :disabled="saving" @click="saveEdit">
              {{ saving ? '保存中...' : '保存' }}
            </button>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onPullDownRefresh, onReachBottom, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { recruiterApplicationApi } from '@/api/application'
import { shortTime } from '@/utils/resume'

const PAGE_SIZE = 10
const quickTags = ['经验匹配', '沟通积极', '可立即到岗', '待联系', '重点跟进']

const store = useUserStore()

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const hasNext = ref(false)

const editVisible = ref(false)
const editUserId = ref('')
const editingName = ref('')
const editNote = ref('')
const editTags = ref<string[]>([])
const tagInput = ref('')
const saving = ref(false)

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goTalent() {
  uni.navigateTo({ url: '/pages/recruiter/talent/index' })
}
function noop() {}

function metaText(c: any) {
  if (!c) return '—'
  return [
    c.gender === 1 ? '男' : c.gender === 2 ? '女' : '',
    c.age ? `${c.age}岁` : '',
    c.workYearsText || '',
    c.degreeText || ''
  ]
    .filter(Boolean)
    .join(' · ')
}

async function load(reset: boolean) {
  if (loading.value) return
  if (reset) page.value = 1
  loading.value = true
  try {
    const res = await recruiterApplicationApi.favorites({ pageNum: page.value, pageSize: PAGE_SIZE })
    const rows = (res && res.list) || []
    list.value = reset ? rows : list.value.concat(rows)
    total.value = Number((res && res.total) || 0)
    hasNext.value = !!(res && (res.hasNext !== undefined ? res.hasNext : res.hasMore))
  } catch {
    /* toast 已提示 */
  } finally {
    loading.value = false
  }
}

function openResume(f: any) {
  if (!f || !f.userId) return
  uni.navigateTo({ url: `/pages/recruiter/resume-view/index?userId=${f.userId}` })
}

function openEdit(f: any) {
  editUserId.value = String(f.userId)
  editingName.value = (f.candidate && (f.candidate.nickname || f.candidate.name)) || '候选人'
  editNote.value = f.note || ''
  editTags.value = [...(f.tags || [])]
  tagInput.value = ''
  editVisible.value = true
}

function addTag() {
  const t = tagInput.value.trim().slice(0, 20)
  if (!t) return
  if (editTags.value.includes(t)) {
    tagInput.value = ''
    return
  }
  if (editTags.value.length >= 10) {
    uni.showToast({ title: '最多添加 10 个标签', icon: 'none' })
    return
  }
  editTags.value.push(t)
  tagInput.value = ''
}
function addQuickTag(t: string) {
  if (editTags.value.includes(t)) return
  if (editTags.value.length >= 10) {
    uni.showToast({ title: '最多添加 10 个标签', icon: 'none' })
    return
  }
  editTags.value.push(t)
}
function removeTag(i: number) {
  editTags.value.splice(i, 1)
}

async function saveEdit() {
  if (saving.value || !editUserId.value) return
  const note = editNote.value.trim()
  if (note.length > 500) {
    uni.showToast({ title: '备注最多 500 字', icon: 'none' })
    return
  }
  saving.value = true
  try {
    await recruiterApplicationApi.updateFavorite(editUserId.value, { note, tags: [...editTags.value] })
    editVisible.value = false
    uni.showToast({ title: '已保存', icon: 'success' })
    await load(true)
  } catch {
    /* toast 已提示 */
  } finally {
    saving.value = false
  }
}

function onRemove(f: any) {
  const name = (f.candidate && (f.candidate.nickname || f.candidate.name)) || '该候选人'
  uni.showModal({
    title: '取消收藏',
    content: `确认将「${name}」移出收藏？`,
    confirmText: '取消收藏',
    success: async (r) => {
      if (!r.confirm) return
      try {
        await recruiterApplicationApi.removeFavorite(String(f.userId))
        uni.showToast({ title: '已取消收藏', icon: 'none' })
        await load(true)
      } catch {
        /* toast 已提示 */
      }
    }
  })
}

onShow(async () => {
  if (!store.token) return
  if (!store.me) {
    try {
      await store.fetchMe()
    } catch {
      return
    }
  }
  if (store.me && !store.isRecruiter) return
  load(true)
})

onPullDownRefresh(async () => {
  if (store.token && store.isRecruiter) await load(true)
  uni.stopPullDownRefresh()
})

onReachBottom(() => {
  if (loading.value || !hasNext.value) return
  page.value += 1
  load(false)
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 64rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.mt { margin-top: 28rpx; }
.mt8 { margin-top: 10rpx; }
.top { display: flex; flex-direction: column; gap: 8rpx; margin-top: 0; }
.top-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.fav-head { display: flex; align-items: center; }
.avatar { width: 88rpx; height: 88rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 34rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 88rpx; height: 88rpx; }
.fav-main { margin-left: 20rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.fav-name-row { display: flex; align-items: center; gap: 12rpx; flex-wrap: wrap; }
.fav-name { font-size: 30rpx; font-weight: 700; color: #1f2d2f; }
.job-tag { font-size: 21rpx; color: #0aa59c; background: #e8f8f7; padding: 4rpx 14rpx; border-radius: 8rpx; }
.arrow { color: #a9b8b9; font-size: 30rpx; margin-left: 12rpx; }
.tags { margin-top: 16rpx; display: flex; flex-wrap: wrap; gap: 12rpx; }
.tag { font-size: 23rpx; color: #e6a23c; background: #fdf6ec; padding: 6rpx 16rpx; border-radius: 20rpx; }
.note { margin-top: 14rpx; background: #f0f8f8; border-radius: 12rpx; padding: 14rpx 18rpx; }
.note-text { font-size: 26rpx; color: #5f7375; line-height: 1.6; white-space: pre-wrap; }
.fav-actions { margin-top: 18rpx; display: flex; gap: 14rpx; justify-content: flex-end; }
.act { font-size: 24rpx; color: #0aa59c; background: #e8f8f7; padding: 10rpx 24rpx; border-radius: 24rpx; }
.act.warn { color: #f56c6c; background: #fef0f0; }
.foot { text-align: center; padding: 28rpx 0 8rpx; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; display: flex; flex-direction: column; gap: 20rpx; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.edit-tags { display: flex; flex-wrap: wrap; gap: 14rpx; }
.quick-tag { font-size: 23rpx; color: #8fa2a3; background: #f2f8f8; padding: 6rpx 16rpx; border-radius: 20rpx; }
.tag-input-row { display: flex; align-items: center; gap: 14rpx; }
.flex1 { flex: 1; }
.tag-add-btn { margin: 0; height: 72rpx; line-height: 72rpx; font-size: 26rpx; }
.sheet-input { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 0 20rpx; font-size: 27rpx; height: 72rpx; box-sizing: border-box; }
.sheet-textarea { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 16rpx 20rpx; font-size: 27rpx; width: 100%; height: 160rpx; box-sizing: border-box; }
.sheet-foot { display: flex; gap: 16rpx; }
.sheet-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 28rpx; border-radius: 14rpx; margin: 0; }
.sheet-btn.ghost { background: #f2f8f8; color: #5f7375; }
</style>
