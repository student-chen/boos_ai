<template>
  <view class="page">
    <view class="hero">
      <view class="hero-glow glow-a"></view>
      <view class="hero-glow glow-b"></view>
      <view class="hero-inner">
        <view class="profile" :class="{ guest: !store.isLogin }">
          <view class="avatar" @click="onAvatar">
            <image v-if="store.me?.avatar" class="avatar-img" :src="store.me.avatar" mode="aspectFill" />
            <text v-else>{{ (store.me?.nickname || '游')[0] }}</text>
            <view v-if="store.isLogin" class="avatar-badge">换头像</view>
          </view>
          <view class="info">
            <text class="name">{{ store.isLogin ? store.me?.nickname || '用户' : '未登录' }}</text>
            <text class="phone">{{ store.isLogin ? store.me?.phone : '登录后查看个人信息' }}</text>
            <view v-if="store.isLogin" class="tags">
              <text v-for="r in store.me?.roles || []" :key="r" class="tag">{{ r === 'RECRUITER' ? '招聘者' : '求职者' }}</text>
            </view>
            <view v-else class="tags">
              <text class="tag">登录后开启求职之旅</text>
            </view>
          </view>
        </view>

        <view v-if="!store.isLogin" class="login-btn" @click="goLogin">
          <text>立即登录 / 注册</text>
          <text class="arrow">›</text>
        </view>

        <view v-else class="stats">
          <view class="stat">
            <text class="sv">{{ chat.totalUnread || 0 }}</text>
            <text class="sl">未读消息</text>
          </view>
          <view class="stat-sep"></view>
          <view class="stat">
            <text class="sv">{{ notice.total || 0 }}</text>
            <text class="sl">未读通知</text>
          </view>
          <view class="stat-sep"></view>
          <view class="stat">
            <text class="sv">{{ store.me?.realNameStatus === 1 ? '已实名' : '未实名' }}</text>
            <text class="sl">实名状态</text>
          </view>
        </view>
      </view>
    </view>

    <view class="content">
      <view v-if="!store.isLogin" class="guest-card">
        <view class="guest-row">
          <view class="guest-dot">职</view>
          <view class="guest-text">
            <text class="guest-title">海量真实职位</text>
            <text class="guest-sub">覆盖多城市、多行业，精准匹配心仪岗位</text>
          </view>
        </view>
        <view class="guest-row">
          <view class="guest-dot">聊</view>
          <view class="guest-text">
            <text class="guest-title">与招聘者直接沟通</text>
            <text class="guest-sub">在线开聊、交换联系方式，求职进展实时掌握</text>
          </view>
        </view>
      </view>

      <template v-else>
        <view class="base-card">
          <view class="item">
            <text class="it">用户编号</text>
            <text class="muted">{{ store.me?.userNo }}</text>
          </view>
          <view class="item">
            <text class="it">实名状态</text>
            <text class="muted">{{ store.me?.realNameStatus === 1 ? '已实名' : '未实名' }}</text>
          </view>
          <view v-if="store.isRecruiter" class="item">
            <text class="it">所属企业</text>
            <text class="muted">{{ store.me?.company?.name || '尚未绑定' }}</text>
          </view>
        </view>

        <template v-if="store.isRecruiter">
          <view class="group-title">招聘管理</view>
          <view class="card">
            <view class="item" @click="goWorkbench"><text class="it">招聘者工作台</text><text class="muted">招聘概览与待处理 ›</text></view>
            <view class="item" @click="goCompanyProfile"><text class="it">企业信息与认证</text><text class="muted">{{ verifyText }} ›</text></view>
            <view class="item" @click="goRecruiterCard"><text class="it">招聘者名片</text><text class="muted">姓名 / 头衔 / 邮箱 ›</text></view>
            <view class="item" @click="goRecruiterJobs"><text class="it">职位管理</text><text class="muted">发布 / 上下线 / 刷新 ›</text></view>
            <view class="item" @click="goRecruiterCandidates"><text class="it">候选人</text><text class="muted">投递筛选与跟进 ›</text></view>
            <view class="item" @click="goRecruiterInterviews"><text class="it">面试管理</text><text class="muted">发起 / 改期 / 反馈 ›</text></view>
            <view class="item" @click="goTalent"><text class="it">人才搜索</text><text class="muted">搜索 / 推荐 / 高级筛选 ›</text></view>
            <view class="item" @click="goRecruitFavorites"><text class="it">候选人收藏</text><text class="muted">备注标签管理 ›</text></view>
            <view class="item" @click="goTeam"><text class="it">企业团队</text><text class="muted">成员 / 角色 / 管理员 ›</text></view>
            <view class="item" @click="goAnalytics"><text class="it">招聘数据</text><text class="muted">漏斗与职位转化 ›</text></view>
          </view>
        </template>

        <view class="group-title">求职服务</view>
        <view class="card">
          <view class="item" @click="goResume"><text class="it">我的在线简历</text><text class="muted">完善资料 · 预览 · 附件 ›</text></view>
        </view>

        <view class="group-title">消息与通知</view>
        <view class="card">
          <view class="item" @click="goMessages"><text class="it">我的消息</text><text class="muted">{{ chat.totalUnread > 0 ? chat.totalUnread + ' 条未读 ›' : '查看 ›' }}</text></view>
          <view class="item" @click="goNotice"><text class="it">站内通知</text><text class="muted">{{ notice.total > 0 ? notice.total + ' 条未读 ›' : '查看 ›' }}</text></view>
          <view class="item" @click="goDevice"><text class="it">推送设备</text><text class="muted">设备注册 / 解绑 ›</text></view>
        </view>

        <view class="group-title">求职记录</view>
        <view class="card">
          <view class="item" @click="goApplications"><text class="it">求职进展</text><text class="muted">投递与面试记录 ›</text></view>
          <view class="item" @click="goInterviews"><text class="it">面试日程</text><text class="muted">查看 ›</text></view>
          <view class="item" @click="goFavorites"><text class="it">我的收藏与浏览历史</text><text class="muted">查看 ›</text></view>
        </view>

        <view class="group-title">会员与资产</view>
        <view class="card">
          <view class="item" @click="goVip"><text class="it">{{ store.isRecruiter ? '套餐与资产' : '会员中心' }}</text><text class="muted">{{ store.isRecruiter ? '套餐 / 直豆 / 权益 ›' : '开通 VIP 享更多权益 ›' }}</text></view>
          <view class="item" @click="goOrders"><text class="it">我的订单</text><text class="muted">查看 ›</text></view>
          <view class="item" @click="goAssets"><text class="it">资产流水</text><text class="muted">查看 ›</text></view>
        </view>

        <view class="group-title">账号与设置</view>
        <view class="card">
          <view class="item" @click="goAccountSettings"><text class="it">账号设置</text><text class="muted">隐私 / 通知 / 屏蔽企业 ›</text></view>
          <view class="item" @click="goSecurity"><text class="it">账号与安全</text><text class="muted">密码 / 注销 ›</text></view>
          <view class="item" @click="goRealName"><text class="it">实名认证</text><text class="muted">{{ store.me?.realNameStatus === 1 ? '已实名 ›' : '去实名 ›' }}</text></view>
          <view class="item" @click="goFeedback"><text class="it">意见反馈</text><text class="muted">问题与建议 ›</text></view>
          <view class="item" @click="goHelp"><text class="it">帮助中心</text><text class="muted">常见问题 ›</text></view>
          <view class="item" @click="goArticles"><text class="it">职场资讯</text><text class="muted">资讯 / 指南 / 政策 ›</text></view>
          <view class="item" @click="goAbout"><text class="it">关于我们</text><text class="muted">版本 / 协议 ›</text></view>
        </view>

        <view class="actions">
          <button class="logout-btn" type="warn" @click="onLogout">退出登录</button>
        </view>
      </template>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { useChatStore } from '@/stores/chat'
import { useNoticeStore } from '@/stores/notice'
import { authApi } from '@/api/auth'
import { uploadFile } from '@/utils/upload'
import { verifyStatusText } from '@/utils/recruiter'

const store = useUserStore()
const chat = useChatStore()
const notice = useNoticeStore()
const avatarUploading = ref(false)
const verifyText = computed(() => verifyStatusText(store.me?.company?.verifyStatus))

onShow(async () => {
  if (store.token && !store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
  }
  if (store.token) {
    chat.refreshUnread()
    notice.refresh()
  }
})

function onAvatar() {
  if (!store.isLogin) {
    goLogin()
    return
  }
  if (avatarUploading.value) return
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: async (res: any) => {
      const rawPath = String(res?.tempFilePaths?.[0] || '')
      if (!rawPath) return
      const file = res?.tempFiles?.[0] || {}
      const base = String(file.name || rawPath.split('?')[0].split('/').pop() || '')
      const ext = base.indexOf('.') >= 0 ? (base.split('.').pop() || '').toLowerCase() : 'jpg'
      if (['jpg', 'jpeg', 'png', 'webp'].indexOf(ext) < 0) {
        uni.showToast({ title: '头像仅支持 jpg / png / webp 图片', icon: 'none' })
        return
      }
      const size = Number(file.size) || 0
      if (size > 2 * 1024 * 1024) {
        uni.showToast({ title: '头像大小需在 2MB 以内', icon: 'none' })
        return
      }
      avatarUploading.value = true
      uni.showLoading({ title: '上传中...' })
      let shown = false
      try {
        const up = await uploadFile(rawPath, 'avatar')
        if (!up.url) {
          uni.showToast({ title: '头像上传失败，未获取到访问地址', icon: 'none' })
          shown = true
          return
        }
        await authApi.updateMe({ avatar: up.url })
        await store.fetchMe()
        shown = true
        uni.showToast({ title: '头像已更新', icon: 'success' })
      } catch {
        /* 已 toast */
      } finally {
        if (!shown) uni.hideLoading()
        avatarUploading.value = false
      }
    }
  })
}

function goWorkbench() {
  uni.navigateTo({ url: '/pages/recruiter/workbench/index' })
}
function goRecruiterJobs() {
  uni.navigateTo({ url: '/pages/recruiter/jobs/index' })
}
function goRecruiterCandidates() {
  uni.navigateTo({ url: '/pages/recruiter/candidates/index' })
}
function goRecruiterInterviews() {
  uni.navigateTo({ url: '/pages/recruiter/interviews/index' })
}
function goTalent() {
  uni.navigateTo({ url: '/pages/recruiter/talent/index' })
}
function goRecruitFavorites() {
  uni.navigateTo({ url: '/pages/recruiter/favorites/index' })
}
function goTeam() {
  uni.navigateTo({ url: '/pages/recruiter/team/index' })
}
function goAnalytics() {
  uni.navigateTo({ url: '/pages/recruiter/analytics/index' })
}
function goDevice() {
  uni.navigateTo({ url: '/pages/notification/device' })
}
function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goMessages() {
  uni.switchTab({ url: '/pages/message/message' })
}
function goNotice() {
  uni.navigateTo({ url: '/pages/notification/notification' })
}
function goApplications() {
  uni.navigateTo({ url: '/pages/progress/applications' })
}
function goInterviews() {
  uni.navigateTo({ url: '/pages/progress/interviews' })
}
function goResume() {
  uni.navigateTo({ url: '/pages/resume/index/index' })
}
function goFavorites() {
  uni.navigateTo({ url: '/pages/favorites/favorites' })
}
function goVip() {
  uni.navigateTo({ url: '/pages/vip/index' })
}
function goOrders() {
  uni.navigateTo({ url: '/pages/vip/orders' })
}
function goAssets() {
  uni.navigateTo({ url: '/pages/vip/assets' })
}
function goCompanyProfile() {
  uni.navigateTo({ url: '/pages/recruiter/company/index' })
}
function goRecruiterCard() {
  uni.navigateTo({ url: '/pages/recruiter/settings' })
}
function goAccountSettings() {
  uni.navigateTo({ url: '/pages/account/settings' })
}
function goSecurity() {
  uni.navigateTo({ url: '/pages/account/security' })
}
function goRealName() {
  uni.navigateTo({ url: '/pages/account/realname' })
}
function goFeedback() {
  uni.navigateTo({ url: '/pages/account/feedback' })
}
function goHelp() {
  uni.navigateTo({ url: '/pages/content/help' })
}
function goArticles() {
  uni.navigateTo({ url: '/pages/content/articles' })
}
function goAbout() {
  uni.navigateTo({ url: '/pages/account/about' })
}

async function onLogout() {
  await store.logout()
  uni.showToast({ title: '已退出登录', icon: 'none' })
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  padding-bottom: 48rpx;
  background: #f2f6f7;
}

.hero {
  position: relative;
  overflow: hidden;
  padding: 36rpx 28rpx 104rpx;
  background: linear-gradient(160deg, #062f37 0%, #0a4f56 48%, #0b9a92 100%);
}
.hero-glow {
  position: absolute;
  border-radius: 50%;
  background: rgba(53, 214, 201, 0.22);
  filter: blur(6rpx);
}
.glow-a { top: -120rpx; right: -100rpx; width: 340rpx; height: 340rpx; }
.glow-b { bottom: -160rpx; left: -120rpx; width: 320rpx; height: 320rpx; background: rgba(255, 255, 255, 0.08); }
.hero-inner { position: relative; z-index: 1; }

.profile { display: flex; align-items: center; }
.avatar {
  position: relative;
  width: 128rpx;
  height: 128rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  border: 4rpx solid rgba(255, 255, 255, 0.35);
  box-shadow: 0 12rpx 28rpx rgba(2, 28, 32, 0.28);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 48rpx;
  font-weight: 700;
  margin-right: 26rpx;
  overflow: hidden;
  flex-shrink: 0;
}
.avatar-img { width: 100%; height: 100%; }
.avatar-badge {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  line-height: 34rpx;
  font-size: 18rpx;
  font-weight: 400;
  text-align: center;
  color: #fff;
  background: rgba(0, 0, 0, 0.48);
}
.info { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.name { font-size: 38rpx; font-weight: 700; color: #fff; }
.phone { margin-top: 8rpx; color: rgba(255, 255, 255, 0.72); font-size: 25rpx; }
.tags { margin-top: 14rpx; display: flex; gap: 12rpx; flex-wrap: wrap; }
.tag {
  background: rgba(255, 255, 255, 0.16);
  border: 1rpx solid rgba(255, 255, 255, 0.22);
  color: #eafffd;
  font-size: 21rpx;
  padding: 5rpx 16rpx;
  border-radius: 999rpx;
}

.login-btn {
  margin-top: 34rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24rpx 30rpx;
  border-radius: 20rpx;
  background: #fff;
  color: #07857f;
  font-size: 29rpx;
  font-weight: 600;
  box-shadow: 0 12rpx 28rpx rgba(2, 28, 32, 0.22);
}
.login-btn .arrow { font-size: 34rpx; color: #0aa59c; line-height: 1; }

.stats {
  margin-top: 34rpx;
  display: flex;
  align-items: center;
  padding: 22rpx 0;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.12);
  border: 1rpx solid rgba(255, 255, 255, 0.16);
}
.stat { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 4rpx; }
.stat-sep { width: 1rpx; height: 48rpx; background: rgba(255, 255, 255, 0.18); }
.sv { font-size: 32rpx; font-weight: 700; color: #fff; }
.sl { font-size: 21rpx; color: rgba(255, 255, 255, 0.68); }

.content { position: relative; z-index: 2; margin-top: -64rpx; padding: 0 24rpx; }

.base-card,
.card {
  background: #fff;
  border-radius: 24rpx;
  border: 1rpx solid #edf4f4;
  box-shadow: 0 12rpx 32rpx rgba(9, 58, 62, 0.06);
  overflow: hidden;
}
.base-card { padding: 6rpx 28rpx; }
.card { padding: 6rpx 28rpx; }

.group-title {
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin: 30rpx 8rpx 14rpx;
  font-size: 25rpx;
  font-weight: 600;
  color: #7d9294;
  letter-spacing: 1rpx;
}
.group-title::before {
  content: '';
  width: 6rpx;
  height: 24rpx;
  border-radius: 4rpx;
  background: linear-gradient(180deg, #35d6c9 0%, #0aa59c 100%);
}

.item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16rpx;
  padding: 27rpx 0;
  border-bottom: 1rpx solid #eef5f5;
  font-size: 28rpx;
  color: #1f2d2f;
}
.item:last-of-type { border-bottom: none; }
.item:active { background: #f7fbfb; }
.it { font-weight: 500; color: #1f2d2f; }
.muted {
  color: #8fa2a3;
  font-size: 24rpx;
  text-align: right;
  max-width: 62%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.guest-card {
  background: #fff;
  border-radius: 24rpx;
  border: 1rpx solid #edf4f4;
  box-shadow: 0 12rpx 32rpx rgba(9, 58, 62, 0.06);
  padding: 12rpx 28rpx;
}
.guest-row { display: flex; align-items: center; gap: 22rpx; padding: 26rpx 0; border-bottom: 1rpx solid #eef5f5; }
.guest-row:last-child { border-bottom: none; }
.guest-dot {
  width: 64rpx;
  height: 64rpx;
  border-radius: 18rpx;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e8f8f7 0%, #d5f1ef 100%);
  color: #07857f;
  font-size: 28rpx;
  font-weight: 700;
}
.guest-text { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.guest-title { font-size: 28rpx; font-weight: 600; color: #143336; }
.guest-sub { font-size: 23rpx; color: #8fa2a3; }

.actions { margin-top: 40rpx; padding: 0 4rpx; }
.logout-btn {
  width: 100%;
  border-radius: 20rpx;
  font-size: 30rpx;
  line-height: 88rpx;
  background: #fff !important;
  color: #e88012 !important;
  border: 1rpx solid #f2d3b1 !important;
  box-shadow: 0 10rpx 26rpx rgba(9, 58, 62, 0.05);
}
.logout-btn::after { border: none; }
</style>
