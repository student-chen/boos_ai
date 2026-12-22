<template>
  <view class="page" v-if="job">
    <view class="card">
      <view class="row1">
        <text class="title">{{ job.title }}</text>
        <text class="salary">{{ salaryText(job) }}</text>
      </view>
      <view class="meta">
        <text>{{ cityName(job.cityCode) }}</text>
        <text>{{ expText(job.experienceCode) }}</text>
        <text>{{ degreeText(job.degreeCode) }}</text>
        <text>招 {{ job.headcount }} 人</text>
      </view>
      <view v-if="job.benefits && job.benefits.length" class="benefits">
        <text v-for="b in job.benefits" :key="b" class="tag">{{ b }}</text>
      </view>
    </view>

    <view class="card">
      <view class="section-title">职位描述</view>
      <text class="desc">{{ job.description }}</text>
    </view>

    <view class="card">
      <view class="section-title">工作地址</view>
      <text class="muted">{{ cityName(job.cityCode) }} {{ job.address || '详见沟通' }}</text>
    </view>

    <view class="card" v-if="job.company">
      <view class="section-title">公司信息</view>
      <view class="company-head" @click="goCompany">
        <view class="company-main">
          <text class="company-name">{{ job.company.name }}</text>
          <text class="muted" style="margin-top: 8rpx; display: block">{{ job.company.intro || '暂无简介' }}</text>
          <text class="muted" style="margin-top: 8rpx; display: block">{{ job.company.address || '' }}</text>
        </view>
        <text v-if="companyId" class="company-arrow">企业主页 ›</text>
      </view>
    </view>

    <view class="card" v-if="job.recruiter">
      <view class="section-title">招聘者</view>
      <text>{{ job.recruiter.name }} <text class="muted">{{ job.recruiter.positionTitle || '' }}</text></text>
    </view>

    <view class="report-row">
      <text class="report-link" @click="goReport">该职位信息不实？举报 ›</text>
    </view>

    <view class="bottom-bar">
      <view class="bar-btns">
        <button :type="job.favorite ? 'warning' : 'primary'" plain @click="toggleFavorite">{{ job.favorite ? '已收藏' : '收藏' }}</button>
        <button type="primary" plain :disabled="chatLoading" @click="startChat">{{ chatLoading ? '进入中...' : '立即沟通' }}</button>
        <button type="success" :disabled="applyLoading" @click="openApply">{{ applyLoading ? '投递中...' : '立即投递' }}</button>
      </view>
    </view>

    <view v-if="applyVisible" class="mask" @click="closeApply">
      <view class="sheet" @click.stop>
        <view class="sheet-head">
          <text class="sheet-title">投递简历</text>
          <text class="sheet-close" @click="closeApply">×</text>
        </view>
        <view class="sheet-body">
          <text class="sheet-job">{{ job.title }} · {{ job.company?.name || '' }}</text>
          <textarea v-model="greeting" class="greet-input" maxlength="500" placeholder="选填：向招聘者介绍一下自己的优势" />
          <text class="sheet-tip">将使用你的在线简历投递，投递后可在「我的 - 求职进展」查看进度。</text>
        </view>
        <view class="sheet-foot">
          <button class="sheet-btn" plain :disabled="applyLoading" @click="closeApply">取消</button>
          <button class="sheet-btn" type="primary" :loading="applyLoading" @click="submitApply">确认投递</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { jobApi, salaryText, expText, degreeText, cityName } from '@/api/job'
import { imApi } from '@/api/im'
import { applicationApi } from '@/api/application'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const job = ref<any>(null)
const chatLoading = ref(false)
const applyVisible = ref(false)
const greeting = ref('')
const applyLoading = ref(false)
let id = ''
const companyId = computed(() => {
  const j: any = job.value
  if (!j) return ''
  return String(j.companyId || (j.company && j.company.id) || '')
})

function goCompany() {
  if (!companyId.value) return
  uni.navigateTo({ url: `/pages/jobs/company?id=${companyId.value}` })
}

function goReport() {
  if (!store.token) {
    uni.navigateTo({ url: '/pages/login/login' })
    return
  }
  const t = job.value?.title ? encodeURIComponent(`职位：${job.value.title}`) : ''
  uni.navigateTo({ url: `/pages/content/report?targetType=1&targetId=${id}${t ? '&title=' + t : ''}` })
}

async function load() {
  try {
    job.value = await jobApi.detail(id)
  } catch {
    setTimeout(() => uni.navigateBack(), 600)
  }
}

async function toggleFavorite() {
  if (!store.token) {
    uni.navigateTo({ url: '/pages/login/login' })
    return
  }
  try {
    if (job.value.favorite) {
      await jobApi.unfavorite(id)
      job.value.favorite = false
      job.value.favoriteCount = Math.max(0, (job.value.favoriteCount || 1) - 1)
      uni.showToast({ title: '已取消收藏', icon: 'none' })
    } else {
      await jobApi.favorite(id)
      job.value.favorite = true
      job.value.favoriteCount = (job.value.favoriteCount || 0) + 1
      uni.showToast({ title: '收藏成功', icon: 'success' })
    }
  } catch {
    /* 已 toast */
  }
}

async function startChat() {
  if (!store.token) {
    uni.navigateTo({ url: '/pages/login/login' })
    return
  }
  if (chatLoading.value) return
  chatLoading.value = true
  try {
    const clientMsgId = `app-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`
    const r = await imApi.createConversation({ jobId: id, clientMsgId })
    const cid = String((r && r.convId) || (r && r.conversation && r.conversation.convId) || '')
    if (!cid) {
      uni.showToast({ title: '创建会话失败', icon: 'none' })
      return
    }
    if (r && r.created) uni.showToast({ title: '已发起沟通', icon: 'none' })
    const role = r && r.conversation && r.conversation.role === 'recruiter' ? 'recruiter' : 'user'
    uni.navigateTo({ url: `/pages/im/chat?convId=${cid}&role=${role}` })
  } catch {
    /* 已 toast */
  } finally {
    chatLoading.value = false
  }
}

function openApply() {
  if (!store.token) {
    uni.navigateTo({ url: '/pages/login/login' })
    return
  }
  if (applyLoading.value) return
  greeting.value = ''
  applyVisible.value = true
}

function closeApply() {
  if (applyLoading.value) return
  applyVisible.value = false
}

async function submitApply() {
  if (applyLoading.value) return
  applyLoading.value = true
  try {
    const r = await applicationApi.apply({ jobId: id, greeting: greeting.value.trim() || undefined })
    applyVisible.value = false
    uni.showToast({ title: r && r.reapplied ? '已重新投递' : '投递成功', icon: 'success' })
  } catch {
    /* 已 toast */
  } finally {
    applyLoading.value = false
  }
}

onLoad((options: any) => {
  id = options.id
})
onShow(() => {
  if (id) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 140rpx; min-height: 100vh; background: #f2f6f7; }
.card {
  background: #fff;
  border: 1rpx solid #edf4f4;
  border-radius: 24rpx;
  padding: 28rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 10rpx 28rpx rgba(9, 58, 62, 0.05);
}
.row1 { display: flex; justify-content: space-between; align-items: center; gap: 16rpx; }
.title { font-size: 36rpx; font-weight: 700; color: #143336; }
.salary { color: #e88012; font-weight: 800; font-size: 31rpx; flex-shrink: 0; }
.meta { margin-top: 14rpx; color: #5f7375; font-size: 26rpx; display: flex; gap: 8rpx 18rpx; flex-wrap: wrap; }
.benefits { margin-top: 16rpx; display: flex; gap: 10rpx; flex-wrap: wrap; }
.tag { background: #e8f8f7; color: #07857f; font-size: 22rpx; padding: 5rpx 16rpx; border-radius: 999rpx; }
.section-title {
  font-weight: 700;
  font-size: 30rpx;
  color: #143336;
  margin-bottom: 14rpx;
  padding-left: 18rpx;
  border-left: 6rpx solid #0aa59c;
  line-height: 1.3;
}
.desc { font-size: 27rpx; color: #314d4f; line-height: 1.8; white-space: pre-wrap; }
.muted { color: #8fa2a3; font-size: 26rpx; }
.company-name { font-size: 30rpx; font-weight: 600; display: block; color: #143336; }
.company-head { display: flex; align-items: center; gap: 16rpx; }
.company-main { flex: 1; min-width: 0; }
.company-arrow { font-size: 24rpx; color: #0aa59c; flex-shrink: 0; }
.report-row { margin: 4rpx 0 12rpx; text-align: center; }
.report-link { font-size: 24rpx; color: #8fa2a3; }
.bottom-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 20rpx 24rpx calc(20rpx + env(safe-area-inset-bottom));
  background: rgba(255, 255, 255, 0.96);
  border-top: 1rpx solid #edf4f4;
  box-shadow: 0 -8rpx 24rpx rgba(9, 58, 62, 0.06);
}
.bar-btns { display: flex; gap: 14rpx; }
.bar-btns button { flex: 1; margin: 0; font-size: 26rpx; padding: 0 8rpx; line-height: 76rpx; height: 76rpx; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: rgba(4, 30, 34, 0.5); z-index: 99; display: flex; align-items: flex-end; }
.sheet { width: 100%; background: #fff; border-radius: 28rpx 28rpx 0 0; display: flex; flex-direction: column; padding-bottom: env(safe-area-inset-bottom); }
.sheet-head { display: flex; justify-content: space-between; align-items: center; padding: 28rpx 32rpx; border-bottom: 1rpx solid #edf4f4; }
.sheet-title { font-size: 32rpx; font-weight: 700; color: #143336; }
.sheet-close { font-size: 44rpx; color: #8fa2a3; line-height: 1; padding: 0 8rpx; }
.sheet-body { padding: 24rpx 32rpx 8rpx; }
.sheet-job { display: block; font-size: 28rpx; font-weight: 600; color: #1f2d2f; }
.greet-input { margin-top: 18rpx; width: 100%; height: 170rpx; box-sizing: border-box; background: #f2f8f8; border: 1rpx solid #e6efef; border-radius: 16rpx; padding: 20rpx 22rpx; font-size: 27rpx; }
.sheet-tip { display: block; margin-top: 14rpx; font-size: 22rpx; color: #8fa2a3; line-height: 1.6; }
.sheet-foot { display: flex; gap: 16rpx; padding: 20rpx 32rpx 24rpx; }
.sheet-foot .sheet-btn { flex: 1; margin: 0; font-size: 28rpx; }
</style>
