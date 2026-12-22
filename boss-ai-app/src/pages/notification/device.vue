<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理推送设备</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <template v-else>
      <view class="card status-card" :class="{ on: status.registered }">
        <view class="status-head">
          <text class="status-title">{{ status.registered ? '推送设备已注册' : '推送设备未注册' }}</text>
          <text class="status-badge" :class="{ on: status.registered }">{{ status.registered ? '已开启' : '未开启' }}</text>
        </view>
        <text class="status-desc">{{ appRuntime ? '已登录后自动注册当前设备，用于接收面试 / 沟通 / 系统通知推送' : '当前为 H5 / 浏览器环境，仅展示本地设备信息；推送注册仅支持 App（android / ios）' }}</text>
      </view>

      <view class="card">
        <text class="sec-title">设备信息</text>
        <view class="kv"><text class="k">运行环境</text><text class="v">{{ appRuntime ? 'App 端' : 'H5 / 浏览器' }}</text></view>
        <view class="kv"><text class="k">推送平台</text><text class="v">{{ status.platform || '不支持' }}</text></view>
        <view class="kv"><text class="k">设备标识 deviceId</text><text class="v mono">{{ status.deviceId || '—' }}</text></view>
        <view class="kv"><text class="k">推送客户端 cid</text><text class="v mono">{{ status.cid || '—' }}</text></view>
        <view class="kv"><text class="k">应用版本</text><text class="v">{{ status.appVersion || '—' }}</text></view>
        <view class="kv"><text class="k">通知身份</text><text class="v">{{ roleLabel }}</text></view>
        <view class="kv"><text class="k">最近注册时间</text><text class="v">{{ status.at || '—' }}</text></view>
        <view v-if="status.reason" class="kv"><text class="k">状态说明</text><text class="v warn">{{ status.reason }}</text></view>
      </view>

      <view class="card">
        <text class="sec-title">推送操作</text>
        <view class="btn-row">
          <button type="primary" size="mini" class="op-btn" :disabled="busy" @click="onRegister">
            {{ busy === 'register' ? '注册中...' : '注册当前设备' }}
          </button>
          <button size="mini" class="op-btn ghost" :disabled="busy" @click="onUnregister">
            {{ busy === 'unregister' ? '解绑中...' : '解绑当前设备' }}
          </button>
        </view>
        <text class="muted small mt12">说明：同一账号在同一设备重复注册会更新记录；退出登录时会自动解绑当前设备；更换账号登录后会自动以新身份重新注册。</text>
      </view>

      <view class="card tips-card">
        <text class="sec-title">支持的推送场景</text>
        <text class="muted small">· 新消息与沟通提醒（聊天会话）</text>
        <text class="muted small mt4">· 面试邀约 / 接受 / 拒绝 / 改期提醒</text>
        <text class="muted small mt4">· 投递进展与职位审核结果</text>
        <text class="muted small mt4">· 系统通知与订单支付提醒</text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { getPushStatus, isAppRuntime, registerPush, unregisterPush, type PushStatus } from '@/utils/device'

const store = useUserStore()

const status = ref<PushStatus>(getPushStatus())
const busy = ref<'' | 'register' | 'unregister'>('')

const appRuntime = computed(() => status.value.platform !== '')
const roleLabel = computed(() => (store.isRecruiter ? '招聘者（userRole=2）' : '求职者（userRole=1）'))

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function refreshStatus() {
  status.value = getPushStatus()
}

async function onRegister() {
  if (busy.value) return
  if (!isAppRuntime()) {
    uni.showToast({ title: '仅 App 端支持推送注册（android / ios）', icon: 'none' })
    return
  }
  busy.value = 'register'
  try {
    const s = await registerPush(store.isRecruiter ? 2 : 1)
    status.value = s
    uni.showToast({ title: s.registered ? '推送设备已注册' : s.reason || '注册失败', icon: 'none' })
  } finally {
    busy.value = ''
  }
}

function onUnregister() {
  if (busy.value) return
  if (!isAppRuntime()) {
    uni.showToast({ title: '当前环境不是 App，无需解绑', icon: 'none' })
    return
  }
  uni.showModal({
    title: '解绑推送设备',
    content: '解绑后当前设备将不再接收该账号的推送通知，确认解绑？',
    confirmText: '确认解绑',
    success: async (r) => {
      if (!r.confirm) return
      busy.value = 'unregister'
      try {
        const s = await unregisterPush()
        status.value = s
        uni.showToast({ title: s.reason || '已解绑', icon: 'none' })
      } finally {
        busy.value = ''
      }
    }
  })
}

onShow(async () => {
  if (store.token && !store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
  }
  refreshStatus()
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
.mt12 { margin-top: 16rpx; display: block; line-height: 1.6; }
.status-card { margin-top: 0; }
.status-head { display: flex; justify-content: space-between; align-items: center; }
.status-title { font-size: 32rpx; font-weight: 700; color: #1f2d2f; }
.status-badge { font-size: 22rpx; color: #8fa2a3; background: #f4f4f5; padding: 4rpx 16rpx; border-radius: 8rpx; }
.status-badge.on { color: #67c23a; background: #f0f9eb; }
.status-desc { display: block; margin-top: 14rpx; font-size: 24rpx; color: #8fa2a3; line-height: 1.6; }
.sec-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; margin-bottom: 12rpx; }
.kv { display: flex; justify-content: space-between; align-items: flex-start; gap: 20rpx; padding: 18rpx 0; border-bottom: 1rpx solid #f2f8f8; }
.kv:last-child { border-bottom: none; }
.k { font-size: 26rpx; color: #5f7375; flex-shrink: 0; }
.v { font-size: 25rpx; color: #1f2d2f; text-align: right; word-break: break-all; }
.v.mono { font-family: monospace; font-size: 23rpx; }
.v.warn { color: #e6a23c; }
.btn-row { display: flex; gap: 16rpx; }
.op-btn { flex: 1; height: 76rpx; line-height: 76rpx; font-size: 27rpx; border-radius: 14rpx; margin: 0; }
.op-btn.ghost { background: #f2f8f8; color: #5f7375; }
.tips-card { display: flex; flex-direction: column; gap: 4rpx; }
.tips-card .sec-title { margin-bottom: 8rpx; }
</style>
