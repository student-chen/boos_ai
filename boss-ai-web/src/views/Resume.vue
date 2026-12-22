<template>
  <div v-loading="loading" class="page-card">
    <el-card v-if="data">
      <div class="resume-head">
        <div>
          <div class="title-row">
            <span class="resume-title">{{ data.resume?.title || '我的简历' }}</span>
            <el-button link type="primary" @click="editTitle">修改名称</el-button>
            <el-tag v-if="isTop" size="small" type="danger">置顶中</el-tag>
          </div>
          <div class="sub">
            <span>完整度 {{ data.resume?.completeness ?? 0 }}%</span>
            <el-progress :percentage="data.resume?.completeness ?? 0" :show-text="false" style="width: 160px; display: inline-block; margin: 0 12px" />
            <span v-if="data.resume?.refreshedAt">刷新于 {{ data.resume.refreshedAt }}</span>
            <span v-if="data.resume?.topUntil"> · 置顶至 {{ data.resume.topUntil }}</span>
          </div>
        </div>
        <div class="head-actions">
          <span class="switch-label">对招聘者公开</span>
          <el-switch :model-value="data.resume?.isOpen === 1" @change="onVisibility" />
          <el-button size="small" @click="onRefresh">刷新简历</el-button>
          <el-button size="small" type="warning" @click="onTop">置顶简历</el-button>
          <el-button size="small" @click="openViews">谁看过我</el-button>
        </div>
      </div>

      <el-divider />

      <div class="section">
        <div class="sec-head"><span class="sec-title">基本信息</span><el-button link type="primary" @click="$router.push('/profile')">去完善资料</el-button></div>
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="姓名">{{ data.basic?.name || '-' }}</el-descriptions-item>
          <el-descriptions-item label="性别">{{ genderText(data.basic?.gender) }}</el-descriptions-item>
          <el-descriptions-item label="年龄">{{ data.basic?.age ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="经验">{{ expText(data.basic?.workYearsCode) }}</el-descriptions-item>
          <el-descriptions-item label="学历">{{ degreeText(data.basic?.highestDegreeCode) }}</el-descriptions-item>
          <el-descriptions-item label="求职状态">{{ jobStatusText(data.basic?.jobStatus) }}</el-descriptions-item>
          <el-descriptions-item label="所在城市">{{ data.basic?.currentCityName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机">{{ data.basic?.phone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="优势">{{ data.basic?.advantage || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="section">
        <div class="sec-head"><span class="sec-title">求职意向（{{ data.intentions?.length || 0 }}/3）</span><el-button size="small" type="primary" @click="openIntention()">新增意向</el-button></div>
        <el-empty v-if="!data.intentions?.length" description="暂无求职意向" :image-size="60" />
        <div v-for="it in data.intentions" :key="it.id" class="item-row">
          <div>
            <b>{{ it.cityName || it.cityCode }}</b> · {{ it.categoryName || it.categoryId }} · {{ it.salaryText }} · {{ jobTypeText(it.jobType) }}
            <el-tag v-if="it.isDefault === 1" size="small" type="success" style="margin-left: 6px">默认</el-tag>
          </div>
          <div>
            <el-button link type="primary" @click="openIntention(it)">编辑</el-button>
            <el-button link type="danger" @click="removeIntention(it)">删除</el-button>
          </div>
        </div>
      </div>

      <div class="section">
        <div class="sec-head"><span class="sec-title">教育经历（{{ data.educations?.length || 0 }}/10）</span><el-button size="small" type="primary" @click="openEdu()">新增教育经历</el-button></div>
        <el-empty v-if="!data.educations?.length" description="暂无教育经历" :image-size="60" />
        <div v-for="e in data.educations" :key="e.id" class="item-row">
          <div>
            <b>{{ e.school }}</b> · {{ e.major }} · {{ e.degreeText }}<div class="muted">{{ e.startYm }} ~ {{ e.endYm || '至今' }} {{ e.description }}</div>
          </div>
          <div>
            <el-button link type="primary" @click="openEdu(e)">编辑</el-button>
            <el-button link type="danger" @click="removeEdu(e)">删除</el-button>
          </div>
        </div>
      </div>

      <div class="section">
        <div class="sec-head"><span class="sec-title">工作经历（{{ data.works?.length || 0 }}/20）</span><el-button size="small" type="primary" @click="openWork()">新增工作经历</el-button></div>
        <el-empty v-if="!data.works?.length" description="暂无工作经历" :image-size="60" />
        <div v-for="w in data.works" :key="w.id" class="item-row">
          <div>
            <b>{{ w.companyName }}</b> · {{ w.positionTitle }}<template v-if="w.department"> · {{ w.department }}</template>
            <div class="muted">{{ w.startYm }} ~ {{ w.isCurrent === 1 ? '至今' : (w.endYm || '') }} {{ w.description }}</div>
          </div>
          <div>
            <el-button link type="primary" @click="openWork(w)">编辑</el-button>
            <el-button link type="danger" @click="removeWork(w)">删除</el-button>
          </div>
        </div>
      </div>

      <div class="section">
        <div class="sec-head"><span class="sec-title">项目经历（{{ data.projects?.length || 0 }}/20）</span><el-button size="small" type="primary" @click="openProject()">新增项目经历</el-button></div>
        <el-empty v-if="!data.projects?.length" description="暂无项目经历" :image-size="60" />
        <div v-for="p in data.projects" :key="p.id" class="item-row">
          <div>
            <b>{{ p.projectName }}</b> · {{ p.roleName }}<div class="muted">{{ p.startYm }} ~ {{ p.endYm || '至今' }} {{ p.description }}</div>
          </div>
          <div>
            <el-button link type="primary" @click="openProject(p)">编辑</el-button>
            <el-button link type="danger" @click="removeProject(p)">删除</el-button>
          </div>
        </div>
      </div>

      <div class="section">
        <div class="sec-head"><span class="sec-title">技能标签（{{ data.skills?.length || 0 }}/20）</span><el-button size="small" type="primary" @click="openSkills">编辑技能</el-button></div>
        <el-empty v-if="!data.skills?.length" description="暂无技能标签" :image-size="60" />
        <div class="skills">
          <el-tag v-for="s in data.skills" :key="s.id" style="margin: 0 8px 8px 0">{{ s.skillName }} · {{ levelText(s.level) }}</el-tag>
        </div>
      </div>

      <div class="section">
        <div class="sec-head">
          <span class="sec-title">附件简历（{{ data.attachments?.length || 0 }}/5）</span>
          <el-upload :show-file-list="false" :auto-upload="false" accept=".pdf,.doc,.docx" :on-change="onPickFile">
            <el-button size="small" type="primary">上传附件（pdf/doc/docx，≤20MB）</el-button>
          </el-upload>
        </div>
        <el-empty v-if="!data.attachments?.length" description="暂无附件简历" :image-size="60" />
        <div v-for="a in data.attachments" :key="a.id" class="item-row">
          <div>
            <b>{{ a.fileName }}</b>
            <el-tag v-if="a.isDefault === 1" size="small" type="success" style="margin-left: 6px">默认</el-tag>
            <el-tag size="small" style="margin-left: 6px">{{ a.fileType }}</el-tag>
            <span class="muted"> {{ Math.round((a.fileSize || 0) / 1024) }}KB · {{ a.parseStatus === 1 ? '已解析' : '解析中' }}</span>
          </div>
          <div>
            <el-button v-if="a.isDefault !== 1" link type="primary" @click="setDefaultAtt(a)">设为默认</el-button>
            <el-button link type="primary" @click="reparse(a)">重新解析</el-button>
            <el-button link type="danger" @click="removeAtt(a)">删除</el-button>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 意向 -->
    <el-dialog v-model="intentionDlg.visible" :title="intentionDlg.id ? '编辑求职意向' : '新增求职意向'" width="480px">
      <el-form label-width="90px">
        <el-form-item label="期望城市">
          <el-select v-model="intentionDlg.form.cityCode" style="width: 100%">
            <el-option v-for="c in cities" :key="c.code" :label="c.name" :value="c.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="职位分类">
          <el-select v-model="intentionDlg.form.categoryId" filterable style="width: 100%">
            <el-option-group v-for="g in categories" :key="g.id" :label="g.name">
              <el-option v-for="c in g.children || []" :key="c.id" :label="c.name" :value="c.id" />
            </el-option-group>
          </el-select>
        </el-form-item>
        <el-form-item label="薪资范围">
          <el-input-number v-model="intentionDlg.form.salaryMin" :min="0" :step="1000" controls-position="right" /> -
          <el-input-number v-model="intentionDlg.form.salaryMax" :min="0" :step="1000" controls-position="right" />
        </el-form-item>
        <el-form-item label="工作类型">
          <el-select v-model="intentionDlg.form.jobType" style="width: 100%">
            <el-option label="全职" :value="1" /><el-option label="兼职" :value="2" /><el-option label="实习" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="设为默认"><el-switch v-model="intentionDlg.form.isDefault" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="intentionDlg.visible = false">取消</el-button>
        <el-button type="primary" @click="saveIntention">保存</el-button>
      </template>
    </el-dialog>

    <!-- 教育 -->
    <el-dialog v-model="eduDlg.visible" :title="eduDlg.id ? '编辑教育经历' : '新增教育经历'" width="500px">
      <el-form label-width="90px">
        <el-form-item label="学校"><el-input v-model="eduDlg.form.school" /></el-form-item>
        <el-form-item label="专业"><el-input v-model="eduDlg.form.major" /></el-form-item>
        <el-form-item label="学历">
          <el-select v-model="eduDlg.form.degreeCode" style="width: 100%">
            <el-option v-for="d in degrees" :key="d.code" :label="d.name" :value="d.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="入学时间"><el-input v-model="eduDlg.form.startYm" placeholder="YYYY-MM" /></el-form-item>
        <el-form-item label="毕业时间"><el-input v-model="eduDlg.form.endYm" placeholder="YYYY-MM，可留空" /></el-form-item>
        <el-form-item label="在校经历"><el-input v-model="eduDlg.form.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="eduDlg.visible = false">取消</el-button>
        <el-button type="primary" @click="saveEdu">保存</el-button>
      </template>
    </el-dialog>

    <!-- 工作 -->
    <el-dialog v-model="workDlg.visible" :title="workDlg.id ? '编辑工作经历' : '新增工作经历'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="公司名称"><el-input v-model="workDlg.form.companyName" /></el-form-item>
        <el-form-item label="职位名称"><el-input v-model="workDlg.form.positionTitle" /></el-form-item>
        <el-form-item label="部门"><el-input v-model="workDlg.form.department" /></el-form-item>
        <el-form-item label="入职时间"><el-input v-model="workDlg.form.startYm" placeholder="YYYY-MM" /></el-form-item>
        <el-form-item label="至今"><el-switch v-model="workDlg.form.isCurrentBool" /></el-form-item>
        <el-form-item v-if="!workDlg.form.isCurrentBool" label="离职时间"><el-input v-model="workDlg.form.endYm" placeholder="YYYY-MM" /></el-form-item>
        <el-form-item label="工作描述"><el-input v-model="workDlg.form.description" type="textarea" :rows="4" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="workDlg.visible = false">取消</el-button>
        <el-button type="primary" @click="saveWork">保存</el-button>
      </template>
    </el-dialog>

    <!-- 项目 -->
    <el-dialog v-model="projectDlg.visible" :title="projectDlg.id ? '编辑项目经历' : '新增项目经历'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="项目名称"><el-input v-model="projectDlg.form.projectName" /></el-form-item>
        <el-form-item label="担任角色"><el-input v-model="projectDlg.form.roleName" /></el-form-item>
        <el-form-item label="开始时间"><el-input v-model="projectDlg.form.startYm" placeholder="YYYY-MM" /></el-form-item>
        <el-form-item label="结束时间"><el-input v-model="projectDlg.form.endYm" placeholder="YYYY-MM，可留空" /></el-form-item>
        <el-form-item label="项目描述"><el-input v-model="projectDlg.form.description" type="textarea" :rows="4" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="projectDlg.visible = false">取消</el-button>
        <el-button type="primary" @click="saveProject">保存</el-button>
      </template>
    </el-dialog>

    <!-- 技能 -->
    <el-dialog v-model="skillsDlg.visible" title="编辑技能标签" width="560px">
      <div v-for="(s, i) in skillsDlg.skills" :key="i" style="display: flex; gap: 8px; margin-bottom: 8px">
        <el-input v-model="s.skillName" placeholder="技能名称，如 Java" />
        <el-select v-model="s.level" style="width: 120px">
          <el-option v-for="l in 5" :key="l" :label="levelText(l)" :value="l" />
        </el-select>
        <el-button @click="skillsDlg.skills.splice(i, 1)">删除</el-button>
      </div>
      <el-button v-if="skillsDlg.skills.length < 20" @click="skillsDlg.skills.push({ skillName: '', level: 3 })">新增技能</el-button>
      <template #footer>
        <el-button @click="skillsDlg.visible = false">取消</el-button>
        <el-button type="primary" @click="saveSkills">保存</el-button>
      </template>
    </el-dialog>

    <!-- 谁看过我 -->
    <el-dialog v-model="viewsDlg.visible" title="谁看过我" width="620px">
      <el-empty v-if="!viewsDlg.list.length" description="暂无人查看" />
      <div v-for="(v, i) in viewsDlg.list" :key="i" class="item-row">
        <div><b>{{ v.viewerName }}</b> · {{ v.companyName || '-' }}<div class="muted">{{ v.jobTitle || '-' }} · {{ v.viewTypeText }}</div></div>
        <div class="muted">{{ v.createdAt }}</div>
      </div>
      <el-pagination v-if="viewsDlg.total > viewsDlg.pageSize" layout="prev, pager, next" :total="viewsDlg.total" :page-size="viewsDlg.pageSize" :current-page="viewsDlg.pageNum" @current-change="loadViews" />
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { jobApi, resumeApi } from '@/api'
import { cities, expText, degreeText, jobTypeText } from '@/utils/job'

const loading = ref(false)
const data = ref<any>(null)
const categories = ref<any[]>([])
const degrees = [
  { code: '1', name: '初中及以下' }, { code: '2', name: '高中/中专' }, { code: '3', name: '大专' },
  { code: '4', name: '本科' }, { code: '5', name: '硕士' }, { code: '6', name: '博士' }
]
const isTop = computed(() => data.value?.resume?.topUntil && new Date(data.value.resume.topUntil.replace(/-/g, '/')).getTime() > Date.now())

function genderText(g: number) { return g === 1 ? '男' : g === 2 ? '女' : '未知' }
function jobStatusText(s: number) {
  return ['离职-随时到岗', '在职-月内到岗', '在职-考虑机会', '在职-暂不考虑'][s ?? 0] || '-'
}
function levelText(l: number) { return ['', '了解', '熟悉', '掌握', '熟练', '精通'][l || 3] }

async function load() {
  loading.value = true
  try {
    data.value = await resumeApi.getMyResume()
  } catch { /* toast */ } finally { loading.value = false }
}

async function editTitle() {
  try {
    const { value } = await ElMessageBox.prompt('请输入简历名称', '修改简历名称', { inputValue: data.value?.resume?.title || '', inputValidator: (v) => (v && v.trim() ? true : '名称不能为空') })
    data.value = await resumeApi.updateTitle(value.trim())
    ElMessage.success('已保存')
  } catch { /* cancel */ }
}
async function onVisibility(val: any) {
  try {
    await resumeApi.updateVisibility(!!val)
    data.value.resume.isOpen = val ? 1 : 0
    ElMessage.success(val ? '已对招聘者公开' : '已隐藏简历')
  } catch { /* toast */ }
}
async function onRefresh() {
  try {
    const res = await resumeApi.refresh()
    const tip = res?.refreshRemaining !== undefined ? `（今日剩余 ${res.refreshRemaining} 次）` : ''
    ElMessage.success(`简历已刷新${tip}`)
    await load()
  } catch { /* toast */ }
}
async function onTop() {
  try {
    const res = await resumeApi.top()
    let tip = ''
    if (res?.byMembership && res?.resumeTopRemaining !== undefined) tip = `（本月会员置顶剩余 ${res.resumeTopRemaining} 次）`
    else if (res?.byCard) tip = '（已使用置顶卡）'
    ElMessage.success(`置顶成功，有效期至 ${res.topUntil}${tip}`)
    await load()
  } catch { /* toast */ }
}

// intentions
const intentionDlg = reactive<any>({ visible: false, id: '', form: {} })
function openIntention(it?: any) {
  intentionDlg.id = it?.id || ''
  intentionDlg.form = it ? { cityCode: it.cityCode, categoryId: it.categoryId, salaryMin: it.salaryMin, salaryMax: it.salaryMax, jobType: it.jobType, isDefault: it.isDefault === 1 }
    : { cityCode: '310100', categoryId: undefined, salaryMin: 0, salaryMax: 0, jobType: 1, isDefault: false }
  intentionDlg.visible = true
}
async function saveIntention() {
  const f = intentionDlg.form
  try {
    if (intentionDlg.id) data.value = await resumeApi.updateIntention(intentionDlg.id, f)
    else data.value = await resumeApi.addIntention(f)
    intentionDlg.visible = false
    ElMessage.success('已保存')
  } catch { /* toast */ }
}
async function removeIntention(it: any) {
  try {
    await ElMessageBox.confirm('确定删除该求职意向？', '提示', { type: 'warning' })
    data.value = await resumeApi.deleteIntention(it.id)
  } catch { /* cancel */ }
}

// education
const eduDlg = reactive<any>({ visible: false, id: '', form: {} })
function openEdu(e?: any) {
  eduDlg.id = e?.id || ''
  eduDlg.form = e ? { ...e } : { school: '', major: '', degreeCode: '4', startYm: '', endYm: '', description: '' }
  eduDlg.visible = true
}
async function saveEdu() {
  try {
    if (eduDlg.id) data.value = await resumeApi.updateEducation(eduDlg.id, eduDlg.form)
    else data.value = await resumeApi.addEducation(eduDlg.form)
    eduDlg.visible = false
    ElMessage.success('已保存')
  } catch { /* toast */ }
}
async function removeEdu(e: any) {
  try {
    await ElMessageBox.confirm('确定删除该教育经历？', '提示', { type: 'warning' })
    data.value = await resumeApi.deleteEducation(e.id)
  } catch { /* cancel */ }
}

// work
const workDlg = reactive<any>({ visible: false, id: '', form: {} })
function openWork(w?: any) {
  workDlg.id = w?.id || ''
  workDlg.form = w ? { ...w, isCurrentBool: w.isCurrent === 1 } : { companyName: '', positionTitle: '', department: '', startYm: '', endYm: '', isCurrentBool: false, description: '' }
  workDlg.visible = true
}
async function saveWork() {
  const f = { ...workDlg.form, isCurrent: workDlg.form.isCurrentBool ? 1 : 0 }
  delete f.isCurrentBool
  try {
    if (workDlg.id) data.value = await resumeApi.updateWork(workDlg.id, f)
    else data.value = await resumeApi.addWork(f)
    workDlg.visible = false
    ElMessage.success('已保存')
  } catch { /* toast */ }
}
async function removeWork(w: any) {
  try {
    await ElMessageBox.confirm('确定删除该工作经历？', '提示', { type: 'warning' })
    data.value = await resumeApi.deleteWork(w.id)
  } catch { /* cancel */ }
}

// project
const projectDlg = reactive<any>({ visible: false, id: '', form: {} })
function openProject(p?: any) {
  projectDlg.id = p?.id || ''
  projectDlg.form = p ? { ...p } : { projectName: '', roleName: '', startYm: '', endYm: '', description: '' }
  projectDlg.visible = true
}
async function saveProject() {
  try {
    if (projectDlg.id) data.value = await resumeApi.updateProject(projectDlg.id, projectDlg.form)
    else data.value = await resumeApi.addProject(projectDlg.form)
    projectDlg.visible = false
    ElMessage.success('已保存')
  } catch { /* toast */ }
}
async function removeProject(p: any) {
  try {
    await ElMessageBox.confirm('确定删除该项目经历？', '提示', { type: 'warning' })
    data.value = await resumeApi.deleteProject(p.id)
  } catch { /* cancel */ }
}

// skills
const skillsDlg = reactive<any>({ visible: false, skills: [] })
function openSkills() {
  skillsDlg.skills = (data.value?.skills || []).map((s: any) => ({ skillName: s.skillName, level: s.level || 3 }))
  if (!skillsDlg.skills.length) skillsDlg.skills.push({ skillName: '', level: 3 })
  skillsDlg.visible = true
}
async function saveSkills() {
  try {
    data.value = await resumeApi.saveSkills(skillsDlg.skills.filter((s: any) => s.skillName && s.skillName.trim()))
    skillsDlg.visible = false
    ElMessage.success('已保存')
  } catch { /* toast */ }
}

// attachments
async function onPickFile(file: any) {
  const raw = file.raw
  if (!raw) return
  try {
    await resumeApi.addAttachment({
      fileId: Date.now(),
      fileName: raw.name,
      objectKey: `resume/${Date.now()}_${raw.name}`,
      fileType: (raw.name.split('.').pop() || '').toLowerCase(),
      fileSize: raw.size
    })
    ElMessage.success('附件已登记')
    await load()
  } catch { /* toast */ }
}
async function setDefaultAtt(a: any) {
  try {
    await resumeApi.defaultAttachment(a.id)
    ElMessage.success('已设为默认附件')
    await load()
  } catch { /* toast */ }
}
async function reparse(a: any) {
  try {
    await resumeApi.reparseAttachment(a.id)
    ElMessage.success('已重新解析')
    await load()
  } catch { /* toast */ }
}
async function removeAtt(a: any) {
  try {
    await ElMessageBox.confirm('确定删除该附件？', '提示', { type: 'warning' })
    await resumeApi.deleteAttachment(a.id)
    await load()
  } catch { /* cancel */ }
}

// views
const viewsDlg = reactive<any>({ visible: false, list: [], total: 0, pageNum: 1, pageSize: 10 })
async function openViews() {
  viewsDlg.visible = true
  await loadViews(1)
}
async function loadViews(p: number) {
  try {
    viewsDlg.pageNum = p
    const res = await resumeApi.views({ pageNum: p, pageSize: viewsDlg.pageSize })
    viewsDlg.list = res.list || []
    viewsDlg.total = Number(res.total) || 0
  } catch { /* toast */ }
}

onMounted(() => {
  jobApi.categories().then((r) => (categories.value = r || [])).catch(() => {})
  load()
})
</script>

<style scoped>
.resume-head { display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: 12px; }
.title-row { display: flex; align-items: center; gap: 8px; }
.resume-title { font-size: 20px; font-weight: 600; }
.sub { margin-top: 8px; color: #8fa2a3; font-size: 13px; display: flex; align-items: center; flex-wrap: wrap; }
.head-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.switch-label { font-size: 13px; color: #5f7375; }
.section { margin-top: 18px; }
.sec-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.sec-title { font-weight: 600; font-size: 15px; }
.item-row { display: flex; justify-content: space-between; align-items: flex-start; padding: 10px 12px; border: 1px solid #e8f0f0; border-radius: 6px; margin-bottom: 8px; font-size: 13px; gap: 12px; }
.muted { color: #8fa2a3; font-size: 12px; margin-top: 4px; }
.skills { display: flex; flex-wrap: wrap; }
</style>
