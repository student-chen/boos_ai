<template>
  <div class="page-card">
    <el-card>
      <div class="stats-bar" v-if="stats">
        <div v-for="s in stats.list || []" :key="s.status" class="stat-item" :class="{ active: appQuery.status === s.status }" @click="quickFilter(s.status)">
          <div class="num">{{ s.count }}</div>
          <div class="lbl">{{ s.statusText }}</div>
        </div>
        <div class="stat-item today">
          <div class="num">{{ stats.todayNew }}</div>
          <div class="lbl">今日新增</div>
        </div>
      </div>

      <el-tabs v-model="tab" @tab-change="onTab">
        <!-- 候选人 -->
        <el-tab-pane label="投递候选人" name="apps">
          <div class="filter-row">
            <el-select v-model="appQuery.status" placeholder="全部状态" clearable style="width: 130px" @change="loadApps(1)">
              <el-option v-for="(t, k) in appStatusOptions" :key="k" :label="t" :value="Number(k)" />
            </el-select>
            <el-select v-model="appQuery.jobId" placeholder="全部职位" clearable style="width: 220px" @change="loadApps(1)">
              <el-option v-for="j in jobs" :key="j.id" :label="j.title" :value="j.id" />
            </el-select>
            <el-input v-model="appQuery.keyword" placeholder="候选人/职位关键词" clearable style="width: 200px" @keyup.enter="loadApps(1)" />
            <el-button type="primary" @click="loadApps(1)">查询</el-button>
            <el-radio-group v-model="appView" size="small" style="margin-left: auto" @change="onAppViewChange">
              <el-radio-button label="list">列表</el-radio-button>
              <el-radio-button label="board">看板</el-radio-button>
            </el-radio-group>
          </div>
          <div v-if="appView === 'board'" v-loading="boardLoading" class="board-wrap">
            <div class="board">
              <div v-for="col in boardCols" :key="col.status" class="board-col">
                <div class="board-col-head">
                  <span>{{ col.label }}</span>
                  <el-tag size="small" :type="col.tag" round>{{ col.items.length }}</el-tag>
                </div>
                <div class="board-col-body">
                  <el-empty v-if="!col.items.length" description="暂无" :image-size="40" />
                  <div v-for="a in col.items" :key="a.id" class="k-card">
                    <div class="k-title">
                      {{ a.candidate?.nickname || '候选人' }}
                      <el-tag size="small" type="warning">匹配 {{ a.matchScore }}</el-tag>
                    </div>
                    <div class="muted">{{ a.job?.title }} · {{ a.job?.salaryText }}</div>
                    <div class="muted">{{ a.candidate?.workYearsText }} · {{ a.candidate?.degreeText }} · {{ a.appliedAt }}</div>
                    <div class="k-actions">
                      <el-button size="small" @click="openAppDetail(a)">详情</el-button>
                      <el-button size="small" type="success" plain @click="openChat(a)">沟通</el-button>
                      <el-button size="small" type="primary" @click="openCreateInterview(a)">面试</el-button>
                    </div>
                  </div>
                </div>
              </div>
            </div>
            <div class="muted" style="margin-top: 8px">看板展示最近 {{ boardApps.length }} 条投递（最多 100 条），可按上方职位/关键词筛选后刷新。</div>
          </div>
          <div v-else v-loading="appLoading">
            <el-empty v-if="!apps.length" description="暂无投递候选人" />
            <div v-for="a in apps" :key="a.id" class="row-card">
              <div class="row-main">
                <div class="row-title">
                  {{ a.candidate?.nickname || '候选人' }}
                  <span class="muted" style="margin-left: 8px">{{ a.candidate?.age ? a.candidate.age + '岁' : '' }} · {{ a.candidate?.workYearsText }} · {{ a.candidate?.degreeText }} · {{ a.candidate?.cityName || '-' }}</span>
                  <el-tag size="small" type="warning" style="margin-left: 8px">匹配 {{ a.matchScore }}</el-tag>
                </div>
                <div class="muted">投递：{{ a.job?.title }} · {{ a.job?.salaryText }} · {{ a.sourceText }} · {{ a.appliedAt }}</div>
                <div class="muted">
                  <span v-for="r in a.matchReason || []" :key="r" class="reason">{{ r }}</span>
                  <span v-if="a.lastChatAt"> · 最后沟通 {{ a.lastChatAt }}</span>
                </div>
                <div v-if="a.greeting" class="greeting">“{{ a.greeting }}”</div>
              </div>
              <div class="row-side">
                <el-tag :type="appStatusTag(a.status)">{{ a.statusText }}</el-tag>
                <div class="actions">
                  <el-button size="small" @click="openAppDetail(a)">详情</el-button>
                  <el-button size="small" type="success" plain @click="openChat(a)">沟通</el-button>
                  <el-button size="small" type="primary" @click="openCreateInterview(a)">发起面试</el-button>
                </div>
                <div class="actions" style="margin-top: 6px">
                  <el-button v-if="canTo(a.status, 2)" size="small" @click="changeStatus(a, 2)">设为沟通中</el-button>
                  <el-button v-if="canTo(a.status, 4)" size="small" type="success" @click="changeStatus(a, 4)">录用</el-button>
                  <el-button v-if="canTo(a.status, 5)" size="small" type="danger" @click="changeStatus(a, 5)">不合适</el-button>
                  <el-button v-if="canTo(a.status, 6)" size="small" type="info" @click="changeStatus(a, 6)">关闭</el-button>
                </div>
              </div>
            </div>
            <el-pagination v-if="appTotal > appPageSize" layout="prev, pager, next, total" :total="appTotal" :page-size="appPageSize" :current-page="appPageNum" style="margin-top: 12px; justify-content: center" @current-change="loadApps" />
          </div>
        </el-tab-pane>

        <!-- 面试 -->
        <el-tab-pane label="面试管理" name="interviews">
          <div class="filter-row">
            <el-select v-model="ivQuery.status" placeholder="全部状态" clearable style="width: 130px" @change="loadIvs(1)">
              <el-option v-for="(t, k) in ivStatusOptions" :key="k" :label="t" :value="Number(k)" />
            </el-select>
            <el-select v-model="ivQuery.jobId" placeholder="全部职位" clearable style="width: 220px" @change="loadIvs(1)">
              <el-option v-for="j in jobs" :key="j.id" :label="j.title" :value="j.id" />
            </el-select>
            <el-date-picker v-model="ivRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="loadIvs(1)" />
            <el-button type="primary" @click="loadIvs(1)">查询</el-button>
          </div>
          <div v-loading="ivLoading">
            <el-empty v-if="!ivs.length" description="暂无面试安排" />
            <div v-for="iv in ivs" :key="iv.id" class="row-card">
              <div class="row-main">
                <div class="row-title">{{ iv.candidate?.nickname || '候选人' }} · {{ iv.jobTitle }} · 第 {{ iv.round }} 轮 <el-tag size="small" style="margin-left: 6px">{{ iv.interviewTypeText }}</el-tag></div>
                <div class="muted">{{ iv.startTime }}（{{ iv.durationMin }} 分钟） · {{ iv.address || iv.meetingUrl || '地点待定' }}</div>
                <div class="muted">联系人 {{ iv.contactName }} {{ iv.contactPhone }} · 反馈 {{ iv.feedbacks?.length || 0 }} 条</div>
              </div>
              <div class="row-side">
                <el-tag :type="ivStatusTag(iv.status)">{{ iv.statusText }}</el-tag>
                <div class="actions">
                  <el-button size="small" @click="openIvDetail(iv.id)">详情</el-button>
                  <el-button v-if="iv.status === 0 || iv.status === 1 || iv.status === 3" size="small" @click="openEditInterview(iv)">改期/修改</el-button>
                  <el-button v-if="iv.status === 1" size="small" type="success" @click="onComplete(iv)">标记完成</el-button>
                  <el-button v-if="iv.status !== 4 && iv.status !== 5" size="small" type="danger" @click="onCancelIv(iv)">取消</el-button>
                  <el-button v-if="iv.status === 1 || iv.status === 5" size="small" type="warning" @click="openFeedback(iv)">面试反馈</el-button>
                </div>
              </div>
            </div>
            <el-pagination v-if="ivTotal > ivPageSize" layout="prev, pager, next, total" :total="ivTotal" :page-size="ivPageSize" :current-page="ivPageNum" style="margin-top: 12px; justify-content: center" @current-change="loadIvs" />
          </div>
        </el-tab-pane>

        <!-- 收藏 -->
        <el-tab-pane label="收藏的候选人" name="favorites">
          <div class="filter-row">
            <el-input v-model="favAdd.userId" placeholder="候选人 userId" style="width: 140px" />
            <el-select v-model="favAdd.jobId" placeholder="关联职位（选填）" clearable style="width: 220px">
              <el-option v-for="j in jobs" :key="j.id" :label="j.title" :value="j.id" />
            </el-select>
            <el-input v-model="favAdd.note" placeholder="备注" style="width: 180px" />
            <el-button type="primary" @click="addFavorite">收藏候选人</el-button>
          </div>
          <div v-loading="favLoading">
            <el-empty v-if="!favs.length" description="暂无收藏候选人" />
            <div v-for="f in favs" :key="f.id" class="row-card">
              <div class="row-main">
                <div class="row-title">{{ f.candidate?.nickname || '候选人' }} <span class="muted" style="margin-left: 8px">{{ f.candidate?.age ? f.candidate.age + '岁' : '' }} · {{ f.candidate?.workYearsText }} · {{ f.candidate?.degreeText }}</span></div>
                <div class="muted">关联职位：{{ f.jobTitle || '未关联' }} · 备注：{{ f.note || '无' }} · 收藏于 {{ f.createdAt }}</div>
                <div style="margin-top: 4px">
                  <el-tag v-for="t in f.tags || []" :key="t" size="small" style="margin-right: 6px">{{ t }}</el-tag>
                </div>
              </div>
              <div class="row-side">
                <div class="actions">
                  <el-button size="small" @click="openEditFav(f)">编辑备注</el-button>
                  <el-button size="small" type="danger" @click="removeFavorite(f)">取消收藏</el-button>
                </div>
              </div>
            </div>
            <el-pagination v-if="favTotal > favPageSize" layout="prev, pager, next, total" :total="favTotal" :page-size="favPageSize" :current-page="favPageNum" style="margin-top: 12px; justify-content: center" @current-change="loadFavs" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 候选人详情 -->
    <el-dialog v-model="detailDlg.visible" title="候选人投递详情" width="800px">
      <template v-if="detailDlg.data">
        <div class="row-title">
          {{ detailDlg.data.candidate?.name }} · {{ detailDlg.data.job?.title }}
          <el-tag style="margin-left: 8px" :type="appStatusTag(detailDlg.data.status)">{{ detailDlg.data.statusText }}</el-tag>
        </div>
        <el-descriptions :column="3" border size="small" style="margin-top: 10px">
          <el-descriptions-item label="性别">{{ detailDlg.data.candidate?.gender === 1 ? '男' : detailDlg.data.candidate?.gender === 2 ? '女' : '-' }}</el-descriptions-item>
          <el-descriptions-item label="年龄">{{ detailDlg.data.candidate?.age ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="电话">{{ detailDlg.data.candidate?.phone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="经验">{{ detailDlg.data.candidate?.workYearsText || '-' }}</el-descriptions-item>
          <el-descriptions-item label="学历">{{ detailDlg.data.candidate?.degreeText || '-' }}</el-descriptions-item>
          <el-descriptions-item label="城市">{{ detailDlg.data.candidate?.cityName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="打招呼语" :span="3">{{ detailDlg.data.greeting || '无' }}</el-descriptions-item>
          <el-descriptions-item label="自评" :span="3">{{ detailDlg.data.candidate?.selfIntro || '-' }}</el-descriptions-item>
        </el-descriptions>

        <template v-if="detailDlg.data.resume">
          <div class="sec-title">简历（{{ detailDlg.data.resume.resume?.title }}）</div>
          <div v-if="detailDlg.data.resume.intentions?.length" class="muted">
            <div v-for="it in detailDlg.data.resume.intentions" :key="it.cityCode + it.categoryId">期望：{{ it.cityName }} · {{ it.categoryName }} · {{ it.salaryText }} · {{ it.jobTypeText }}</div>
          </div>
          <div v-for="w in detailDlg.data.resume.works || []" :key="w.id" class="muted"><b>{{ w.companyName }}</b> · {{ w.positionTitle }}（{{ w.startYm }} ~ {{ w.isCurrent === 1 ? '至今' : w.endYm }}）{{ w.description }}</div>
          <div v-for="e in detailDlg.data.resume.educations || []" :key="e.id" class="muted"><b>{{ e.school }}</b> · {{ e.major }} · {{ e.degreeText }}（{{ e.startYm }} ~ {{ e.endYm || '至今' }}）</div>
          <div v-for="p in detailDlg.data.resume.projects || []" :key="p.id" class="muted"><b>{{ p.projectName }}</b> · {{ p.roleName }}（{{ p.startYm }} ~ {{ p.endYm || '至今' }}）{{ p.description }}</div>
          <div style="margin-top: 6px">
            <el-tag v-for="s in detailDlg.data.resume.skills || []" :key="s.id" size="small" style="margin-right: 6px">{{ s.skillName }}</el-tag>
          </div>
          <div v-for="a in detailDlg.data.resume.attachments || []" :key="a.id" class="muted" style="margin-top: 6px">附件：{{ a.fileName }} <el-tag v-if="a.isDefault === 1" size="small" type="success">默认</el-tag></div>
        </template>

        <div class="sec-title">状态时间线</div>
        <el-timeline>
          <el-timeline-item v-for="(t, i) in detailDlg.data.timeline || []" :key="i" :timestamp="t.createdAt">
            <b>{{ t.statusText }}</b> <span class="muted">{{ t.operatorRoleText }} · {{ t.remark }}</span>
          </el-timeline-item>
        </el-timeline>
        <template v-if="detailDlg.data.interviews?.length">
          <div class="sec-title">面试记录</div>
          <div v-for="iv in detailDlg.data.interviews" :key="iv.id" class="muted" style="margin-bottom: 6px">
            第 {{ iv.round }} 轮 · {{ iv.interviewTypeText }} · {{ iv.startTime }} · {{ iv.statusText }}
            <el-button link type="primary" @click="openIvDetail(iv.id)">查看</el-button>
          </div>
        </template>
      </template>
    </el-dialog>

    <!-- 发起/修改面试 -->
    <el-dialog v-model="ivForm.visible" :title="ivForm.id ? '修改面试安排' : '发起面试'" width="560px">
      <el-form label-width="100px">
        <el-form-item label="轮次"><el-input-number v-model="ivForm.round" :min="1" :max="10" /></el-form-item>
        <el-form-item label="面试形式">
          <el-select v-model="ivForm.interviewType" style="width: 100%">
            <el-option label="现场" :value="1" /><el-option label="视频" :value="2" /><el-option label="电话" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始时间">
          <el-date-picker v-model="ivForm.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选择面试时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="时长（分钟）"><el-input-number v-model="ivForm.durationMin" :min="15" :max="480" :step="15" /></el-form-item>
        <el-form-item label="地址"><el-input v-model="ivForm.address" /></el-form-item>
        <el-form-item label="会议链接"><el-input v-model="ivForm.meetingUrl" /></el-form-item>
        <el-form-item label="联系人"><el-input v-model="ivForm.contactName" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="ivForm.contactPhone" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="ivForm.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="ivForm.visible = false">取消</el-button>
        <el-button type="primary" @click="submitInterview">保存</el-button>
      </template>
    </el-dialog>

    <!-- 面试详情 -->
    <el-dialog v-model="ivDetailDlg.visible" title="面试详情" width="640px">
      <template v-if="ivDetailDlg.data">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="候选人">{{ ivDetailDlg.data.candidate?.nickname }} {{ ivDetailDlg.data.candidate?.phone }}</el-descriptions-item>
          <el-descriptions-item label="职位">{{ ivDetailDlg.data.jobTitle }}</el-descriptions-item>
          <el-descriptions-item label="轮次">第 {{ ivDetailDlg.data.round }} 轮 · {{ ivDetailDlg.data.interviewTypeText }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ ivDetailDlg.data.statusText }}</el-descriptions-item>
          <el-descriptions-item label="时间">{{ ivDetailDlg.data.startTime }}（{{ ivDetailDlg.data.durationMin }}分钟）</el-descriptions-item>
          <el-descriptions-item label="联系">{{ ivDetailDlg.data.contactName }} {{ ivDetailDlg.data.contactPhone }}</el-descriptions-item>
          <el-descriptions-item label="地址" :span="2">{{ ivDetailDlg.data.address || '-' }}</el-descriptions-item>
          <el-descriptions-item label="会议链接" :span="2">{{ ivDetailDlg.data.meetingUrl || '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="ivDetailDlg.data.rescheduleTime" label="求职者申请改期" :span="2">{{ ivDetailDlg.data.rescheduleTime }} {{ ivDetailDlg.data.rescheduleRemark }}</el-descriptions-item>
          <el-descriptions-item v-if="ivDetailDlg.data.declineReason" label="拒绝/取消原因" :span="2">{{ ivDetailDlg.data.declineReason }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ ivDetailDlg.data.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
        <div class="sec-title">面试反馈</div>
        <el-empty v-if="!ivDetailDlg.data.feedbacks?.length" description="暂无反馈" :image-size="50" />
        <div v-for="f in ivDetailDlg.data.feedbacks || []" :key="f.id" class="muted">
          {{ f.interviewerName }}：{{ f.resultText }} · 评分 {{ f.rating || '-' }} · {{ f.comment }}（{{ f.createdAt }}）
        </div>
      </template>
    </el-dialog>

    <!-- 反馈 -->
    <el-dialog v-model="fbDlg.visible" title="提交面试反馈" width="460px">
      <el-form label-width="80px">
        <el-form-item label="结果">
          <el-select v-model="fbDlg.result" style="width: 100%">
            <el-option label="通过" :value="1" /><el-option label="待定" :value="2" /><el-option label="不通过" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="评分"><el-rate v-model="fbDlg.rating" /></el-form-item>
        <el-form-item label="评价"><el-input v-model="fbDlg.comment" type="textarea" :rows="3" maxlength="1000" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="fbDlg.visible = false">取消</el-button>
        <el-button type="primary" @click="submitFeedback">提交</el-button>
      </template>
    </el-dialog>

    <!-- 收藏编辑 -->
    <el-dialog v-model="favEdit.visible" title="编辑候选人备注" width="460px">
      <el-form label-width="70px">
        <el-form-item label="备注"><el-input v-model="favEdit.note" type="textarea" :rows="3" maxlength="500" /></el-form-item>
        <el-form-item label="标签"><el-input v-model="favEdit.tagsText" placeholder="用逗号分隔，如：Java,后端" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="favEdit.visible = false">取消</el-button>
        <el-button type="primary" @click="submitEditFav">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { applicationApi, imApi, jobApi } from '@/api'

const route = useRoute()
const router = useRouter()

const initTab = route.query.tab === 'interviews' || route.query.tab === 'favorites' ? route.query.tab : 'apps'
const tab = ref<'apps' | 'interviews' | 'favorites'>(initTab)
const jobs = ref<any[]>([])
const stats = ref<any>(null)

const appStatusOptions: Record<string, string> = { '0': '已投递', '1': '已查看', '2': '沟通中', '3': '面试中', '4': '已录用', '5': '不合适', '6': '已关闭', '7': '已撤回' }
const ivStatusOptions: Record<string, string> = { '0': '待确认', '1': '已接受', '2': '已拒绝', '3': '改期申请中', '4': '已取消', '5': '已完成', '6': '已爽约' }
function appStatusTag(s: number) {
  return s === 4 ? 'success' : s === 5 ? 'danger' : s === 3 ? 'warning' : s === 2 ? '' : 'info'
}
function ivStatusTag(s: number) {
  return s === 0 ? 'warning' : s === 1 ? 'success' : s === 2 ? 'danger' : s === 3 ? 'warning' : s === 5 ? 'success' : 'info'
}
function canTo(from: number, to: number) {
  if (to === 2) return from === 0 || from === 1 || from === 3
  if (to === 4) return from === 3
  if (to === 5) return from === 0 || from === 1 || from === 2 || from === 3
  if (to === 6) return from === 0 || from === 1 || from === 2
  return false
}

async function loadStats() {
  try {
    stats.value = await applicationApi.recruiterStats()
  } catch { /* toast */ }
}
function quickFilter(status: number) {
  tab.value = 'apps'
  appView.value = 'list'
  appQuery.status = status
  loadApps(1)
}

// apps
const appLoading = ref(false)
const apps = ref<any[]>([])
const appTotal = ref(0)
const appPageNum = ref(1)
const appPageSize = ref(10)
const appQuery = reactive<any>({ status: undefined, jobId: undefined, keyword: '' })
const appView = ref<'list' | 'board'>('list')
const boardLoading = ref(false)
const boardApps = ref<any[]>([])
const boardStatuses = [0, 1, 2, 3, 4, 5, 6]
const boardCols = computed(() =>
  boardStatuses.map((s) => ({
    status: s,
    label: appStatusOptions[String(s)],
    tag: appStatusTag(s),
    items: boardApps.value.filter((a) => Number(a.status) === s)
  }))
)
async function loadBoard() {
  boardLoading.value = true
  try {
    const params: any = { pageNum: 1, pageSize: 100 }
    if (appQuery.jobId) params.jobId = appQuery.jobId
    if (appQuery.keyword) params.keyword = appQuery.keyword
    const r = await applicationApi.recruiterApplications(params)
    boardApps.value = r.list || []
  } catch { /* toast */ } finally { boardLoading.value = false }
}
function onAppViewChange(v: any) {
  if (v === 'board') loadBoard()
  else loadApps(1)
}
async function loadApps(p = 1) {
  if (appView.value === 'board') {
    await loadBoard()
    return
  }
  appLoading.value = true
  try {
    const params: any = { pageNum: p, pageSize: appPageSize.value }
    if (appQuery.status !== undefined && appQuery.status !== null && appQuery.status !== '') params.status = appQuery.status
    if (appQuery.jobId) params.jobId = appQuery.jobId
    if (appQuery.keyword) params.keyword = appQuery.keyword
    const r = await applicationApi.recruiterApplications(params)
    apps.value = r.list || []
    appTotal.value = Number(r.total) || 0
    appPageNum.value = p
  } catch { /* toast */ } finally { appLoading.value = false }
}

const detailDlg = reactive<any>({ visible: false, data: null })
async function openChat(a: any) {
  const jobId = String(a?.job?.id || a?.jobId || '')
  const userId = String(a?.userId || a?.candidate?.userId || '')
  if (!jobId || !userId) {
    ElMessage.warning('缺少职位或候选人信息，无法发起沟通')
    return
  }
  try {
    const r = await imApi.createConversation({ jobId, userId })
    await router.push({ path: '/recruiter/messages', query: { convId: String(r.convId) } })
  } catch {
    /* 已 toast */
  }
}
async function openAppDetail(a: any) {
  try {
    detailDlg.data = await applicationApi.recruiterApplicationDetail(String(a.id))
    detailDlg.visible = true
    if (a.status === 0) {
      await applicationApi.markApplicationViewed(String(a.id))
      refreshAll()
    }
  } catch { /* toast */ }
}
async function changeStatus(a: any, to: number) {
  try {
    const prompt = to === 4 ? '确认录用该候选人？' : to === 5 ? '确认标记为不合适？' : to === 6 ? '确认关闭该求职进展？' : '确认设为沟通中？'
    const { value } = await ElMessageBox.prompt(prompt, '变更状态', { inputPlaceholder: '备注（选填）', inputValue: '', confirmButtonText: '确定' }).catch(() => ({ value: null }))
    if (value === null) return
    await applicationApi.updateApplicationStatus(String(a.id), { toStatus: to, remark: value || undefined })
    ElMessage.success('状态已更新')
    refreshAll()
  } catch { /* toast */ }
}

// interviews
const ivLoading = ref(false)
const ivs = ref<any[]>([])
const ivTotal = ref(0)
const ivPageNum = ref(1)
const ivPageSize = ref(10)
const ivQuery = reactive<any>({ status: undefined, jobId: undefined })
const ivRange = ref<any>(null)
async function loadIvs(p = 1) {
  ivLoading.value = true
  try {
    const params: any = { pageNum: p, pageSize: ivPageSize.value }
    if (ivQuery.status !== undefined && ivQuery.status !== null && ivQuery.status !== '') params.status = ivQuery.status
    if (ivQuery.jobId) params.jobId = ivQuery.jobId
    if (ivRange.value?.length === 2) {
      params.startDate = ivRange.value[0]
      params.endDate = ivRange.value[1]
    }
    const r = await applicationApi.recruiterInterviews(params)
    ivs.value = r.list || []
    ivTotal.value = Number(r.total) || 0
    ivPageNum.value = p
  } catch { /* toast */ } finally { ivLoading.value = false }
}

const ivForm = reactive<any>({ visible: false, id: '', applicationId: '', round: 1, interviewType: 2, startTime: '', durationMin: 60, address: '', meetingUrl: '', contactName: '', contactPhone: '', remark: '', mode: 'create' })
function openCreateInterview(a: any) {
  Object.assign(ivForm, {
    visible: true, id: '', applicationId: String(a.id), round: 1, interviewType: 2, startTime: '', durationMin: 60,
    address: '', meetingUrl: '', contactName: '', contactPhone: '', remark: '', mode: 'create'
  })
}
function openEditInterview(iv: any) {
  Object.assign(ivForm, {
    visible: true, id: String(iv.id), applicationId: String(iv.applicationId), round: iv.round || 1, interviewType: iv.interviewType || 1,
    startTime: iv.startTime, durationMin: iv.durationMin || 60, address: iv.address || '', meetingUrl: iv.meetingUrl || '',
    contactName: iv.contactName || '', contactPhone: iv.contactPhone || '', remark: iv.remark || '', mode: 'edit'
  })
}
async function submitInterview() {
  if (!ivForm.startTime) {
    ElMessage.warning('请选择面试时间')
    return
  }
  try {
    if (ivForm.mode === 'edit') {
      await applicationApi.updateInterview(ivForm.id, {
        round: ivForm.round, interviewType: ivForm.interviewType, startTime: ivForm.startTime, durationMin: ivForm.durationMin,
        address: ivForm.address, meetingUrl: ivForm.meetingUrl, contactName: ivForm.contactName, contactPhone: ivForm.contactPhone, remark: ivForm.remark
      })
      ElMessage.success('面试已更新，状态重置为待确认')
    } else {
      await applicationApi.createInterview({
        applicationId: ivForm.applicationId, round: ivForm.round, interviewType: ivForm.interviewType, startTime: ivForm.startTime,
        durationMin: ivForm.durationMin, address: ivForm.address, meetingUrl: ivForm.meetingUrl, contactName: ivForm.contactName,
        contactPhone: ivForm.contactPhone, remark: ivForm.remark
      })
      ElMessage.success('面试邀请已发出')
    }
    ivForm.visible = false
    refreshAll()
  } catch { /* toast */ }
}
const ivDetailDlg = reactive<any>({ visible: false, data: null })
async function openIvDetail(id: string) {
  try {
    ivDetailDlg.data = await applicationApi.recruiterInterviewDetail(String(id))
    ivDetailDlg.visible = true
  } catch { /* toast */ }
}
async function onComplete(iv: any) {
  try {
    await ElMessageBox.confirm('确认将该面试标记为已完成？', '提示', { type: 'warning' })
    await applicationApi.completeInterview(String(iv.id))
    ElMessage.success('已标记完成')
    loadIvs(ivPageNum.value)
  } catch { /* cancel or toast */ }
}
async function onCancelIv(iv: any) {
  try {
    const { value } = await ElMessageBox.prompt('取消面试后，求职进展将回到沟通中。取消原因：', '取消面试', { inputPlaceholder: '取消原因（选填）', confirmButtonText: '确定取消' }).catch(() => ({ value: null }))
    if (value === null) return
    await applicationApi.cancelInterview(String(iv.id), { reason: value || undefined })
    ElMessage.success('面试已取消')
    refreshAll()
  } catch { /* toast */ }
}
const fbDlg = reactive<any>({ visible: false, id: '', result: 1, rating: 5, comment: '' })
function openFeedback(iv: any) {
  fbDlg.id = String(iv.id)
  fbDlg.result = 1
  fbDlg.rating = 5
  fbDlg.comment = ''
  fbDlg.visible = true
}
async function submitFeedback() {
  try {
    await applicationApi.interviewFeedback(fbDlg.id, { result: fbDlg.result, rating: fbDlg.rating, comment: fbDlg.comment })
    fbDlg.visible = false
    ElMessage.success('反馈已提交')
    await loadIvs(ivPageNum.value)
  } catch { /* toast */ }
}

// favorites
const favLoading = ref(false)
const favs = ref<any[]>([])
const favTotal = ref(0)
const favPageNum = ref(1)
const favPageSize = ref(10)
const favAdd = reactive<any>({ userId: '', jobId: undefined, note: '' })
async function loadFavs(p = 1) {
  favLoading.value = true
  try {
    const r = await applicationApi.favorites({ pageNum: p, pageSize: favPageSize.value })
    favs.value = r.list || []
    favTotal.value = Number(r.total) || 0
    favPageNum.value = p
  } catch { /* toast */ } finally { favLoading.value = false }
}
async function addFavorite() {
  if (!favAdd.userId) {
    ElMessage.warning('请输入候选人 userId')
    return
  }
  try {
    await applicationApi.addFavorite({ userId: favAdd.userId, jobId: favAdd.jobId || undefined, note: favAdd.note || undefined })
    ElMessage.success('已收藏')
    favAdd.userId = ''
    favAdd.note = ''
    await loadFavs(1)
  } catch { /* toast */ }
}
const favEdit = reactive<any>({ visible: false, userId: '', note: '', tagsText: '' })
function openEditFav(f: any) {
  favEdit.userId = String(f.userId)
  favEdit.note = f.note || ''
  favEdit.tagsText = (f.tags || []).join(',')
  favEdit.visible = true
}
async function submitEditFav() {
  try {
    const tags = favEdit.tagsText.split(/[,，]/).map((s: string) => s.trim()).filter((s: string) => s)
    await applicationApi.updateFavorite(favEdit.userId, { note: favEdit.note, tags })
    favEdit.visible = false
    ElMessage.success('已保存')
    await loadFavs(favPageNum.value)
  } catch { /* toast */ }
}
async function removeFavorite(f: any) {
  try {
    await ElMessageBox.confirm('确定取消收藏该候选人？', '提示', { type: 'warning' })
    await applicationApi.removeFavorite(String(f.userId))
    ElMessage.success('已取消收藏')
    await loadFavs(favPageNum.value)
  } catch { /* cancel or toast */ }
}

function onTab(name: any) {
  if (name === 'interviews') loadIvs(1)
  else if (name === 'favorites') loadFavs(1)
  else loadApps(1)
}
function refreshAll() {
  loadStats()
  if (tab.value === 'apps') {
    if (appView.value === 'board') loadBoard()
    else loadApps(appPageNum.value)
  } else if (tab.value === 'interviews') loadIvs(ivPageNum.value)
}

watch(
  () => route.query.tab,
  (t) => {
    const raw = Array.isArray(t) ? t[0] : t
    const name = raw === 'interviews' || raw === 'favorites' ? raw : 'apps'
    if (name !== tab.value) {
      tab.value = name
      onTab(name)
    }
  }
)

onMounted(() => {
  jobApi.recruiterJobs({ pageNum: 1, pageSize: 100 }).then((r: any) => (jobs.value = r?.list || [])).catch(() => {})
  loadStats()
  if (tab.value === 'interviews') loadIvs(1)
  else if (tab.value === 'favorites') loadFavs(1)
  else loadApps(1)
})
</script>

<style scoped>
.stats-bar { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.stat-item { padding: 8px 16px; border: 1px solid #e8f0f0; border-radius: 8px; text-align: center; cursor: pointer; min-width: 76px; }
.stat-item.active { border-color: #0aa59c; background: #e8f8f7; }
.stat-item.today { cursor: default; background: #fdf6ec; border-color: #f5dab1; }
.stat-item .num { font-size: 18px; font-weight: 600; color: #0aa59c; }
.stat-item .lbl { font-size: 12px; color: #8fa2a3; }
.filter-row { display: flex; gap: 10px; margin-bottom: 12px; align-items: center; flex-wrap: wrap; }
.row-card { display: flex; justify-content: space-between; gap: 16px; padding: 14px; border: 1px solid #e8f0f0; border-radius: 8px; margin-bottom: 10px; }
.row-main { flex: 1; }
.row-title { font-weight: 600; font-size: 15px; margin-bottom: 6px; }
.row-side { text-align: right; flex-shrink: 0; }
.actions { display: flex; gap: 6px; margin-top: 8px; flex-wrap: wrap; justify-content: flex-end; }
.muted { color: #8fa2a3; font-size: 12px; margin-top: 3px; line-height: 1.6; }
.reason { color: #e6a23c; margin-right: 6px; }
.greeting { margin-top: 6px; font-size: 13px; color: #5f7375; }
.sec-title { font-weight: 600; margin: 14px 0 8px; }
.board-wrap { padding-bottom: 6px; }
.board { display: flex; gap: 10px; overflow-x: auto; padding-bottom: 6px; }
.board-col { flex: 1 0 200px; max-width: 260px; background: #f2f8f8; border-radius: 8px; padding: 8px; }
.board-col-head { display: flex; justify-content: space-between; align-items: center; font-weight: 600; font-size: 13px; padding: 2px 4px 8px; }
.board-col-body { display: flex; flex-direction: column; gap: 8px; }
.k-card { background: #fff; border: 1px solid #e8f0f0; border-radius: 6px; padding: 8px 10px; }
.k-title { display: flex; justify-content: space-between; align-items: center; font-weight: 600; font-size: 13px; margin-bottom: 4px; }
.k-actions { display: flex; gap: 4px; margin-top: 6px; flex-wrap: wrap; }
</style>
