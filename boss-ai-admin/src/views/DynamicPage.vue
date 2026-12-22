<template>
  <component :is="comp" v-if="comp" :key="menuId" />
  <el-card v-else>
    <template #header>{{ menu?.name || '页面' }}</template>
    <el-empty :description="`「${menu?.name || '页面'}」暂未实现`" />
    <div v-if="menu?.perms" style="text-align: center; color: #8fa2a3; font-size: 13px">权限标识：{{ menu.perms }}</div>
  </el-card>
</template>

<script setup lang="ts">
import { computed, defineAsyncComponent, type Component } from 'vue'
import { useRoute } from 'vue-router'
import { useAdminStore } from '@/stores/admin'

const routes: Record<string, Component> = {
  'dashboard/index': defineAsyncComponent(() => import('@/views/Dashboard.vue')),
  'user/seeker/index': defineAsyncComponent(() => import('@/views/user/SeekerList.vue')),
  'user/recruiter/index': defineAsyncComponent(() => import('@/views/user/RecruiterList.vue')),
  'user/punishment/index': defineAsyncComponent(() => import('@/views/user/PunishmentList.vue')),
  'company/cert-audit/index': defineAsyncComponent(() => import('@/views/company/CertAudit.vue')),
  'company/list/index': defineAsyncComponent(() => import('@/views/company/CompanyList.vue')),
  'job/audit/index': defineAsyncComponent(() => import('@/views/job/JobAudit.vue')),
  'job/list/index': defineAsyncComponent(() => import('@/views/job/JobList.vue')),
  'job/category/index': defineAsyncComponent(() => import('@/views/job/JobCategory.vue')),
  'risk/report/index': defineAsyncComponent(() => import('@/views/risk/ReportList.vue')),
  'risk/sensitive-word/index': defineAsyncComponent(() => import('@/views/risk/SensitiveWord.vue')),
  'risk/chat-inspect/index': defineAsyncComponent(() => import('@/views/risk/ChatInspect.vue')),
  'risk/resume-inspect/index': defineAsyncComponent(() => import('@/views/risk/ResumeInspect.vue')),
  'trade/package/index': defineAsyncComponent(() => import('@/views/trade/PackageList.vue')),
  'trade/order/index': defineAsyncComponent(() => import('@/views/trade/OrderList.vue')),
  'trade/refund/index': defineAsyncComponent(() => import('@/views/trade/RefundList.vue')),
  'trade/asset-log/index': defineAsyncComponent(() => import('@/views/trade/AssetLog.vue')),
  'trade/revenue/index': defineAsyncComponent(() => import('@/views/trade/Revenue.vue')),
  'cms/banner/index': defineAsyncComponent(() => import('@/views/cms/BannerList.vue')),
  'cms/hot-word/index': defineAsyncComponent(() => import('@/views/cms/HotWord.vue')),
  'cms/article/index': defineAsyncComponent(() => import('@/views/cms/ArticleList.vue')),
  'cms/faq/index': defineAsyncComponent(() => import('@/views/cms/FaqList.vue')),
  'cms/feedback/index': defineAsyncComponent(() => import('@/views/cms/FeedbackList.vue')),
  'cms/push/index': defineAsyncComponent(() => import('@/views/cms/Push.vue')),
  'stat/dashboard/index': defineAsyncComponent(() => import('@/views/stat/StatDashboard.vue')),
  'system/admin/index': defineAsyncComponent(() => import('@/views/system/AdminList.vue')),
  'system/role/index': defineAsyncComponent(() => import('@/views/system/RoleList.vue')),
  'system/menu/index': defineAsyncComponent(() => import('@/views/system/MenuList.vue')),
  'system/dict/index': defineAsyncComponent(() => import('@/views/system/DictManage.vue')),
  'system/region/index': defineAsyncComponent(() => import('@/views/system/RegionManage.vue')),
  'system/config/index': defineAsyncComponent(() => import('@/views/system/ConfigList.vue')),
  'system/template/index': defineAsyncComponent(() => import('@/views/system/TemplateList.vue')),
  'system/app-version/index': defineAsyncComponent(() => import('@/views/system/AppVersion.vue')),
  'system/operation-log/index': defineAsyncComponent(() => import('@/views/system/OperationLog.vue')),
  'system/login-log/index': defineAsyncComponent(() => import('@/views/system/LoginLog.vue'))
}

const route = useRoute()
const store = useAdminStore()

function flatten(list: any[]): any[] {
  const out: any[] = []
  for (const m of list || []) {
    out.push(m)
    if (m.children) out.push(...flatten(m.children))
  }
  return out
}

const menuId = computed(() => String(route.params.menuId || ''))
const menu = computed(() => flatten(store.menus).find((m) => String(m.id) === menuId.value))
const comp = computed(() => (menu.value?.component ? routes[menu.value.component] : undefined))
</script>
