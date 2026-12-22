<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template #header>
        <div class="head">
          <div class="head-left">
            <span class="title">{{ isRecruiterRole ? '消息通知' : '通知中心' }}</span>
            <el-tag v-if="unread.total > 0" type="danger" size="small" round>未读 {{ unread.total }}</el-tag>
            <el-tag v-else type="info" size="small" round>全部已读</el-tag>
          </div>
          <div class="head-right">
            <el-switch v-model="onlyUnread" active-text="仅看未读" style="margin-right: 12px" />
            <el-button size="small" :disabled="unread.total === 0" :loading="marking" @click="markAllRead">
              {{ activeTab === 'all' ? '全部已读' : '本类全部已读' }}
            </el-button>
            <el-button size="small" @click="reload">刷新</el-button>
          </div>
        </div>
      </template>

      <el-tabs v-model="activeTab">
        <el-tab-pane v-for="t in TYPES" :key="t.value" :name="t.value">
          <template #label>
            <span>{{ t.label }}</span>
            <span v-if="tabUnread(t.value) > 0" class="tab-badge">{{ tabUnread(t.value) > 99 ? '99+' : tabUnread(t.value) }}</span>
          </template>
        </el-tab-pane>
      </el-tabs>

      <div v-if="!loading && !list.length" class="empty-wrap">
        <el-empty :description="onlyUnread ? '暂无未读通知' : '暂无通知'" />
      </div>

      <div v-else class="notice-list">
        <div
          v-for="it in list"
          :key="it.id"
          class="notice-item"
          :class="{ unread: !it.isRead, clickable: !!navTarget(it) }"
          @click="openItem(it)"
        >
          <div class="dot-wrap">
            <span v-if="!it.isRead" class="dot" />
          </div>
          <div class="body">
            <div class="row1">
              <span class="it-title">{{ it.title }}</span>
              <el-tag size="small" :type="tagType(it.type)" effect="plain">{{ it.typeText || typeLabel(it.type) }}</el-tag>
              <span class="it-time">{{ it.createdAt }}</span>
            </div>
            <div class="it-content">{{ it.content }}</div>
            <div class="row3">
              <span v-if="navTarget(it)" class="go-link">查看详情 ›</span>
              <el-button
                v-if="!it.isRead"
                link
                type="primary"
                size="small"
                @click.stop="markOne(it)"
              >标记已读</el-button>
            </div>
          </div>
        </div>
      </div>

      <div class="pager" v-if="total > pageSize">
        <el-pagination
          v-model:current-page="pageNum"
          :page-size="pageSize"
          :total="total"
          layout="prev, pager, next, total"
          background
          @current-change="loadList"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { notificationApi } from '@/api'
import { useUserStore } from '@/stores/user'

const TYPES = [
  { value: 'all', label: '全部' },
  { value: '1', label: '系统通知' },
  { value: '2', label: '求职进展' },
  { value: '3', label: '面试' },
  { value: '4', label: '聊天' },
  { value: '5', label: '审核' },
  { value: '6', label: '支付' },
  { value: '7', label: '运营' }
]

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const isRecruiterRole = computed(() => !!route.meta.recruiter || route.path.startsWith('/recruiter'))
const role = computed(() => (isRecruiterRole.value ? 2 : 1))

const activeTab = ref('all')
const onlyUnread = ref(false)
const pageNum = ref(1)
const pageSize = 10
const total = ref(0)
const list = ref<any[]>([])
const loading = ref(false)
const marking = ref(false)
const unread = reactive<{ total: number; byType: Record<string, number> }>({ total: 0, byType: {} })

function typeLabel(t: number) {
  return TYPES.find((x) => x.value === String(t))?.label || '通知'
}

function tagType(t: number): 'success' | 'info' | 'warning' | 'danger' {
  switch (t) {
    case 2:
      return 'success'
    case 3:
      return 'warning'
    case 5:
      return 'danger'
    case 6:
      return 'success'
    default:
      return 'info'
  }
}

function tabUnread(v: string) {
  if (v === 'all') return Number(unread.total) || 0
  return Number(unread.byType?.[v]) || 0
}

function normUnread(raw: any) {
  const byType: Record<string, number> = {}
  for (let i = 1; i <= 7; i++) byType[String(i)] = Number(raw?.byType?.[String(i)]) || 0
  return { total: Number(raw?.total) || 0, byType }
}

function normItem(it: any) {
  return {
    ...it,
    id: String(it.id),
    type: Number(it.type),
    isRead: it.isRead === true || Number(it.isRead) === 1,
    extra: it.extra && typeof it.extra === 'object' ? it.extra : {}
  }
}

async function loadUnread() {
  try {
    const r = await notificationApi.unreadCount({ userRole: role.value })
    const n = normUnread(r)
    unread.total = n.total
    unread.byType = n.byType
  } catch {
    /* 已 toast */
  }
}

async function loadList() {
  loading.value = true
  try {
    const params: any = { userRole: role.value, pageNum: pageNum.value, pageSize }
    if (activeTab.value !== 'all') params.type = Number(activeTab.value)
    if (onlyUnread.value) params.isRead = 0
    const r = await notificationApi.list(params)
    const rows = Array.isArray(r?.list) ? r.list.map(normItem) : []
    total.value = Number(r?.total) || 0
    if (!rows.length && pageNum.value > 1 && total.value > 0) {
      pageNum.value = Math.max(1, Math.ceil(total.value / pageSize))
      await loadList()
      return
    }
    list.value = rows
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function reload() {
  await Promise.all([loadUnread(), loadList()])
  store.refreshNtcUnread()
}

async function refreshBadge() {
  store.refreshNtcUnread()
  window.dispatchEvent(new Event('ntc-unread-refresh'))
}

async function markOne(it: any) {
  if (it.isRead) return
  try {
    await notificationApi.markRead({ ids: [it.id], userRole: role.value })
    it.isRead = true
  } catch {
    return
  }
  await loadUnread()
  if (onlyUnread.value) {
    await loadList()
  }
  refreshBadge()
}

async function markAllRead() {
  marking.value = true
  try {
    const data: any = { all: true, userRole: role.value }
    if (activeTab.value !== 'all') data.type = Number(activeTab.value)
    const r = await notificationApi.markRead(data)
    ElMessage.success(`已标记 ${Number(r?.updated) || 0} 条为已读`)
    if (onlyUnread.value) {
      await loadList()
    } else {
      list.value = list.value.map((x) => ({ ...x, isRead: true }))
    }
    await loadUnread()
    refreshBadge()
  } catch {
    /* 已 toast */
  } finally {
    marking.value = false
  }
}

function navTarget(it: any): string | null {
  const bt = String(it.bizType || '').toLowerCase()
  const id = it.bizId ? String(it.bizId) : ''
  const rec = isRecruiterRole.value
  if (bt === 'job' && id) return `/job/${id}`
  if (bt === 'application') return rec ? '/recruiter/candidates' : '/applications'
  if (bt === 'interview') return rec ? '/recruiter/candidates?tab=interviews' : '/applications?tab=interviews'
  if (bt === 'im' || bt === 'message' || bt === 'conversation' || bt === 'chat') {
    const base = rec ? '/recruiter/messages' : '/me/messages'
    return id ? `${base}?convId=${encodeURIComponent(id)}` : base
  }
  if (bt === 'company' || bt === 'audit' || bt === 'verify') {
    return rec ? '/recruiter' : null
  }
  if (bt === 'job_audit') return rec ? '/recruiter/jobs' : null
  return null
}

async function openItem(it: any) {
  if (!it.isRead) {
    await markOne(it)
  }
  const target = navTarget(it)
  if (target) {
    await router.push(target)
  }
}

let firstWatch = true
watch([activeTab, onlyUnread], () => {
  if (firstWatch) {
    firstWatch = false
    return
  }
  pageNum.value = 1
  loadList()
})

watch(role, async (nv, ov) => {
  if (nv === ov) return
  activeTab.value = 'all'
  onlyUnread.value = false
  pageNum.value = 1
  firstWatch = true
  await reload()
})

onMounted(reload)
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.head-left { display: flex; align-items: center; gap: 10px; }
.head-right { display: flex; align-items: center; gap: 8px; }
.title { font-size: 16px; font-weight: 600; }
.tab-badge {
  display: inline-block;
  margin-left: 4px;
  background: #f56c6c;
  color: #fff;
  font-size: 11px;
  line-height: 16px;
  min-width: 16px;
  padding: 0 4px;
  border-radius: 8px;
  text-align: center;
}
.notice-list { display: flex; flex-direction: column; }
.notice-item {
  display: flex;
  gap: 10px;
  padding: 14px 8px;
  border-bottom: 1px solid #edf4f4;
  border-radius: 6px;
  transition: background 0.15s;
}
.notice-item.clickable { cursor: pointer; }
.notice-item:hover { background: #f8fafc; }
.notice-item.unread .it-title { font-weight: 600; color: #1f2d2f; }
.dot-wrap { width: 10px; padding-top: 8px; flex-shrink: 0; }
.dot { display: block; width: 8px; height: 8px; border-radius: 50%; background: #f56c6c; }
.body { flex: 1; min-width: 0; }
.row1 { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.it-title { font-size: 14px; color: #5f7375; }
.it-time { margin-left: auto; color: #8fa2a3; font-size: 12px; white-space: nowrap; }
.it-content { margin-top: 6px; color: #5f7375; font-size: 13px; line-height: 1.7; word-break: break-word; white-space: pre-wrap; }
.row3 { margin-top: 4px; display: flex; align-items: center; gap: 12px; }
.go-link { color: #0aa59c; font-size: 12px; }
.empty-wrap { padding: 24px 0; }
.pager { margin-top: 16px; display: flex; justify-content: flex-end; }
</style>
