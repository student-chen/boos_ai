<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后编辑技能标签</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view v-if="loading" class="card tip">加载中...</view>

      <template v-else>
        <view class="card">
          <text class="section-title">推荐技能</text>
          <text class="muted small">点击添加或移除，最多 20 个技能标签</text>
          <view class="skill-chips">
            <text
              v-for="name in RECOMMEND_SKILLS"
              :key="name"
              class="skill-chip"
              :class="{ on: hasSkill(name) }"
              @click="toggleRecommend(name)"
            >{{ name }}</text>
          </view>
        </view>

        <view class="card">
          <text class="section-title">自定义技能</text>
          <view class="custom-row">
            <input v-model="customName" class="custom-input" maxlength="50" placeholder="输入技能名称，如 Kafka" @confirm="addCustom" />
            <view class="custom-btn" @click="addCustom">添加</view>
          </view>
        </view>

        <view class="card">
          <view class="selected-head">
            <text class="section-title">已选技能（{{ selected.length }}/20）</text>
            <text v-if="selected.length" class="clear-all" @click="selected = []">清空</text>
          </view>
          <view v-if="!selected.length" class="empty">
            <text class="muted">还没有技能标签，从上方推荐中选择或自定义添加</text>
          </view>
          <view v-for="(s, i) in selected" :key="s.skillName + i" class="skill-row">
            <text class="skill-name">{{ s.skillName }}</text>
            <view class="skill-ops">
              <picker mode="selector" :range="levelLabels" :value="Math.max(0, Math.min(4, Number(s.level) - 1))" @change="onLevelChange(i, $event)">
                <view class="level-picker">{{ skillLevelText(s.level) }} ▾</view>
              </picker>
              <text class="remove" @click="removeSkill(i)">删除</text>
            </view>
          </view>
        </view>

        <view class="save-bar">
          <button type="primary" class="save-btn" :disabled="saving" @click="save">{{ saving ? '保存中...' : '保存技能标签' }}</button>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { resumeApi } from '@/api/resume'
import { RECOMMEND_SKILLS, SKILL_LEVELS, skillLevelText } from '@/utils/resume'

const store = useUserStore()
const loading = ref(false)
const saving = ref(false)
const loaded = ref(false)
const selected = ref<{ skillName: string; level: number }[]>([])
const customName = ref('')
const levelLabels = SKILL_LEVELS.map((l) => l.label)

const selectedKeys = computed(() => selected.value.map((s) => s.skillName.toLowerCase()))

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function hasSkill(name: string) {
  return selectedKeys.value.indexOf(name.toLowerCase()) >= 0
}

function toggleRecommend(name: string) {
  const idx = selected.value.findIndex((s) => s.skillName.toLowerCase() === name.toLowerCase())
  if (idx >= 0) {
    selected.value.splice(idx, 1)
    return
  }
  if (selected.value.length >= 20) {
    uni.showToast({ title: '最多添加 20 个技能标签', icon: 'none' })
    return
  }
  selected.value.push({ skillName: name, level: 3 })
}

function addCustom() {
  const name = customName.value.trim()
  if (!name) {
    uni.showToast({ title: '请输入技能名称', icon: 'none' })
    return
  }
  if (name.length > 50) {
    uni.showToast({ title: '技能名称不能超过 50 字', icon: 'none' })
    return
  }
  if (hasSkill(name)) {
    uni.showToast({ title: '该技能已添加', icon: 'none' })
    return
  }
  if (selected.value.length >= 20) {
    uni.showToast({ title: '最多添加 20 个技能标签', icon: 'none' })
    return
  }
  selected.value.push({ skillName: name, level: 3 })
  customName.value = ''
}

function removeSkill(i: number) {
  selected.value.splice(i, 1)
}

function onLevelChange(i: number, e: any) {
  const idx = Number(e.detail.value)
  const lv = SKILL_LEVELS[idx]?.value || 3
  if (selected.value[i]) selected.value[i].level = lv
}

async function load() {
  if (!store.token || loaded.value) return
  loading.value = true
  try {
    const agg = await resumeApi.getMyResume()
    selected.value = (agg?.skills || []).map((s: any) => ({ skillName: s.skillName, level: Number(s.level) || 3 }))
    loaded.value = true
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function save() {
  if (saving.value) return
  const names: Record<string, boolean> = {}
  for (const s of selected.value) {
    const k = s.skillName.toLowerCase()
    if (names[k]) {
      uni.showToast({ title: `技能「${s.skillName}」重复`, icon: 'none' })
      return
    }
    names[k] = true
  }
  saving.value = true
  try {
    await resumeApi.saveSkills(selected.value.map((s) => ({ skillName: s.skillName, level: Number(s.level) || 3 })))
    uni.showToast({ title: '已保存', icon: 'success' })
    setTimeout(() => uni.navigateBack(), 400)
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 170rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 24rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 28rpx; }
.section-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.muted { color: #8fa2a3; }
.small { font-size: 23rpx; margin-top: 8rpx; }
.skill-chips { display: flex; flex-wrap: wrap; gap: 16rpx; margin-top: 22rpx; }
.skill-chip { padding: 12rpx 26rpx; border-radius: 32rpx; background: #f4f4f5; color: #5f7375; font-size: 25rpx; }
.skill-chip.on { background: #0aa59c; color: #fff; font-weight: 600; }
.custom-row { display: flex; gap: 16rpx; margin-top: 20rpx; }
.custom-input { flex: 1; height: 76rpx; line-height: 76rpx; padding: 0 22rpx; background: #f2f8f8; border-radius: 12rpx; font-size: 27rpx; }
.custom-btn { width: 140rpx; height: 76rpx; line-height: 76rpx; text-align: center; background: #e8f8f7; color: #0aa59c; border-radius: 12rpx; font-size: 27rpx; font-weight: 600; }
.selected-head { display: flex; justify-content: space-between; align-items: center; }
.clear-all { font-size: 24rpx; color: #8fa2a3; }
.empty { padding: 36rpx 0 12rpx; font-size: 25rpx; }
.skill-row { display: flex; justify-content: space-between; align-items: center; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; }
.skill-row:last-child { border-bottom: none; }
.skill-name { font-size: 28rpx; color: #1f2d2f; flex: 1; margin-right: 16rpx; }
.skill-ops { display: flex; align-items: center; gap: 24rpx; }
.level-picker { padding: 8rpx 20rpx; background: #e8f8f7; color: #0aa59c; border-radius: 28rpx; font-size: 24rpx; }
.remove { font-size: 25rpx; color: #f56c6c; }
.save-bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 20rpx 24rpx 36rpx; box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.05); }
.save-btn { height: 84rpx; line-height: 84rpx; font-size: 30rpx; border-radius: 16rpx; }
</style>
