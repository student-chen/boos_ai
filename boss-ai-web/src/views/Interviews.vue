<template>
  <div class="page-card">
    <el-card>
      <div class="head">
        <h2 style="margin: 0">面试日程</h2>
        <el-button size="small" @click="$router.push('/applications')">查看求职进展</el-button>
      </div>
      <el-tabs v-model="statusTab" @tab-change="onTab">
        <el-tab-pane label="全部" name="all" />
        <el-tab-pane label="待确认" name="0" />
        <el-tab-pane label="已接受" name="1" />
        <el-tab-pane label="已改期" name="3" />
        <el-tab-pane label="已完成" name="4" />
        <el-tab-pane label="已结束" name="end" />
      </el-tabs>

      <div v-loading="loading">
        <el-empty v-if="!loading && list.length === 0" description="暂无面试安排" />
        <div v-for="iv in list" :key="iv.id" class="iv-card">
          <div class="iv-main" @click="openDetail(iv)">
            <div class="iv-title-row">
              <b>{{ iv.jobTitle || '职位' }}</b>
              <el-tag size="small" :type="statusTag(iv.status)">{{ iv.statusText || statusText(iv.status) }}</el-tag>
              <el-tag size="small" type="info" effect="plain">第 {{ iv.round }} 轮 · {{ iv.interviewTypeText || interviewTypeText(iv.interviewType) }}</el-tag>
            </div>
            <div class="meta">{{ iv.companyName || '-' }}<template v-if="iv.recruiterName"> · 面试官 {{ iv.recruiterName }}</template></div>
            <div class="meta">
              时间：{{ iv.startTime || '-' }}（约 {{ iv.durationMin || 30 }} 分钟）
              <template v-if="iv.address"> · 地点：{{ iv.address }}</template>
              <template v-if="iv.meetingUrl"> · 链接：{{ iv.meetingUrl }}</template>
            </div>
            <div class="meta" v-if="iv.rescheduleTime">期望改期：{{ iv.rescheduleTime }} {{ iv.rescheduleRemark || '' }}</div>
            <div class="meta" v-if="iv.declineReason">拒绝原因：{{ iv.declineReason }}</div>
          </div>
          <div class="iv-actions">
            <el-button size="small" @click="openDetail(iv)">详情</el-button>
            <template v-if="iv.status === 0 || iv.status === 3">
              <el-button size="small" type="primary" @click="onAccept(iv)">接受</el-button>
            </template>
            <template v-if="iv.status === 0 || iv.status === 3">
              <el-button size="small" type="danger" plain @click="openDecline(iv)">拒绝</el-button>
            </template>
            <template v-if="iv.status === 0 || iv.status === 1">
              <el-button size="small" type="warning" plain @click="openReschedule(iv)">申请改期</el-button>
            </template>
          </div>
        </div>
        <el-pagination
          v-if="total > 0"
          background
          layout="prev, pager, next, total"
          :total="total"
          :page-size="pageSize"
          :current-page="page"
          style="margin-top: 16px; justify-content: flex-end"
          @current-change="onPage"
        />
      </div>
    </el-card>

    <el-dialog v-model="detailDlg.visible" title="面试详情" width="560px">
      <div v-loading="detailDlg.loading">
        <el-descriptions v-if="detailDlg.data" :column="1" border size="small">
          <el-descriptions-item label="职位">{{ detailDlg.data.jobTitle || '-' }}</el-descriptions-item>
          <el-descriptions-item label="企业">{{ detailDlg.data.companyName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ detailDlg.data.statusText || statusText(detailDlg.data.status) }}</el-descriptions-item>
          <el-descriptions-item label="轮次/形式">第 {{ detailDlg.data.round }} 轮 · {{ detailDlg.data.interviewTypeText || interviewTypeText(detailDlg.data.interviewType) }}</el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ detailDlg.data.startTime || '-' }}（{{ detailDlg.data.durationMin || 30 }} 分钟）</el-descriptions-item>
          <el-descriptions-item label="地点">{{ detailDlg.data.address || '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="detailDlg.data.meetingUrl" label="面试链接">
            <a :href="detailDlg.data.meetingUrl" target="_blank" rel="noopener" style="color: #0aa59c">{{ detailDlg.data.meetingUrl }}</a>
          </el-descriptions-item>
          <el-descriptions-item label="联系人">{{ detailDlg.data.contactName || '-' }} {{ detailDlg.data.contactPhone || '' }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detailDlg.data.remark || '-' }}</el-descriptions-item>
          <el-descriptions-item label="期望改期">{{ detailDlg.data.rescheduleTime || '-' }} {{ detailDlg.data.rescheduleRemark || '' }}</el-descriptions-item>
          <el-descriptions-item label="拒绝原因">{{ detailDlg.data.declineReason || '-' }}</el-descriptions-item>
          <el-descriptions-item label="求职进展">{{ detailDlg.data.applicationStatusText || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <template v-if="detailDlg.data && (detailDlg.data.status === 0 || detailDlg.data.status === 3)">
          <el-button type="primary" @click="onAccept(detailDlg.data)">接受面试</el-button>
          <el-button type="danger" plain @click="openDecline(detailDlg.data)">拒绝</el-button>
        </template>
        <template v-if="detailDlg.data && (detailDlg.data.status === 0 || detailDlg.data.status === 1)">
          <el-button type="warning" plain @click="openReschedule(detailDlg.data)">申请改期</el-button>
        </template>
        <el-button @click="detailDlg.visible = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="declineDlg.visible" title="拒绝面试邀请" width="440px">
      <el-form label-width="80px">
        <el-form-item label="拒绝原因">
          <el-input v-model="declineDlg.reason" type="textarea" :rows="3" maxlength="255" show-word-limit placeholder="选填：说明拒绝原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="declineDlg.visible = false">取消</el-button>
        <el-button type="danger" :loading="declineDlg.loading" @click="submitDecline">确认拒绝</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rescheduleDlg.visible" title="申请改期" width="440px">
      <el-form label-width="90px">
        <el-form-item label="期望时间">
          <el-date-picker
            v-model="rescheduleDlg.time"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            format="YYYY-MM-DD HH:mm"
            placeholder="选择期望的面试时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="改期说明">
          <el-input v-model="rescheduleDlg.remark" type="textarea" :rows="3" maxlength="255" show-word-limit placeholder="选填：说明原因或方便的时间段" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rescheduleDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="rescheduleDlg.loading" @click="submitReschedule">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { applicationApi } from '@/api'

const STATUS_TEXT: Record<number, string> = { 0: '待确认', 1: '已接受', 2: '已拒绝', 3: '已改期', 4: '已完成', 5: '已取消' }
const TYPE_TEXT: Record<number, string> = { 1: '视频', 2: '现场', 3: '电话' }
function statusText(s?: number) {
  return STATUS_TEXT[s ?? -1] || '未知'
}
function interviewTypeText(t?: number) {
  return TYPE_TEXT[t ?? -1] || '面试'
}
function statusTag(s?: number) {
  if (s === 0) return 'warning'
  if (s === 1) return 'success'
  if (s === 2) return 'danger'
  if (s === 3) return 'warning'
  if (s === 4) return 'success'
  return 'info'
}

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const statusTab = ref('all')

async function load() {
  loading.value = true
  try {
    const params: any = { pageNum: page.value, pageSize }
    if (/^\d+$/.test(statusTab.value)) params.status = Number(statusTab.value)
    if (statusTab.value === 'end') params.status = 4
    const res = await applicationApi.myInterviews(params)
    list.value = (res && res.list) || []
    total.value = Number((res && res.total) || 0)
  } catch {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}
function onTab() {
  page.value = 1
  load()
}
function onPage(p: number) {
  page.value = p
  load()
}

const detailDlg = reactive<any>({ visible: false, loading: false, data: null })
async function openDetail(iv: any) {
  detailDlg.data = iv
  detailDlg.visible = true
  detailDlg.loading = true
  try {
    detailDlg.data = await applicationApi.myInterviewDetail(String(iv.id))
  } catch {
    /* 已 toast，保留列表数据 */
  } finally {
    detailDlg.loading = false
  }
}

async function onAccept(iv: any) {
  try {
    await ElMessageBox.confirm('确认接受该面试邀请？', '提示', { type: 'info' })
  } catch {
    return
  }
  try {
    const updated = await applicationApi.acceptInterview(String(iv.id))
    ElMessage.success('已接受面试邀请')
    if (detailDlg.visible) detailDlg.data = updated
    await load()
  } catch {
    /* 已 toast */
  }
}

const declineDlg = reactive<any>({ visible: false, loading: false, id: '', reason: '' })
function openDecline(iv: any) {
  declineDlg.id = String(iv.id)
  declineDlg.reason = ''
  declineDlg.visible = true
}
async function submitDecline() {
  declineDlg.loading = true
  try {
    await applicationApi.declineInterview(declineDlg.id, { reason: declineDlg.reason.trim() })
    declineDlg.visible = false
    detailDlg.visible = false
    ElMessage.success('已拒绝该面试邀请')
    await load()
  } catch {
    /* 已 toast */
  } finally {
    declineDlg.loading = false
  }
}

const rescheduleDlg = reactive<any>({ visible: false, loading: false, id: '', time: '', remark: '' })
function openReschedule(iv: any) {
  rescheduleDlg.id = String(iv.id)
  rescheduleDlg.time = ''
  rescheduleDlg.remark = ''
  rescheduleDlg.visible = true
}
async function submitReschedule() {
  if (!rescheduleDlg.time) {
    ElMessage.warning('请选择期望的面试时间')
    return
  }
  rescheduleDlg.loading = true
  try {
    await applicationApi.rescheduleInterview(rescheduleDlg.id, {
      rescheduleTime: rescheduleDlg.time,
      rescheduleRemark: rescheduleDlg.remark.trim()
    })
    rescheduleDlg.visible = false
    detailDlg.visible = false
    ElMessage.success('改期申请已提交，请等待招聘者回复')
    await load()
  } catch {
    /* 已 toast */
  } finally {
    rescheduleDlg.loading = false
  }
}

onMounted(load)
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.iv-card { display: flex; justify-content: space-between; align-items: center; gap: 16px; padding: 14px 4px; border-bottom: 1px solid #edf4f4; flex-wrap: wrap; }
.iv-main { flex: 1; min-width: 260px; cursor: pointer; }
.iv-title-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.meta { color: #5f7375; font-size: 13px; margin-top: 6px; line-height: 1.6; }
.iv-actions { display: flex; gap: 8px; flex-wrap: wrap; }
</style>
