<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template #header>
        <div class="head-row">
          <span>企业入驻与认证</span>
          <el-tag v-if="data.hasCompany" :type="verifyStatusTag(data.company?.verifyStatus)">{{ verifyStatusText(data.company?.verifyStatus) }}</el-tag>
        </div>
      </template>

      <el-result v-if="loaded && !data.isRecruiter" title="当前账号尚未开通招聘者身份" sub-title="请使用招聘者身份注册并登录后再进行企业入驻认证">
        <template #extra>
          <el-button type="primary" @click="$router.push('/register')">去注册招聘者账号</el-button>
          <el-button @click="$router.push('/home')">返回首页</el-button>
        </template>
      </el-result>

      <template v-else>
        <el-alert v-if="data.hasCompany && !data.isAdmin" type="warning" show-icon :closable="false" style="margin-bottom: 16px"
          title="您当前不是企业管理员，仅可查看企业认证状态；如需修改企业信息请联系企业管理员" />
        <el-alert v-if="data.company?.verifyStatus === 3" type="error" show-icon :closable="false" style="margin-bottom: 16px"
          :title="`企业认证被驳回：${data.company?.verifyRemark || '请核对认证资料后重新提交'}`" />
        <el-alert v-if="data.company?.verifyStatus === 2" type="success" show-icon :closable="false" style="margin-bottom: 16px"
          :title="`企业已完成认证${data.company?.verifiedAt ? '（' + data.company.verifiedAt + '）' : ''}，可在企业主页管理中维护企业信息，修改后将重新审核`" />

        <el-steps :active="step" finish-status="success" align-center style="margin-bottom: 24px">
          <el-step title="企业信息" description="基本资料与福利" />
          <el-step title="营业执照/资质" description="法人及执照信息" />
          <el-step title="提交待审" description="等待平台审核" />
        </el-steps>

        <input ref="fileInput" type="file" accept=".jpg,.jpeg,.png,.webp,.gif" style="display: none" @change="onFileChange" />

        <!-- 第一步：企业信息 -->
        <el-form v-if="step === 0" :model="form" label-width="110px" class="form-box">
          <el-form-item label="企业名称" required>
            <el-input v-model="form.name" maxlength="128" show-word-limit placeholder="请填写营业执照上的企业全称" />
          </el-form-item>
          <el-form-item label="企业简称">
            <el-input v-model="form.shortName" maxlength="64" placeholder="对外展示的简称，如：BOSS AI" />
          </el-form-item>
          <el-form-item label="企业 Logo">
            <div class="upload-row">
              <el-image v-if="form.logo" :src="form.logo" fit="contain" class="logo-preview" />
              <el-input v-model="form.logo" maxlength="500" placeholder="Logo 图片 URL，可点击右侧按钮上传" />
              <el-button :loading="uploading === 'logo'" @click="pickUpload('logo')">上传 Logo</el-button>
            </div>
            <div class="muted" style="width: 100%">支持 jpg / png / webp / gif，不超过 10MB</div>
          </el-form-item>
          <el-form-item label="所属行业">
            <el-select v-model="form.industryCode" placeholder="请选择行业" clearable filterable style="width: 100%">
              <el-option v-for="o in INDUSTRY_OPTIONS" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="人员规模">
            <el-select v-model="form.scaleCode" placeholder="请选择规模" clearable style="width: 100%">
              <el-option v-for="o in SCALE_OPTIONS" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="融资阶段">
            <el-select v-model="form.stageCode" placeholder="请选择融资阶段" clearable style="width: 100%">
              <el-option v-for="o in STAGE_OPTIONS" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="所在城市">
            <el-select v-model="form.cityCode" placeholder="请选择城市" clearable style="width: 100%">
              <el-option v-for="c in cities" :key="c.code" :label="c.name" :value="c.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="区县">
            <el-input v-model="form.districtCode" maxlength="16" placeholder="如：浦东新区（选填）" />
          </el-form-item>
          <el-form-item label="详细地址">
            <el-input v-model="form.address" maxlength="255" placeholder="办公地址" />
          </el-form-item>
          <el-form-item label="官网">
            <el-input v-model="form.website" maxlength="255" placeholder="https://（选填）" />
          </el-form-item>
          <el-form-item label="企业简介">
            <el-input v-model="form.intro" type="textarea" :rows="5" maxlength="5000" show-word-limit placeholder="介绍公司业务、团队与文化" />
          </el-form-item>
          <el-form-item label="福利标签">
            <el-select v-model="form.benefits" multiple filterable allow-create default-first-option placeholder="选择或输入后回车" style="width: 100%">
              <el-option v-for="b in BENEFIT_OPTIONS" :key="b" :label="b" :value="b" />
            </el-select>
          </el-form-item>
          <el-form-item label="企业照片">
            <div style="width: 100%">
              <div v-for="(p, i) in form.photoUrls" :key="i" class="upload-row" style="margin-bottom: 8px">
                <el-image v-if="p" :src="p" fit="cover" class="photo-preview" />
                <el-input v-model="form.photoUrls[i]" maxlength="500" placeholder="环境照片 URL" />
                <el-button :loading="uploading === 'photo-' + i" @click="pickUpload('photo', i)">上传</el-button>
                <el-button @click="form.photoUrls.splice(i, 1)">删除</el-button>
              </div>
              <el-button v-if="form.photoUrls.length < 20" @click="form.photoUrls.push('')">+ 添加照片</el-button>
              <span class="muted">支持 jpg / png / webp / gif，单张不超过 10MB</span>
            </div>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="saving" @click="saveInfo(true)">保存并下一步</el-button>
          </el-form-item>
        </el-form>

        <!-- 第二步：营业执照/资质 -->
        <el-form v-else-if="step === 1" :model="form" label-width="130px" class="form-box">
          <el-form-item label="企业名称">
            <el-input :model-value="form.name" disabled />
          </el-form-item>
          <el-form-item label="营业执照号" required>
            <el-input v-model="form.businessLicenseNo" maxlength="64" placeholder="统一社会信用代码/营业执照号（6-64位字母数字）" />
          </el-form-item>
          <el-form-item label="法定代表人" required>
            <el-input v-model="form.legalPerson" maxlength="32" placeholder="法人真实姓名" />
          </el-form-item>
          <el-form-item label="注册资本">
            <el-input v-model="form.registeredCapital" maxlength="64" placeholder="如：1000万元人民币（选填）" />
          </el-form-item>
          <el-form-item label="成立日期">
            <el-date-picker v-model="form.foundedDate" type="date" value-format="YYYY-MM-DD" placeholder="选择成立日期" style="width: 100%" />
          </el-form-item>
          <el-form-item label="营业执照图片" required>
            <div class="upload-row">
              <el-image v-if="form.businessLicenseUrl" :src="form.businessLicenseUrl" fit="contain" class="license-preview" />
              <el-input v-model="form.businessLicenseUrl" maxlength="500" placeholder="营业执照扫描件链接，可点击右侧按钮上传" />
              <el-button :loading="uploading === 'license'" @click="pickUpload('license')">上传执照</el-button>
            </div>
            <div class="muted" style="width: 100%">支持 jpg / png / webp / gif，不超过 10MB；上传后自动填入访问链接，也可手动粘贴图片 URL</div>
          </el-form-item>
          <el-form-item>
            <el-button @click="step = 0">上一步</el-button>
            <el-button type="primary" :loading="saving" @click="submitVerify">提交认证审核</el-button>
          </el-form-item>
        </el-form>

        <!-- 第三步：审核状态 -->
        <div v-else class="form-box">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="企业名称">{{ data.company?.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="认证状态">
              <el-tag :type="verifyStatusTag(data.company?.verifyStatus)">{{ verifyStatusText(data.company?.verifyStatus) }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="营业执照号">{{ data.company?.businessLicenseNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="法定代表人">{{ data.company?.legalPerson || '-' }}</el-descriptions-item>
            <el-descriptions-item label="认证通过时间">{{ data.company?.verifiedAt || '-' }}</el-descriptions-item>
            <el-descriptions-item label="审核备注">{{ data.company?.verifyRemark || '-' }}</el-descriptions-item>
          </el-descriptions>
          <div style="margin-top: 16px">
            <el-button v-if="data.company?.verifyStatus === 3" type="primary" @click="step = 1">修改认证资料重新提交</el-button>
            <el-button v-if="data.company?.verifyStatus === 2" type="primary" plain @click="$router.push('/recruiter/company')">前往企业主页管理</el-button>
            <el-button v-if="data.company?.verifyStatus === 2" type="primary" @click="$router.push('/recruiter')">进入招聘者工作台</el-button>
          </div>

          <template v-if="data.audits?.length">
            <div class="sec-title">认证审核记录</div>
            <el-timeline>
              <el-timeline-item v-for="a in data.audits" :key="a.id" :timestamp="a.createdAt" :type="a.status === 2 ? 'success' : a.status === 3 ? 'danger' : 'warning'">
                <b>{{ a.statusText }}</b>
                <span v-if="a.reviewedAt" class="muted"> · 审核于 {{ a.reviewedAt }}</span>
                <div v-if="a.remark" class="muted">审核意见：{{ a.remark }}</div>
              </el-timeline-item>
            </el-timeline>
          </template>
        </div>
      </template>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { userApi, fileApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { cities } from '@/utils/job'
import {
  BENEFIT_OPTIONS,
  INDUSTRY_OPTIONS,
  SCALE_OPTIONS,
  STAGE_OPTIONS,
  companyProfilePayload,
  companyVerifyPayload,
  emptyCompanyForm,
  fillCompanyForm,
  verifyStatusTag,
  verifyStatusText
} from '@/utils/company'

const router = useRouter()
const store = useUserStore()
const loading = ref(false)
const loaded = ref(false)
const saving = ref(false)
const data = ref<any>({ isRecruiter: false, hasCompany: false, company: null, audits: [] })
const form = reactive<any>(emptyCompanyForm())
const step = ref(0)
const fileInput = ref<HTMLInputElement | null>(null)
const uploading = ref('')
let pendingUpload: { kind: 'logo' | 'photo' | 'license'; index?: number } | null = null
const imgExts = ['jpg', 'jpeg', 'png', 'webp', 'gif']

function pickUpload(kind: 'logo' | 'photo' | 'license', index?: number) {
  pendingUpload = { kind, index }
  fileInput.value?.click()
}

async function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file || !pendingUpload) return
  const target = pendingUpload
  pendingUpload = null
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (imgExts.indexOf(ext) < 0) {
    ElMessage.warning('仅支持 jpg / png / webp / gif 图片')
    return
  }
  if (file.size <= 0 || file.size > 10 * 1024 * 1024) {
    ElMessage.warning('图片大小需在 10MB 以内')
    return
  }
  const bizType = target.kind === 'logo' ? 'company_logo' : target.kind === 'license' ? 'license' : 'company_photo'
  uploading.value = target.kind === 'photo' ? `photo-${target.index}` : target.kind
  try {
    const res = await fileApi.upload(file, bizType)
    let url = res.url || ''
    if (!url && res.fileId) {
      const info = await fileApi.fileUrl(res.fileId)
      url = info.url || ''
    }
    if (!url) {
      ElMessage.warning('图片上传成功但未能获取访问链接，请稍后重试')
      return
    }
    if (target.kind === 'logo') {
      form.logo = url
    } else if (target.kind === 'license') {
      form.businessLicenseUrl = url
    } else {
      const idx = target.index ?? -1
      if (idx >= 0 && idx < form.photoUrls.length) form.photoUrls[idx] = url
      else if (form.photoUrls.length < 20) form.photoUrls.push(url)
    }
    ElMessage.success('图片已上传')
  } catch {
    /* 已 toast */
  } finally {
    uploading.value = ''
  }
}

async function load() {
  loading.value = true
  try {
    const res = await userApi.companyProfile()
    data.value = res || { isRecruiter: false, hasCompany: false }
    fillCompanyForm(form, data.value.company)
    const vs = data.value.company?.verifyStatus
    if (!data.value.hasCompany) step.value = 0
    else if (vs === 0) step.value = 0
    else if (vs === 3) step.value = 1
    else step.value = 2
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
    loaded.value = true
  }
}

async function saveInfo(next: boolean) {
  if (!(form.name || '').trim()) {
    ElMessage.warning('请填写企业名称')
    return false
  }
  saving.value = true
  try {
    const res = await userApi.updateCompanyProfile(companyProfilePayload(form))
    data.value = res
    fillCompanyForm(form, res.company)
    await store.fetchMe().catch(() => {})
    ElMessage.success(res.reaudit ? '企业信息已变更，重新进入认证审核' : '企业信息已保存')
    if (next) step.value = 1
    return true
  } catch {
    return false
  } finally {
    saving.value = false
  }
}

async function submitVerify() {
  if (!(form.businessLicenseNo || '').trim() || !(form.legalPerson || '').trim() || !(form.businessLicenseUrl || '').trim()) {
    ElMessage.warning('请完整填写营业执照号、法定代表人和营业执照图片')
    return
  }
  saving.value = true
  try {
    const saved = await userApi.updateCompanyProfile(companyProfilePayload(form))
    data.value = saved
    const res = await userApi.submitCompanyVerify(companyVerifyPayload(form))
    data.value = res
    fillCompanyForm(form, res.company)
    await store.fetchMe().catch(() => {})
    ElMessage.success('认证资料已提交，等待平台审核')
    step.value = 2
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.form-box { max-width: 760px; margin: 0 auto; }
.sec-title { font-weight: 600; margin: 20px 0 10px; }
.muted { color: #8fa2a3; font-size: 12px; }
.upload-row { display: flex; gap: 8px; align-items: center; width: 100%; flex-wrap: wrap; }
.logo-preview { width: 64px; height: 64px; border: 1px solid #e8f0f0; border-radius: 6px; flex-shrink: 0; }
.photo-preview { width: 48px; height: 48px; border: 1px solid #e8f0f0; border-radius: 6px; flex-shrink: 0; }
.license-preview { width: 96px; height: 64px; border: 1px solid #e8f0f0; border-radius: 6px; flex-shrink: 0; }
</style>
