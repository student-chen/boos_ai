<template>
  <div>
    <div class="header">
      <div class="logo" @click="$router.push('/home')" style="cursor: pointer">BOSS AI 直聘</div>
      <div class="nav">
        <router-link to="/home">首页</router-link>
        <router-link to="/jobs">职位大厅</router-link>
        <router-link v-if="store.isLogin" to="/favorites">我的收藏</router-link>
        <router-link v-if="store.isLogin" to="/profile">个人中心</router-link>
        <router-link v-if="store.isLogin" to="/resume">我的简历</router-link>
        <router-link v-if="store.isLogin" to="/applications">我的求职</router-link>
        <router-link v-if="store.isLogin && !store.isRecruiter" to="/me/vip">会员中心</router-link>
        <router-link v-if="store.isLogin && !store.isRecruiter" to="/me/orders">我的订单</router-link>
        <router-link v-if="store.isLogin" :to="store.isRecruiter ? '/recruiter/messages' : '/me/messages'" class="msg-link">
          消息
          <span v-if="store.imUnread > 0" class="msg-count">{{ store.imUnread > 99 ? '99+' : store.imUnread }}</span>
        </router-link>
        <router-link v-if="store.isLogin" :to="store.isRecruiter ? '/recruiter/notifications' : '/me/notifications'" class="msg-link">
          通知
          <span v-if="store.ntcUnread > 0" class="msg-count">{{ store.ntcUnread > 99 ? '99+' : store.ntcUnread }}</span>
        </router-link>
        <router-link v-if="store.isRecruiter" to="/talent">人才搜索</router-link>
        <router-link v-if="store.isRecruiter" to="/recruiter/candidates">候选人</router-link>
        <router-link v-if="store.isRecruiter" to="/recruiter">招聘者工作台</router-link>
        <router-link v-if="store.isRecruiter" to="/recruiter/assets">套餐资产</router-link>
        <router-link v-if="store.isRecruiter" to="/recruiter/orders">订单记录</router-link>
        <router-link to="/articles">资讯</router-link>
        <router-link to="/help">帮助</router-link>
      </div>
      <div v-if="store.isLogin" class="user-actions">
        <el-dropdown style="margin-right: 10px" @command="onUserCommand">
          <span class="user-chip" style="cursor: pointer">
            <span class="user-avatar">{{ (store.me?.nickname || '用').slice(0, 1) }}</span>
            <span class="user-meta">
              <b>{{ store.me?.nickname || '用户' }}</b>
              <small>{{ store.isRecruiter ? '招聘者' : '求职者' }}</small>
            </span>
            <span class="user-caret">▾</span>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <template v-if="store.isRecruiter">
                <el-dropdown-item command="/recruiter">招聘者工作台</el-dropdown-item>
                <el-dropdown-item command="/recruiter/jobs">职位管理</el-dropdown-item>
                <el-dropdown-item command="/recruiter/candidates">候选人看板</el-dropdown-item>
                <el-dropdown-item command="/recruiter/candidates?tab=interviews">面试管理</el-dropdown-item>
                <el-dropdown-item command="/recruiter/company">企业主页管理</el-dropdown-item>
                <el-dropdown-item command="/recruiter/team">团队成员</el-dropdown-item>
                <el-dropdown-item command="/recruiter/analytics">数据看板</el-dropdown-item>
                <el-dropdown-item command="/recruiter/settings">招聘者设置</el-dropdown-item>
                <el-dropdown-item command="/recruiter/onboarding">企业入驻认证</el-dropdown-item>
                <el-dropdown-item divided command="/me/interviews">面试日程</el-dropdown-item>
              </template>
              <el-dropdown-item command="/me/history">浏览与搜索记录</el-dropdown-item>
              <el-dropdown-item command="/me/attachments">附件简历</el-dropdown-item>
              <el-dropdown-item command="/me/settings">账号设置</el-dropdown-item>
              <el-dropdown-item command="/me/feedback">意见反馈</el-dropdown-item>
              <el-dropdown-item divided command="/help">帮助中心</el-dropdown-item>
              <el-dropdown-item command="/articles">职场资讯</el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
      <div v-else class="user-actions">
        <el-button size="default" type="primary" @click="$router.push('/login')">登录 / 注册</el-button>
      </div>
    </div>
    <div class="main">
      <router-view />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const router = useRouter()
const route = useRoute()

let unreadTimer: any = null
function refreshUnread() {
  if (!store.isLogin) return
  store.refreshImUnread()
  store.refreshNtcUnread()
}
function refreshNtc() {
  if (store.isLogin) store.refreshNtcUnread()
}
function onVisibility() {
  if (!document.hidden) refreshUnread()
}

onMounted(() => {
  refreshUnread()
  unreadTimer = setInterval(refreshUnread, 15000)
  window.addEventListener('im-unread-refresh', refreshUnread)
  window.addEventListener('ntc-unread-refresh', refreshNtc)
  document.addEventListener('visibilitychange', onVisibility)
})

onBeforeUnmount(() => {
  if (unreadTimer) clearInterval(unreadTimer)
  unreadTimer = null
  window.removeEventListener('im-unread-refresh', refreshUnread)
  window.removeEventListener('ntc-unread-refresh', refreshNtc)
  document.removeEventListener('visibilitychange', onVisibility)
})

watch(
  () => route.fullPath,
  () => refreshUnread()
)

async function onLogout() {
  await store.logout()
  router.push('/login')
}

function onUserCommand(path: string) {
  if (path === 'logout') {
    onLogout()
    return
  }
  router.push(path)
}
</script>

<style scoped>
.msg-link {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.msg-count {
  background: #ff5b5b;
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  line-height: 16px;
  min-width: 16px;
  padding: 0 5px;
  border-radius: 8px;
  text-align: center;
  box-shadow: 0 2px 6px rgba(255, 91, 91, 0.28);
}
.user-actions {
  display: flex;
  align-items: center;
  white-space: nowrap;
  flex-shrink: 0;
}
.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 4px 10px 4px 5px;
  border-radius: 999px;
  border: 1px solid #e6efef;
  background: #f7fbfb;
  transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}
.user-chip:hover {
  border-color: #a9ded9;
  background: #fff;
  box-shadow: 0 6px 16px rgba(10, 165, 156, 0.1);
}
.user-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
}
.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  min-width: 0;
}
.user-meta b {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  color: #163336;
  font-size: 13px;
  font-weight: 600;
}
.user-meta small {
  margin-top: 2px;
  color: #7d9294;
  font-size: 10.5px;
}
.user-caret {
  color: #8fa2a3;
  font-size: 11px;
  margin-left: 1px;
}
@media (max-width: 640px) {
  .user-meta {
    display: none;
  }
  .user-chip {
    padding: 4px;
  }
}
</style>
