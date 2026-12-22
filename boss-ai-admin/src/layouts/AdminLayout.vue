<template>
  <div class="layout" :class="{ 'is-collapsed': collapsed }">
    <div class="aside">
      <div class="brand" :class="{ 'is-mini': collapsed }">
        <span class="brand-mark">B</span>
        <span v-if="!collapsed" class="brand-text">
          <strong>BOSS AI</strong>
          <small>运营管理后台</small>
        </span>
      </div>
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        background-color="#0a3b43"
        text-color="#cfe3e4"
        active-text-color="#ffffff"
        @select="onSelect"
      >
        <template v-for="m in menus" :key="m.id">
          <el-sub-menu v-if="childrenOf(m).length" :index="'dir-' + m.id">
            <template #title>
              <el-icon><span class="menu-glyph">{{ (m.name || '').slice(0, 1) }}</span></el-icon>
              <span>{{ m.name }}</span>
            </template>
            <el-menu-item v-for="c in childrenOf(m)" :key="c.id" :index="indexOf(c)">{{ c.name }}</el-menu-item>
          </el-sub-menu>
          <el-menu-item v-else :index="indexOf(m)">
            <el-icon><span class="menu-glyph">{{ (m.name || '').slice(0, 1) }}</span></el-icon>
            <template #title>{{ m.name }}</template>
          </el-menu-item>
        </template>
      </el-menu>
    </div>
    <div class="right">
      <div class="topbar">
        <div class="topbar-left">
          <el-button class="collapse-btn" text circle :title="collapsed ? '展开菜单' : '收起菜单'" @click="toggleCollapse">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <path d="M4 6h16M4 12h16M4 18h16" />
            </svg>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item v-for="(b, i) in breadcrumbs" :key="i" :to="b.to ? { path: b.to } : undefined">{{ b.name }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="topbar-right">
          <div class="admin-chip">
            <span class="admin-avatar">{{ (store.admin?.nickname || store.admin?.username || 'A').slice(0, 1) }}</span>
            <span class="admin-meta">
              <b>{{ store.admin?.nickname || store.admin?.username }}</b>
              <small>{{ (store.admin?.roles || []).join(' / ') || '管理员' }}</small>
            </span>
          </div>
          <el-button size="small" plain @click="pwdVisible = true">修改密码</el-button>
          <el-button size="small" @click="onLogout">退出登录</el-button>
        </div>
      </div>
      <div class="content">
        <div class="page-wrap">
          <router-view />
        </div>
      </div>
    </div>

    <el-drawer append-to-body v-model="pwdVisible" title="修改密码" size="420px">
      <el-form label-width="90px">
        <el-form-item label="原密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password placeholder="8-20位，同时包含字母和数字" /></el-form-item>
        <el-form-item label="确认密码"><el-input v-model="pwd.confirm" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="onChangePassword">确定</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAdminStore } from '@/stores/admin'
import { authApi } from '@/api/http'

const store = useAdminStore()
const route = useRoute()
const router = useRouter()

const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const collapsed = ref(localStorage.getItem('boss_admin_collapsed') === '1')

function toggleCollapse() {
  collapsed.value = !collapsed.value
  localStorage.setItem('boss_admin_collapsed', collapsed.value ? '1' : '0')
}

function childrenOf(m: any): any[] {
  return (m.children || [])
    .filter((c: any) => c.menuType !== 3 && c.visible !== 1)
    .sort((a: any, b: any) => Number(a.sort || 0) - Number(b.sort || 0))
}

const menus = computed(() =>
  (store.menus || [])
    .filter((m) => m.menuType !== 3)
    .sort((a, b) => Number(a.sort || 0) - Number(b.sort || 0))
)

function indexOf(m: any): string {
  if (m.component === 'dashboard/index' || m.path === '/dashboard') return '/dashboard'
  return '/page/' + m.id
}

const activeMenu = computed(() => {
  if (route.path === '/dashboard') {
    const dash = menus.value.find((m: any) => indexOf(m) === '/dashboard')
    return dash ? '/dashboard' : '/dashboard'
  }
  return route.path
})

const breadcrumbs = computed(() => {
  if (route.path === '/dashboard') return [{ name: '工作台' }]
  const items: { name: string; to?: string }[] = [{ name: '工作台', to: '/dashboard' }]
  const m = /^\/page\/([^/]+)$/.exec(route.path)
  if (!m) return items
  const id = m[1]
  for (const top of menus.value as any[]) {
    if (String(top.id) === id) {
      items.push({ name: top.name })
      return items
    }
    const child = childrenOf(top).find((c: any) => String(c.id) === id)
    if (child) {
      items.push({ name: top.name }, { name: child.name })
      return items
    }
  }
  return items
})

function onSelect(index: string) {
  if (index.startsWith('/')) router.push(index)
}

async function onLogout() {
  await store.logout()
  router.replace('/login')
}

async function onChangePassword() {
  if (!pwd.oldPassword || !pwd.newPassword) {
    ElMessage.warning('请填写原密码和新密码')
    return
  }
  if (pwd.newPassword.length < 8 || pwd.newPassword.length > 20 || !/[A-Za-z]/.test(pwd.newPassword) || !/\d/.test(pwd.newPassword)) {
    ElMessage.warning('新密码需 8-20 位且同时包含字母和数字')
    return
  }
  if (pwd.newPassword !== pwd.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  pwdLoading.value = true
  try {
    await authApi.changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    ElMessage.success('密码已修改，请重新登录')
    pwdVisible.value = false
    await store.logout()
    router.replace('/login')
  } finally {
    pwdLoading.value = false
  }
}

onMounted(() => {
  if (!store.menus || store.menus.length === 0) store.fetchMe().catch(() => {})
})
</script>
