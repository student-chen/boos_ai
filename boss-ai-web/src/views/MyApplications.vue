<template>
  <div class="page-card">
    <el-card>
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="我的求职进展" name="applications">
          <div class="filter-row">
            <el-select v-model="appQuery.status" placeholder="全部状态" clearable style="width: 140px" @change="loadApps(1)">
              <el-option v-for="(t, k) in appStatusOptions" :key="k" :label="t" :value="Number(k)" />
            </el-select>
            <el-button @click="loadApps(1)">刷新</el-button>
          </div>
          <div v-loading="appLoading">
            <el-empty v-if="!apps.length" description="暂无投递记录，去职位大厅看看吧" />
            <div v-for="a in apps" :key="a.id" class="row-card">
              <div class="row-main" @click="openAppDetail(a)">
                <div class="row-title">{{ a.job?.title || '职位已下架' }} <span class="salary">{{ a.job?.salaryText }}</span></div>
                <div class="muted">{{ a.company?.name }} · {{ a.job?.cityName }} · {{ a.sourceText }} · 投递于 {{ a.appliedAt }}</div>
                <div class="muted">编号 {{ a.applicationNo }}</div>
              </div>
              <div class="row-side">
                <el-tag :type="appStatusTag(a.status)">{{ a.statusText }}</el-tag>
                <div style="margin-top: 8px">
                  <el-button size="small" @click="openAppDetail(a)">详情</el-button>
                  <el-button v-if="a.status === 0" size="small" type="warning" @click="onWithdraw(a)">撤回</el-button>
                </div>
              </div>
            </div>
            <el-pagination v-if="appTotal > appPageSize" layout="prev, pager, next, total" :total="appTotal" :page-size="appPageSize" :current-page="appPageNum" style="margin-top: 12px; justify-content: center" @current-change="loadApps" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="我的面试" name="interviews">
          <div class="filter-row">
            <el-select v-model="ivQuery.status" placeholder="全部状态" clearable style="width: 140px" @change="loadIvs(1)">
              <el-option v-for="(t, k) in ivStatusOptions" :key="k" :label="t" :value="Number(k)" />
            </el-select>
            <el-button @click="loadIvs(1)">刷新</el-button>
          </div>
          <div v-loading="ivLoading">
            <el-empty v-if="!ivs.length" description="暂无面试安排" />
            <div v-for="iv in ivs" :key="iv.id" class="row-card">
              <div class="row-main">
                <div class="row-title">{{ iv.jobTitle || '职位' }} · 第 {{ iv.round }} 轮 <el-tag size="small" style="margin-left: 6px">{{ iv.interviewTypeText }}</el-tag></div>
                <div class="muted">{{ iv.companyName }} · {{ iv.startTime }}（{{ iv.durationMin }} 分钟）</div>
                <div class="muted">{{ iv.address || iv.meetingUrl || '面试地点待沟通' }}</div>
              </div>
              <div class="row-side">
                <el-tag :type="ivStatusTag(iv.status)">{{ iv.statusText }}</el-tag>
                <div style="margin-top: 8px; display: flex; gap: 6px; flex-wrap: wrap; justify-content: flex-end">
                  <el-button size="small" @click="openIvDetail(iv.id)">详情</el-button>
                  <el-button v-if="iv.status === 0" size="small" type="success" @click="onAccept(iv)">接受</el-button>
                  <el-button v-if="iv.status === 0 || iv.status === 3" size="small" type="danger" @click="openDecline(iv)">拒绝</el-button>
                  <el-button v-if="iv.status === 0 || iv.status === 1" size="small" type="warning" @click="openReschedule(iv)">申请改期</el-button>
                </div>
              </div>
            </div>
            <el-pagination v-if="ivTotal > ivPageSize" layout="prev, pager, next, total" :total="ivTotal" :page-size="ivPageSize" :current-page="ivPageNum" style="margin-top: 12px; justify-content: center" @current-change="loadIvs" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 进展详情 -->
    <el-dialog v-model="appDetailDlg.visible" title="求职进展详情" width="640px">
      <template v-if="appDetailDlg.data">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="职位">{{ appDetailDlg.data.job?.title }} · {{ appDetailDlg.data.job?.salaryText }}</el-descriptions-item>
          <el-descriptions-item label="企业">{{ appDetailDlg.data.company?.name }}</el-descriptions-item>
          <el-descriptions-item label="状态"><el-tag :type="appStatusTag(appDetailDlg.data.status)">{{ appDetailDlg.data.statusText }}</el-tag></el-descriptions-item>
          <el-descriptions-item label="投递时间">{{ appDetailDlg.data.appliedAt }}</el-descriptions-item>
          <el-descriptions-item label="招聘者">{{ appDetailDlg.data.recruiter?.name }} {{ appDetailDlg.data.recruiter?.positionTitle }}</el-descriptions-item>
          <el-descriptions-item label="来源">{{ appDetailDlg.data.sourceText }}</el-descriptions-item>
          <el-descriptions-item label="打招呼语" :span="2">{{ appDetailDlg.data.greeting || '无' }}</el-descriptions-item>
        </el-descriptions>
        <div class="sec-title">状态时间线</div>
        <el-timeline>
          <el-timeline-item v-for="(t, i) in appDetailDlg.data.timeline || []" :key="i" :timestamp="t.createdAt">
            <b>{{ t.statusText }}</b> <span class="muted">{{ t.operatorRoleText }} · {{ t.remark }}</span>
          </el-timeline-item>
        </el-timeline>
        <template v-if="appDetailDlg.data.interviews?.length">
          <div class="sec-title">面试记录</div>
          <div v-for="iv in appDetailDlg.data.interviews" :key="iv.id" class="muted" style="margin-bottom: 6px">
            第 {{ iv.round }} 轮 · {{ iv.interviewTypeText }} · {{ iv.startTime }}（{{ iv.durationMin }}分钟） · {{ iv.statusText }}
            <el-button link type="primary" @click="openIvDetail(iv.id)">查看</el-button>
          </div>
        </template>
      </template>
    </el-dialog>

    <!-- 面试详情 -->
    <el-dialog v-model="ivDetailDlg.visible" title="面试详情" width="600px">
      <el-descriptions v-if="ivDetailDlg.data" :column="2" border size="small">
        <el-descriptions-item label="职位">{{ ivDetailDlg.data.jobTitle }}</el-descriptions-item>
        <el-descriptions-item label="企业">{{ ivDetailDlg.data.companyName }}</el-descriptions-item>
        <el-descriptions-item label="轮次">第 {{ ivDetailDlg.data.round }} 轮 · {{ ivDetailDlg.data.interviewTypeText }}</el-descriptions-item>
        <el-descriptions-item label="状态"><el-tag :type="ivStatusTag(ivDetailDlg.data.status)">{{ ivDetailDlg.data.statusText }}</el-tag></el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ ivDetailDlg.data.startTime }}</el-descriptions-item>
        <el-descriptions-item label="时长">{{ ivDetailDlg.data.durationMin }} 分钟</el-descriptions-item>
        <el-descriptions-item label="地址" :span="2">{{ ivDetailDlg.data.address || '-' }}</el-descriptions-item>
        <el-descriptions-item label="会议链接" :span="2">{{ ivDetailDlg.data.meetingUrl || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系人">{{ ivDetailDlg.data.contactName || '-' }} {{ ivDetailDlg.data.contactPhone || '' }}</el-descriptions-item>
        <el-descriptions-item label="招聘者">{{ ivDetailDlg.data.recruiterName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ ivDetailDlg.data.remark || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="ivDetailDlg.data.declineReason" label="拒绝/取消原因" :span="2">{{ ivDetailDlg.data.declineReason }}</el-descriptions-item>
        <el-descriptions-item v-if="ivDetailDlg.data.rescheduleTime" label="申请改期" :span="2">{{ ivDetailDlg.data.rescheduleTime }} {{ ivDetailDlg.data.rescheduleRemark }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <!-- 拒绝 -->
    <el-dialog v-model="declineDlg.visible" title="拒绝面试邀请" width="420px">
      <el-input v-model="declineDlg.reason" type="textarea" :rows="3" maxlength="255" placeholder="请填写拒绝原因（选填）" />
      <template #footer>
        <el-button @click="declineDlg.visible = false">取消</el-button>
        <el-button type="danger" @click="submitDecline">确认拒绝</el-button>
      </template>
    </el-dialog>

    <!-- 改期 -->
    <el-dialog v-model="rescheduleDlg.visible" title="申请改期" width="440px">
      <el-form label-width="90px">
        <el-form-item label="期望时间">
          <el-date-picker v-model="rescheduleDlg.time" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选择期望面试时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="改期说明">
          <el-input v-model="rescheduleDlg.remark" type="textarea" :rows="3" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rescheduleDlg.visible = false">取消</el-button>
        <el-button type="primary" @click="submitReschedule">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRoute } from 'vue-router'
import { applicationApi } from '@/api'

const route = useRoute()
const tab = ref<'applications' | 'interviews'>(route.query.tab === 'interviews' ? 'interviews' : 'applications')

const appStatusOptions: Record<string, string> = { '0': '已投递', '1': '已查看', '2': '沟通中', '3': '面试中', '4': '已录用', '5': '不合适', '6': '已关闭', '7': '已撤回' }
const ivStatusOptions: Record<string, string> = { '0': '待确认', '1': '已接受', '2': '已拒绝', '3': '改期申请中', '4': '已取消', '5': '已完成', '6': '已爽约' }
function appStatusTag(s: number) {
  return s === 0 ? 'info' : s === 1 ? '' : s === 2 ? '' : s === 3 ? 'warning' : s === 4 ? 'success' : s === 5 ? 'danger' : 'info'
}
function ivStatusTag(s: number) {
  return s === 0 ? 'warning' : s === 1 ? 'success' : s === 2 ? 'danger' : s === 3 ? 'warning' : s === 4 ? 'info' : s === 5 ? 'success' : 'info'
}

// applications
const appLoading = ref(false)
const apps = ref<any[]>([])
const appTotal = ref(0)
const appPageNum = ref(1)
const appPageSize = ref(10)
const appQuery = reactive<any>({ status: undefined })
async function loadApps(p = 1) {
  appLoading.value = true
  try {
    const params: any = { pageNum: p, pageSize: appPageSize.value }
    if (appQuery.status !== undefined && appQuery.status !== '' && appQuery.status !== null) params.status = appQuery.status
    const r = await applicationApi.myApplications(params)
    apps.value = r.list || []
    appTotal.value = Number(r.total) || 0
    appPageNum.value = p
  } catch { /* toast */ } finally { appLoading.value = false }
}
async function onWithdraw(a: any) {
  try {
    await ElMessageBox.confirm('确定撤回该投递？仅未查看且 24 小时内的投递可撤回。', '提示', { type: 'warning' })
    await applicationApi.withdraw(String(a.id))
    ElMessage.success('已撤回')
    await loadApps(appPageNum.value)
  } catch { /* cancel or toast */ }
}
const appDetailDlg = reactive<any>({ visible: false, data: null })
async function openAppDetail(a: any) {
  try {
    appDetailDlg.data = await applicationApi.myApplicationDetail(String(a.id))
    appDetailDlg.visible = true
  } catch { /* toast */ }
}

// interviews
const ivLoading = ref(false)
const ivs = ref<any[]>([])
const ivTotal = ref(0)
const ivPageNum = ref(1)
const ivPageSize = ref(10)
const ivQuery = reactive<any>({ status: undefined })
async function loadIvs(p = 1) {
  ivLoading.value = true
  try {
    const params: any = { pageNum: p, pageSize: ivPageSize.value }
    if (ivQuery.status !== undefined && ivQuery.status !== '' && ivQuery.status !== null) params.status = ivQuery.status
    const r = await applicationApi.myInterviews(params)
    ivs.value = r.list || []
    ivTotal.value = Number(r.total) || 0
    ivPageNum.value = p
  } catch { /* toast */ } finally { ivLoading.value = false }
}
const ivDetailDlg = reactive<any>({ visible: false, data: null })
async function openIvDetail(id: string) {
  try {
    ivDetailDlg.data = await applicationApi.myInterviewDetail(String(id))
    ivDetailDlg.visible = true
  } catch { /* toast */ }
}
async function onAccept(iv: any) {
  try {
    await applicationApi.acceptInterview(String(iv.id))
    ElMessage.success('已接受面试邀请')
    await loadIvs(ivPageNum.value)
  } catch { /* toast */ }
}
const declineDlg = reactive<any>({ visible: false, id: '', reason: '' })
function openDecline(iv: any) {
  declineDlg.id = String(iv.id)
  declineDlg.reason = ''
  declineDlg.visible = true
}
async function submitDecline() {
  try {
    await applicationApi.declineInterview(declineDlg.id, { reason: declineDlg.reason })
    declineDlg.visible = false
    ElMessage.success('已拒绝面试邀请')
    loadIvs(ivPageNum.value)
  } catch { /* toast */ }
}
const rescheduleDlg = reactive<any>({ visible: false, id: '', time: '', remark: '' })
function openReschedule(iv: any) {
  rescheduleDlg.id = String(iv.id)
  rescheduleDlg.time = ''
  rescheduleDlg.remark = ''
  rescheduleDlg.visible = true
}
async function submitReschedule() {
  if (!rescheduleDlg.time) {
    ElMessage.warning('请选择期望时间')
    return
  }
  try {
    await applicationApi.rescheduleInterview(rescheduleDlg.id, { rescheduleTime: rescheduleDlg.time, rescheduleRemark: rescheduleDlg.remark })
    rescheduleDlg.visible = false
    ElMessage.success('已提交改期申请')
    await loadIvs(ivPageNum.value)
  } catch { /* toast */ }
}

function onTab(name: any) {
  if (name === 'interviews') loadIvs(1)
  else loadApps(1)
}

onMounted(() => {
  loadApps(1)
  loadIvs(1)
})
</script>

<style scoped>
.filter-row { display: flex; gap: 10px; margin-bottom: 12px; align-items: center; }
.row-card { display: flex; justify-content: space-between; gap: 16px; padding: 14px; border: 1px solid #e8f0f0; border-radius: 8px; margin-bottom: 10px; }
.row-main { cursor: pointer; flex: 1; }
.row-title { font-weight: 600; font-size: 15px; margin-bottom: 6px; }
.salary { color: #f56c6c; margin-left: 8px; }
.row-side { text-align: right; flex-shrink: 0; }
.muted { color: #8fa2a3; font-size: 12px; margin-top: 3px; }
.sec-title { font-weight: 600; margin: 14px 0 8px; }
</style>
