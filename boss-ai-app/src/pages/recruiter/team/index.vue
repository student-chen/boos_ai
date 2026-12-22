<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后查看企业团队</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="store.me && !store.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后查看企业团队</text>
    </view>

    <view v-else-if="loading && !team" class="card tip">加载中...</view>

    <view v-else-if="errMsg && !team" class="card tip">
      <text class="tip-title">{{ errMsg }}</text>
      <button type="primary" size="mini" class="mt" @click="load">重试</button>
    </view>

    <template v-else-if="team">
      <view class="hero">
        <view class="hero-top">
          <view class="hero-logo">
            <image v-if="company.logo" :src="company.logo" class="logo-img" mode="aspectFill" />
            <text v-else>{{ (company.shortName || company.name || '企')[0] }}</text>
          </view>
          <view class="hero-info">
            <text class="company-name">{{ company.name || '所属企业' }}</text>
            <view class="hero-meta">
              <text class="verify-tag" :style="{ color: verifyStatusColor(company.verifyStatus), borderColor: verifyStatusColor(company.verifyStatus) }">
                {{ verifyStatusText(company.verifyStatus) }}
              </text>
              <text class="hero-role">我的角色：{{ team.myRoleText || '' }}</text>
            </view>
          </view>
        </view>
        <view v-if="company.shortName || company.address || company.intro" class="hero-extra">
          <text v-if="company.shortName" class="small">简称：{{ company.shortName }}</text>
          <text v-if="company.address" class="small">地址：{{ company.address }}</text>
          <text v-if="company.intro" class="small">{{ company.intro }}</text>
        </view>
      </view>

      <view class="card">
        <view class="sec-head">
          <text class="sec-title">团队成员（{{ team.total ?? members.length }}）</text>
          <button v-if="team.isAdmin" type="primary" size="mini" class="invite-btn" @click="openInvite">邀请成员</button>
        </view>
        <text v-if="!team.isAdmin" class="muted small">仅企业管理员可邀请成员、调整角色或移除成员</text>
        <view v-if="!members.length" class="empty">暂无团队成员</view>
        <view v-for="m in members" :key="m.memberId" class="member-row">
          <view class="avatar">
            <image v-if="m.avatar" :src="m.avatar" class="avatar-img" mode="aspectFill" />
            <text v-else>{{ (m.realName || m.nickname || '员')[0] }}</text>
          </view>
          <view class="m-main">
            <view class="m-head">
              <text class="m-name">{{ m.realName || m.nickname || '成员' }}</text>
              <text class="role-tag" :class="{ admin: m.isAdmin }">{{ m.memberRoleText || teamRoleText(m.memberRole) }}</text>
              <text v-if="m.isSelf" class="self-tag">我</text>
            </view>
            <text class="muted small">{{ memberSub(m) }}</text>
            <text class="muted small">加入于 {{ m.joinedAt || '—' }}</text>
            <view v-if="team.isAdmin && !m.isSelf && !m.isAdmin" class="m-actions">
              <text class="act" @click="openRole(m)">改角色</text>
              <text class="act primary" @click="onTransfer(m)">设为管理员</text>
              <text class="act warn" @click="onRemove(m)">移除</text>
            </view>
          </view>
        </view>
      </view>

      <view class="card tips-card">
        <text class="sec-title">团队说明</text>
        <text class="muted small">1. 仅已注册手机号可被邀请加入团队，被邀请人重新登录后获得招聘者身份。</text>
        <text class="muted small mt4">2. 企业管理员可邀请成员、调整 HR / 面试官角色、移除成员或转让管理员。</text>
        <text class="muted small mt4">3. 移除成员后，该成员将不再归属本企业，其招聘者身份同步失效。</text>
      </view>

      <view v-if="inviteVisible" class="mask" @click="inviteVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">邀请成员加入团队</text>
          <text class="muted small">对方须已注册平台账号；加入后重新登录即可使用招聘者身份</text>
          <input v-model="form.phone" class="sheet-input" type="number" maxlength="11" placeholder="手机号（11 位）" />
          <input v-model="form.realName" class="sheet-input" maxlength="30" placeholder="成员姓名" />
          <input v-model="form.positionTitle" class="sheet-input" maxlength="30" placeholder="职位头衔（选填，如 招聘经理）" />
          <view class="role-chips">
            <text
              v-for="o in TEAM_ROLE_OPTIONS"
              :key="o.value"
              class="role-chip"
              :class="{ on: form.memberRole === o.value }"
              @click="form.memberRole = o.value"
            >{{ o.label }}</text>
          </view>
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn ghost" @click="inviteVisible = false">取消</button>
            <button type="primary" size="mini" class="sheet-btn" :disabled="submitting" @click="submitInvite">
              {{ submitting ? '邀请中...' : '确认邀请' }}
            </button>
          </view>
        </view>
      </view>

      <view v-if="roleVisible" class="mask" @click="roleVisible = false">
        <view class="sheet" @click.stop="noop">
          <text class="sheet-title">调整成员角色</text>
          <text class="muted small">成员：{{ roleTarget && (roleTarget.realName || roleTarget.nickname) || '' }}</text>
          <view class="role-chips">
            <text
              v-for="o in TEAM_ROLE_OPTIONS"
              :key="o.value"
              class="role-chip"
              :class="{ on: roleValue === o.value }"
              @click="roleValue = o.value"
            >{{ o.label }}</text>
          </view>
          <view class="sheet-foot">
            <button size="mini" class="sheet-btn ghost" @click="roleVisible = false">取消</button>
            <button type="primary" size="mini" class="sheet-btn" :disabled="submitting" @click="submitRole">
              {{ submitting ? '保存中...' : '保存' }}
            </button>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { companyApi, TEAM_ROLE_OPTIONS, teamRoleText } from '@/api/company'
import { verifyStatusColor, verifyStatusText } from '@/utils/recruiter'

const store = useUserStore()

const loading = ref(false)
const submitting = ref(false)
const errMsg = ref('')
const team = ref<any>(null)

const inviteVisible = ref(false)
const form = reactive({ phone: '', realName: '', positionTitle: '', memberRole: 2 })

const roleVisible = ref(false)
const roleTarget = ref<any>(null)
const roleValue = ref(2)

const company = computed(() => (team.value && team.value.company) || {})
const members = computed<any[]>(() => (team.value && team.value.members) || [])

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function noop() {}

function memberSub(m: any) {
  return [m.positionTitle || '', m.nickname ? '昵称：' + m.nickname : '', m.phone || ''].filter(Boolean).join(' · ')
}

async function load() {
  if (!store.token) return
  loading.value = true
  errMsg.value = ''
  try {
    team.value = await companyApi.team()
  } catch (e: any) {
    errMsg.value = (e && e.message) || '加载企业团队失败'
  } finally {
    loading.value = false
  }
}

function applyResult(res: any) {
  if (res && res.members) team.value = res
}

function openInvite() {
  form.phone = ''
  form.realName = ''
  form.positionTitle = ''
  form.memberRole = 2
  inviteVisible.value = true
}

async function submitInvite() {
  if (submitting.value) return
  const phone = form.phone.trim()
  if (!/^1[3-9]\d{9}$/.test(phone)) {
    uni.showToast({ title: '请填写正确的 11 位手机号', icon: 'none' })
    return
  }
  const realName = form.realName.trim()
  if (!realName) {
    uni.showToast({ title: '请填写成员姓名', icon: 'none' })
    return
  }
  submitting.value = true
  try {
    const res = await companyApi.invite({
      phone,
      memberRole: form.memberRole,
      realName,
      positionTitle: form.positionTitle.trim() || undefined
    })
    applyResult(res)
    inviteVisible.value = false
    uni.showToast({ title: '邀请成功，对方重新登录后生效', icon: 'none' })
  } catch {
    /* toast 已提示 */
  } finally {
    submitting.value = false
  }
}

function openRole(m: any) {
  roleTarget.value = m
  roleValue.value = Number(m.memberRole) === 3 ? 3 : 2
  roleVisible.value = true
}

async function submitRole() {
  if (submitting.value || !roleTarget.value) return
  submitting.value = true
  try {
    const res = await companyApi.updateRole(String(roleTarget.value.memberId), roleValue.value)
    applyResult(res)
    roleVisible.value = false
    uni.showToast({ title: '角色已更新', icon: 'success' })
  } catch {
    /* toast 已提示 */
  } finally {
    submitting.value = false
  }
}

function onTransfer(m: any) {
  const name = m.realName || m.nickname || '该成员'
  uni.showModal({
    title: '转让企业管理员',
    content: `转让后「${name}」将成为企业管理员，你将成为 HR，确认转让？`,
    confirmText: '确认转让',
    success: async (r) => {
      if (!r.confirm || submitting.value) return
      submitting.value = true
      try {
        const res = await companyApi.transferAdmin(String(m.userId))
        applyResult(res)
        uni.showToast({ title: '管理员已转让', icon: 'success' })
      } catch {
        /* toast 已提示 */
      } finally {
        submitting.value = false
      }
    }
  })
}

function onRemove(m: any) {
  const name = m.realName || m.nickname || '该成员'
  uni.showModal({
    title: '移除成员',
    content: `移除后「${name}」将不再归属本企业，招聘者身份同步失效，确认移除？`,
    confirmText: '确认移除',
    success: async (r) => {
      if (!r.confirm || submitting.value) return
      submitting.value = true
      try {
        const res = await companyApi.removeMember(String(m.memberId))
        applyResult(res)
        uni.showToast({ title: '已移除成员', icon: 'none' })
      } catch {
        /* toast 已提示 */
      } finally {
        submitting.value = false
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
  load()
})

onPullDownRefresh(async () => {
  if (store.token && store.isRecruiter) await load()
  uni.stopPullDownRefresh()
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
.mt4 { margin-top: 8rpx; }
.mt8 { margin-top: 10rpx; }
.hero { background: #0aa59c; color: #fff; border-radius: 16rpx; padding: 32rpx; margin-top: 24rpx; }
.hero-top { display: flex; align-items: center; }
.hero-logo { width: 96rpx; height: 96rpx; border-radius: 20rpx; background: rgba(255, 255, 255, 0.22); display: flex; align-items: center; justify-content: center; font-size: 40rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.logo-img { width: 96rpx; height: 96rpx; }
.hero-info { margin-left: 22rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.company-name { font-size: 34rpx; font-weight: 700; }
.hero-meta { margin-top: 12rpx; display: flex; align-items: center; gap: 14rpx; flex-wrap: wrap; }
.verify-tag { font-size: 21rpx; background: #fff; padding: 2rpx 14rpx; border-radius: 8rpx; border: 1rpx solid #fff; }
.hero-role { font-size: 22rpx; opacity: 0.9; }
.hero-extra { margin-top: 18rpx; background: rgba(255, 255, 255, 0.18); border-radius: 10rpx; padding: 14rpx 18rpx; display: flex; flex-direction: column; gap: 8rpx; }
.sec-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.sec-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.invite-btn { margin: 0; }
.empty { font-size: 25rpx; color: #a8abb2; padding: 16rpx 0; }
.member-row { display: flex; align-items: flex-start; gap: 18rpx; padding: 22rpx 0; border-bottom: 1rpx solid #edf4f4; }
.member-row:last-child { border-bottom: none; }
.avatar { width: 84rpx; height: 84rpx; border-radius: 50%; background: #0aa59c; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 32rpx; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.avatar-img { width: 84rpx; height: 84rpx; }
.m-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.m-head { display: flex; align-items: center; gap: 10rpx; flex-wrap: wrap; }
.m-name { font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.role-tag { font-size: 21rpx; color: #0aa59c; background: #e8f8f7; padding: 2rpx 12rpx; border-radius: 8rpx; }
.role-tag.admin { color: #e6a23c; background: #fdf6ec; }
.self-tag { font-size: 21rpx; color: #67c23a; background: #f0f9eb; padding: 2rpx 12rpx; border-radius: 8rpx; }
.m-actions { margin-top: 10rpx; display: flex; gap: 12rpx; flex-wrap: wrap; }
.act { font-size: 23rpx; color: #0aa59c; background: #e8f8f7; padding: 8rpx 22rpx; border-radius: 22rpx; }
.act.primary { color: #fff; background: #0aa59c; }
.act.warn { color: #f56c6c; background: #fef0f0; }
.tips-card { display: flex; flex-direction: column; gap: 6rpx; }
.tips-card .sec-title { margin-bottom: 8rpx; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: flex-end; z-index: 99; }
.sheet { width: 100%; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx 28rpx 48rpx; box-sizing: border-box; display: flex; flex-direction: column; gap: 20rpx; }
.sheet-title { font-size: 32rpx; font-weight: 600; color: #1f2d2f; }
.sheet-input { border: 1rpx solid #e4e7ed; border-radius: 12rpx; padding: 0 20rpx; font-size: 27rpx; height: 76rpx; box-sizing: border-box; }
.role-chips { display: flex; gap: 16rpx; }
.role-chip { font-size: 26rpx; color: #5f7375; background: #f2f8f8; padding: 14rpx 36rpx; border-radius: 12rpx; }
.role-chip.on { color: #0aa59c; background: #e8f8f7; font-weight: 600; }
.sheet-foot { display: flex; gap: 16rpx; }
.sheet-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 28rpx; border-radius: 14rpx; margin: 0; }
.sheet-btn.ghost { background: #f2f8f8; color: #5f7375; }
</style>
