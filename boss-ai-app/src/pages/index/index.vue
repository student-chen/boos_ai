<template>
  <view class="home">
    <view class="hero">
      <view class="hero-glow glow-a"></view>
      <view class="hero-glow glow-b"></view>
      <view class="hero-top">
        <view class="brand">
          <view class="brand-logo"><text class="brand-letter">B</text></view>
          <view class="brand-text">
            <text class="brand-name">BOSS AI 直聘</text>
            <text class="brand-slogan">智能招聘 · 直聊机会</text>
          </view>
        </view>
        <view v-if="store.isLogin" class="user-chip">
          <text>{{ store.roleText }}</text>
        </view>
        <view v-else class="login-chip" @click="goLogin">
          <text>登录 / 注册</text>
        </view>
      </view>

      <view class="hero-main">
        <text class="hero-title">好工作，直接聊</text>
        <text class="hero-sub">
          {{ store.isLogin ? `你好，${store.me?.nickname || '用户'}，发现更适合你的机会` : '登录后体验完整求职 / 招聘服务' }}
        </text>
      </view>

      <view class="search-box">
        <view class="search-icon"></view>
        <input
          v-model="keyword"
          class="search-input"
          placeholder="搜索职位 / 公司"
          confirm-type="search"
          @confirm="doSearch"
        />
        <view class="search-btn" @click="doSearch"><text>搜索</text></view>
      </view>

      <view v-if="hotCats.length" class="hot-cats">
        <text class="hot-label">热门</text>
        <view v-for="c in hotCats" :key="c.id" class="hot-chip" @click="goCategory(c)">
          <text>{{ c.name }}</text>
        </view>
      </view>
      <view v-else class="hero-chips">
        <text class="hero-chip">智能推荐</text>
        <text class="hero-chip">直聊 HR</text>
        <text class="hero-chip">进度追踪</text>
      </view>
    </view>

    <view class="content">
      <view v-if="!store.isLogin" class="guest-card">
        <view class="guest-info">
          <text class="guest-title">登录后解锁完整服务</text>
          <text class="guest-desc">在线简历、职位收藏、投递进展与直聊招聘者</text>
        </view>
        <view class="guest-btn" @click="goLogin"><text>立即登录</text></view>
      </view>

      <view v-if="store.isRecruiter" class="section recruiter-panel">
        <view class="section-head">
          <view class="section-head-left">
            <text class="section-title">招聘管理</text>
            <text class="section-sub">高效发布职位，连接合适人才</text>
          </view>
          <text class="section-more" @click="goWorkbench">进入工作台 →</text>
        </view>
        <view class="recruiter-grid">
          <view class="recruiter-main" @click="goWorkbench">
            <view class="rm-top">
              <view class="rm-glyph"><text>招</text></view>
              <text class="rm-tag">工作台</text>
            </view>
            <text class="rm-title">招聘工作台</text>
            <text class="rm-desc">职位 / 候选人 / 面试</text>
          </view>
          <view class="recruiter-side">
            <view class="recruiter-mini" @click="goTalent">
              <view class="rm-glyph soft"><text>才</text></view>
              <view class="rm-mini-info">
                <text class="rm-mini-title">人才搜索</text>
                <text class="rm-mini-desc">搜索 / 推荐 / 收藏</text>
              </view>
            </view>
            <view class="recruiter-mini" @click="goCompanyProfile">
              <view class="rm-glyph warm"><text>企</text></view>
              <view class="rm-mini-info">
                <text class="rm-mini-title">企业信息与认证</text>
                <text class="rm-mini-desc">资料 / 认证 / 审核</text>
              </view>
            </view>
          </view>
        </view>
      </view>

      <view class="section">
        <view class="section-head">
          <view class="section-head-left">
            <text class="section-title">热门职位</text>
            <text class="section-sub">精选在招岗位，直接和招聘者沟通</text>
          </view>
          <text class="section-more" @click="goJobs">全部职位 →</text>
        </view>

        <view v-if="jobsLoading" class="job-skeleton">
          <view class="sk-line w50"></view>
          <view class="sk-line w70"></view>
          <view class="sk-line w40"></view>
        </view>

        <view v-else-if="hotJobs.length">
          <view v-for="job in hotJobs" :key="job.id" class="job-card" @click="goJobDetail(job.id)">
            <view class="job-top">
              <view class="job-title-wrap">
                <text class="job-title">{{ job.title }}</text>
                <text v-if="job.urgentUntil" class="job-flag urgent">急招</text>
                <text v-if="job.topUntil" class="job-flag top">置顶</text>
              </view>
              <text class="job-salary">{{ salaryText(job) }}</text>
            </view>
            <view class="job-meta">
              <text>{{ cityName(job.cityCode) }}</text>
              <text v-if="job.businessArea">{{ job.businessArea }}</text>
              <text>{{ expText(job.experienceCode) }}</text>
              <text>{{ degreeText(job.degreeCode) }}</text>
            </view>
            <view class="job-company">
              <view class="company-logo"><text>{{ (job.companyShortName || job.companyName || '企').slice(0, 1) }}</text></view>
              <text class="company-name">{{ job.companyName }}</text>
              <text v-if="job.categoryName" class="job-cat">{{ job.categoryName }}</text>
            </view>
            <view v-if="job.benefits.length" class="job-benefits">
              <text v-for="b in job.benefits.slice(0, 4)" :key="b" class="benefit-tag">{{ b }}</text>
            </view>
            <view class="job-foot">
              <text class="job-hint">招聘者在线 · 可直接沟通</text>
              <text class="job-more">查看详情 →</text>
            </view>
          </view>
        </view>

        <view v-else class="job-empty" @click="goJobs">
          <text class="empty-title">暂无在招职位</text>
          <text class="empty-desc">职位持续上新中，先去职位大厅看看</text>
        </view>
      </view>

      <view class="section">
        <view class="section-head">
          <view class="section-head-left">
            <text class="section-title">常用服务</text>
            <text class="section-sub">求职与招聘全流程，一站式搞定</text>
          </view>
        </view>
        <view class="service-grid">
          <view v-for="item in serviceEntries" :key="item.key" class="service-card" @click="item.action()">
            <view class="service-icon" :class="'tone-' + item.tone">
              <text>{{ item.glyph }}</text>
              <view v-if="item.badge && item.badge > 0" class="service-badge">
                <text>{{ item.badge > 99 ? '99+' : item.badge }}</text>
              </view>
            </view>
            <text class="service-title">{{ item.title }}</text>
            <text class="service-desc">{{ item.desc }}</text>
          </view>
        </view>
      </view>

      <view class="bottom-tip">
        <text>安全招聘 · 真实职位 · 隐私保护</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { jobApi, salaryText, expText, degreeText, cityName } from '@/api/job'
import { useUserStore } from '@/stores/user'
import { useNoticeStore } from '@/stores/notice'

const store = useUserStore()
const notice = useNoticeStore()

const keyword = ref('')
const hotJobs = ref<any[]>([])
const jobsLoading = ref(false)
const hotCats = ref<any[]>([])

const serviceEntries = computed(() => [
  { key: 'jobs', title: '职位推荐', desc: '查看在招职位', glyph: '职', tone: 'teal', badge: 0, action: goJobs },
  { key: 'search', title: '搜索职位', desc: '按关键词 / 城市查找', glyph: '搜', tone: 'blue', badge: 0, action: goJobs },
  { key: 'favorites', title: '我的收藏', desc: '收藏职位与浏览历史', glyph: '藏', tone: 'orange', badge: 0, action: goFavorites },
  { key: 'messages', title: '沟通消息', desc: '会话列表 · 实时聊天', glyph: '聊', tone: 'blue', badge: 0, action: goMessages },
  { key: 'applications', title: '求职进展', desc: '投递记录 · 状态时间线', glyph: '投', tone: 'green', badge: 0, action: goApplications },
  { key: 'interviews', title: '面试日程', desc: '接受 / 拒绝 / 改期', glyph: '面', tone: 'purple', badge: 0, action: goInterviews },
  {
    key: 'notice',
    title: '站内通知',
    desc: notice.total > 0 ? `${notice.total} 条未读` : '系统 · 求职 · 面试',
    glyph: '知',
    tone: 'rose',
    badge: notice.total,
    action: goNotice
  },
  { key: 'vip', title: '会员与套餐', desc: 'VIP / 直豆 / 道具卡', glyph: '会', tone: 'gold', badge: 0, action: goVip },
  { key: 'resume', title: '在线简历', desc: '完善资料 · 预览 · 附件', glyph: '简', tone: 'teal', badge: 0, action: goResume },
  { key: 'orders', title: '我的订单', desc: '订单记录 / 继续支付', glyph: '单', tone: 'slate', badge: 0, action: goOrders },
  { key: 'articles', title: '职场资讯', desc: '资讯 / 指南 / 政策', glyph: '讯', tone: 'green', badge: 0, action: goArticles },
  { key: 'help', title: '帮助中心', desc: '常见问题解答', glyph: '助', tone: 'amber', badge: 0, action: goHelp }
])

onShow(async () => {
  if (store.token && !store.me) {
    try {
      await store.fetchMe()
    } catch {
      /* token 失效时 request 层会清理 */
    }
  }
  if (store.token) notice.refresh()
  loadHomeData()
})

async function loadHomeData() {
  const firstLoad = !hotJobs.value.length
  if (firstLoad) jobsLoading.value = true
  try {
    const res: any = await jobApi.jobs({ pageNum: 1, pageSize: 3 })
    const list = (res && res.list) || []
    hotJobs.value = list.map((job: any) => ({
      ...job,
      benefits: Array.isArray(job.benefits) ? job.benefits : []
    }))
  } catch {
    if (firstLoad) hotJobs.value = []
  } finally {
    if (firstLoad) jobsLoading.value = false
  }
  if (!hotCats.value.length) {
    try {
      const tree: any = await jobApi.categoriesTree()
      const groups = Array.isArray(tree) ? tree : []
      const out: any[] = []
      for (const group of groups) {
        const children = (group.children || []).filter((c: any) => c && c.id && c.name)
        for (const c of children.slice(0, 2)) {
          if (out.length >= 4) break
          out.push({ id: c.id, name: c.name })
        }
        if (out.length >= 4) break
      }
      if (!out.length) {
        for (const g of groups) {
          if (out.length >= 4) break
          if (g && g.id && g.name) out.push({ id: g.id, name: g.name })
        }
      }
      hotCats.value = out
    } catch {
      hotCats.value = []
    }
  }
}

function doSearch() {
  const k = keyword.value.trim()
  uni.navigateTo({ url: k ? `/pages/jobs/jobs?keyword=${encodeURIComponent(k)}` : '/pages/jobs/jobs' })
}
function goCategory(c: any) {
  uni.navigateTo({ url: `/pages/jobs/jobs?categoryId=${encodeURIComponent(String(c.id))}` })
}
function goJobDetail(id: string) {
  uni.navigateTo({ url: `/pages/jobs/detail?id=${id}` })
}
function goWorkbench() {
  uni.navigateTo({ url: '/pages/recruiter/workbench/index' })
}
function goTalent() {
  uni.navigateTo({ url: '/pages/recruiter/talent/index' })
}
function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}
function goJobs() {
  uni.navigateTo({ url: '/pages/jobs/jobs' })
}
function goFavorites() {
  uni.navigateTo({ url: '/pages/favorites/favorites' })
}
function goMessages() {
  uni.switchTab({ url: '/pages/message/message' })
}
function goApplications() {
  uni.navigateTo({ url: '/pages/progress/applications' })
}
function goInterviews() {
  uni.navigateTo({ url: '/pages/progress/interviews' })
}
function goNotice() {
  uni.navigateTo({ url: '/pages/notification/notification' })
}
function goVip() {
  uni.navigateTo({ url: '/pages/vip/index' })
}
function goResume() {
  uni.navigateTo({ url: '/pages/resume/index/index' })
}
function goOrders() {
  uni.navigateTo({ url: '/pages/vip/orders' })
}
function goCompanyProfile() {
  uni.navigateTo({ url: '/pages/recruiter/company/index' })
}
function goArticles() {
  uni.navigateTo({ url: '/pages/content/articles' })
}
function goHelp() {
  uni.navigateTo({ url: '/pages/content/help' })
}
</script>

<style scoped>
.home {
  min-height: 100vh;
  padding-bottom: 30rpx;
  box-sizing: border-box;
  background: #f3f8f8;
  color: #173638;
  font-family: 'PingFang SC', 'Microsoft YaHei', sans-serif;
}
.hero {
  position: relative;
  overflow: hidden;
  padding: 28rpx 32rpx 92rpx;
  background: linear-gradient(160deg, #062f37 0%, #0a4f56 48%, #0b9a92 100%);
  box-sizing: border-box;
}
.hero-glow {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.glow-a {
  width: 360rpx;
  height: 360rpx;
  top: -150rpx;
  right: -120rpx;
  background: radial-gradient(circle, rgba(72, 225, 210, 0.36) 0%, rgba(72, 225, 210, 0) 70%);
}
.glow-b {
  width: 300rpx;
  height: 300rpx;
  left: -140rpx;
  bottom: -150rpx;
  background: radial-gradient(circle, rgba(255, 183, 77, 0.18) 0%, rgba(255, 183, 77, 0) 70%);
}
.hero-top,
.hero-main,
.search-box,
.hot-cats,
.hero-chips {
  position: relative;
  z-index: 1;
}
.hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.brand {
  display: flex;
  align-items: center;
  min-width: 0;
}
.brand-logo {
  width: 66rpx;
  height: 66rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  box-shadow: 0 10rpx 24rpx rgba(2, 24, 28, 0.32), inset 0 2rpx 0 rgba(255, 255, 255, 0.35);
}
.brand-letter {
  color: #ffffff;
  font-size: 36rpx;
  font-weight: 800;
  font-style: italic;
  line-height: 1;
}
.brand-text {
  margin-left: 16rpx;
  display: flex;
  flex-direction: column;
}
.brand-name {
  color: #ffffff;
  font-size: 29rpx;
  font-weight: 700;
  letter-spacing: 1rpx;
  line-height: 1.3;
}
.brand-slogan {
  margin-top: 4rpx;
  color: rgba(255, 255, 255, 0.64);
  font-size: 19rpx;
  letter-spacing: 1rpx;
  line-height: 1.4;
}
.user-chip,
.login-chip {
  flex-shrink: 0;
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  border: 2rpx solid rgba(255, 255, 255, 0.2);
  background: rgba(255, 255, 255, 0.12);
  color: #ffffff;
  font-size: 22rpx;
  font-weight: 600;
  line-height: 1.3;
}
.login-chip {
  border-color: rgba(94, 240, 223, 0.45);
  background: rgba(94, 240, 223, 0.16);
  color: #c4fbf5;
}
.hero-main {
  margin-top: 34rpx;
  display: flex;
  flex-direction: column;
}
.hero-title {
  display: block;
  color: #ffffff;
  font-size: 50rpx;
  font-weight: 800;
  letter-spacing: 2rpx;
  line-height: 1.25;
}
.hero-sub {
  display: block;
  margin-top: 12rpx;
  color: rgba(255, 255, 255, 0.76);
  font-size: 24rpx;
  line-height: 1.6;
}
.search-box {
  display: flex;
  align-items: center;
  height: 88rpx;
  margin-top: 28rpx;
  padding: 0 12rpx 0 24rpx;
  border-radius: 24rpx;
  background: #ffffff;
  box-shadow: 0 16rpx 36rpx rgba(2, 24, 28, 0.26);
  box-sizing: border-box;
}
.search-icon {
  position: relative;
  width: 24rpx;
  height: 24rpx;
  border: 4rpx solid #8aa3a4;
  border-radius: 50%;
  flex-shrink: 0;
}
.search-icon::after {
  content: '';
  position: absolute;
  right: -8rpx;
  bottom: -6rpx;
  width: 10rpx;
  height: 4rpx;
  border-radius: 4rpx;
  background: #8aa3a4;
  transform: rotate(45deg);
}
.search-input {
  flex: 1;
  min-width: 0;
  height: 80rpx;
  margin-left: 16rpx;
  padding: 0;
  color: #173638;
  font-size: 27rpx;
  line-height: 80rpx;
}
.search-btn {
  flex-shrink: 0;
  height: 64rpx;
  padding: 0 28rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 16rpx;
  background: linear-gradient(135deg, #12b5aa 0%, #078f88 100%);
  box-shadow: 0 8rpx 16rpx rgba(10, 165, 156, 0.24);
}
.search-btn text {
  color: #ffffff;
  font-size: 25rpx;
  font-weight: 700;
  line-height: 1;
}
.hot-cats,
.hero-chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  margin-top: 22rpx;
}
.hot-label {
  margin-right: 14rpx;
  color: rgba(255, 255, 255, 0.56);
  font-size: 21rpx;
}
.hot-chip,
.hero-chip {
  margin: 0 12rpx 8rpx 0;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  border: 2rpx solid rgba(255, 255, 255, 0.16);
  background: rgba(255, 255, 255, 0.11);
  color: rgba(255, 255, 255, 0.92);
  font-size: 21rpx;
  line-height: 1.3;
}

.content {
  position: relative;
  z-index: 2;
  margin-top: -54rpx;
  padding: 0 24rpx;
}
.guest-card {
  display: flex;
  align-items: center;
  margin-bottom: 24rpx;
  padding: 26rpx 24rpx;
  border-radius: 26rpx;
  border: 2rpx solid #d7f0ec;
  background: linear-gradient(135deg, #ffffff 0%, #eefbf9 100%);
  box-shadow: 0 12rpx 32rpx rgba(11, 59, 67, 0.08);
}
.guest-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.guest-title {
  color: #173638;
  font-size: 27rpx;
  font-weight: 700;
  line-height: 1.4;
}
.guest-desc {
  margin-top: 6rpx;
  color: #819596;
  font-size: 20rpx;
  line-height: 1.5;
}
.guest-btn {
  flex-shrink: 0;
  margin-left: 16rpx;
  height: 64rpx;
  padding: 0 26rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 16rpx;
  background: linear-gradient(135deg, #12b5aa 0%, #078f88 100%);
  box-shadow: 0 8rpx 18rpx rgba(10, 165, 156, 0.24);
}
.guest-btn text {
  color: #ffffff;
  font-size: 24rpx;
  font-weight: 700;
  line-height: 1;
}

.section {
  margin-bottom: 24rpx;
  padding: 28rpx 24rpx;
  border-radius: 28rpx;
  background: #ffffff;
  box-shadow: 0 12rpx 32rpx rgba(11, 59, 67, 0.06);
}
.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
}
.section-head-left {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.section-title {
  display: block;
  color: #143336;
  font-size: 30rpx;
  font-weight: 800;
  letter-spacing: 1rpx;
  line-height: 1.35;
}
.section-sub {
  display: block;
  margin-top: 6rpx;
  color: #8a9d9e;
  font-size: 21rpx;
  line-height: 1.45;
}
.section-more {
  flex-shrink: 0;
  margin-left: 16rpx;
  color: #078f88;
  font-size: 22rpx;
  font-weight: 600;
  line-height: 1.5;
}

.recruiter-grid {
  display: flex;
  align-items: stretch;
  margin-top: 22rpx;
}
.recruiter-main {
  position: relative;
  overflow: hidden;
  flex: 1;
  min-width: 0;
  padding: 22rpx;
  border-radius: 24rpx;
  background: linear-gradient(140deg, #0b9a92 0%, #0a5f60 100%);
  box-shadow: 0 12rpx 26rpx rgba(10, 127, 121, 0.22);
}
.recruiter-main::after {
  content: '';
  position: absolute;
  right: -50rpx;
  top: -60rpx;
  width: 180rpx;
  height: 180rpx;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 255, 255, 0.22) 0%, rgba(255, 255, 255, 0) 70%);
}
.rm-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.rm-glyph {
  width: 52rpx;
  height: 52rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: rgba(255, 255, 255, 0.2);
  color: #ffffff;
  font-size: 26rpx;
  font-weight: 800;
  line-height: 1;
}
.rm-glyph.soft {
  background: #e4f8f6;
  color: #078f88;
}
.rm-glyph.warm {
  background: #fff0dc;
  color: #cf7a0a;
}
.rm-tag {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.16);
  color: rgba(255, 255, 255, 0.9);
  font-size: 19rpx;
  line-height: 1.4;
}
.rm-title {
  position: relative;
  z-index: 1;
  display: block;
  margin-top: 22rpx;
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 800;
  line-height: 1.35;
}
.rm-desc {
  position: relative;
  z-index: 1;
  display: block;
  margin-top: 8rpx;
  color: rgba(255, 255, 255, 0.78);
  font-size: 21rpx;
  line-height: 1.45;
}
.recruiter-side {
  flex: 1;
  min-width: 0;
  margin-left: 16rpx;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.recruiter-mini {
  display: flex;
  align-items: center;
  padding: 16rpx;
  border-radius: 22rpx;
  border: 2rpx solid #e6f1f1;
  background: #f8fbfb;
  box-sizing: border-box;
}
.recruiter-mini + .recruiter-mini {
  margin-top: 14rpx;
}
.rm-mini-info {
  flex: 1;
  min-width: 0;
  margin-left: 12rpx;
  display: flex;
  flex-direction: column;
}
.rm-mini-title {
  color: #173638;
  font-size: 24rpx;
  font-weight: 700;
  line-height: 1.35;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.rm-mini-desc {
  margin-top: 4rpx;
  color: #8b9e9f;
  font-size: 19rpx;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.job-skeleton {
  margin-top: 20rpx;
  padding: 24rpx;
  border-radius: 22rpx;
  background: #f8fbfb;
}
.sk-line {
  height: 22rpx;
  margin-bottom: 16rpx;
  border-radius: 10rpx;
  background: linear-gradient(90deg, #eaf3f3 25%, #f5fbfb 50%, #eaf3f3 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s ease infinite;
}
.sk-line:last-child {
  margin-bottom: 0;
}
.sk-line.w50 {
  width: 50%;
}
.sk-line.w70 {
  width: 70%;
}
.sk-line.w40 {
  width: 40%;
}
@keyframes shimmer {
  0% {
    background-position: 200% 0;
  }
  100% {
    background-position: -200% 0;
  }
}

.job-card {
  margin-top: 20rpx;
  padding: 24rpx;
  border-radius: 22rpx;
  border: 2rpx solid #e7f1f1;
  background: #fbfdfd;
}
.job-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.job-title-wrap {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  margin-right: 12rpx;
}
.job-title {
  color: #143336;
  font-size: 29rpx;
  font-weight: 700;
  line-height: 1.4;
}
.job-flag {
  margin-left: 8rpx;
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
  font-size: 19rpx;
  font-weight: 700;
  line-height: 1.5;
}
.job-flag.urgent {
  background: #fff0e2;
  color: #d9780f;
}
.job-flag.top {
  background: #e4f8f6;
  color: #078f88;
}
.job-salary {
  flex-shrink: 0;
  color: #e88012;
  font-size: 28rpx;
  font-weight: 800;
  line-height: 1.45;
}
.job-meta {
  display: flex;
  flex-wrap: wrap;
  margin-top: 14rpx;
}
.job-meta text {
  margin: 0 10rpx 8rpx 0;
  padding: 4rpx 12rpx;
  border-radius: 8rpx;
  background: #f1f7f7;
  color: #6b8284;
  font-size: 21rpx;
  line-height: 1.4;
}
.job-company {
  display: flex;
  align-items: center;
  margin-top: 8rpx;
}
.company-logo {
  width: 42rpx;
  height: 42rpx;
  border-radius: 12rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: linear-gradient(135deg, #f1f8f8, #e3f2f1);
  color: #0a8a83;
  font-size: 20rpx;
  font-weight: 800;
  line-height: 1;
}
.company-name {
  flex: 1;
  min-width: 0;
  margin-left: 10rpx;
  color: #3a5557;
  font-size: 24rpx;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.job-cat {
  flex-shrink: 0;
  margin-left: 8rpx;
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
  background: #e9f8f6;
  color: #0a8f88;
  font-size: 19rpx;
  font-weight: 600;
  line-height: 1.5;
}
.job-benefits {
  display: flex;
  flex-wrap: wrap;
  margin-top: 14rpx;
}
.benefit-tag {
  margin: 0 10rpx 8rpx 0;
  padding: 4rpx 12rpx;
  border-radius: 8rpx;
  border: 2rpx solid #edf3f3;
  color: #7c9193;
  font-size: 20rpx;
  line-height: 1.4;
}
.job-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8rpx;
  padding-top: 16rpx;
  border-top: 2rpx solid #eef4f4;
}
.job-hint {
  color: #9aadae;
  font-size: 20rpx;
}
.job-more {
  color: #078f88;
  font-size: 21rpx;
  font-weight: 600;
}
.job-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-top: 20rpx;
  padding: 48rpx 20rpx;
  border-radius: 22rpx;
  border: 2rpx dashed #cfe4e3;
  background: #f9fcfc;
}
.empty-title {
  color: #486163;
  font-size: 26rpx;
  font-weight: 600;
}
.empty-desc {
  margin-top: 8rpx;
  color: #91a4a5;
  font-size: 21rpx;
}

.service-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  margin-top: 20rpx;
}
.service-card {
  width: 32%;
  margin-bottom: 16rpx;
  padding: 20rpx 16rpx;
  border-radius: 22rpx;
  border: 2rpx solid #eaf2f2;
  background: #f9fcfc;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
}
.service-icon {
  position: relative;
  width: 64rpx;
  height: 64rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  font-weight: 800;
  line-height: 1;
}
.service-badge {
  position: absolute;
  top: -8rpx;
  right: -10rpx;
  min-width: 28rpx;
  height: 28rpx;
  padding: 0 7rpx;
  border-radius: 999rpx;
  background: #f56c6c;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}
.service-badge text {
  color: #ffffff;
  font-size: 17rpx;
  font-weight: 700;
  line-height: 1;
}
.service-title {
  display: block;
  margin-top: 14rpx;
  color: #1d3b3e;
  font-size: 26rpx;
  font-weight: 700;
  line-height: 1.4;
}
.service-desc {
  display: block;
  margin-top: 6rpx;
  color: #8c9fa0;
  font-size: 20rpx;
  line-height: 1.45;
}
.tone-teal {
  background: #e4f8f6;
  color: #078f88;
}
.tone-blue {
  background: #e8f2fd;
  color: #2678d6;
}
.tone-orange {
  background: #fff0e2;
  color: #d9780f;
}
.tone-purple {
  background: #f1ecfd;
  color: #7250c9;
}
.tone-green {
  background: #e8f8ee;
  color: #1a9c5c;
}
.tone-amber {
  background: #fff5da;
  color: #c1890e;
}
.tone-rose {
  background: #fdecef;
  color: #cf4d67;
}
.tone-slate {
  background: #edf2f4;
  color: #526b76;
}
.tone-gold {
  background: #fdf2d9;
  color: #b9860c;
}
.bottom-tip {
  padding: 4rpx 0 20rpx;
  text-align: center;
  color: #a0b2b3;
  font-size: 20rpx;
  letter-spacing: 1rpx;
  line-height: 1.5;
}
</style>
