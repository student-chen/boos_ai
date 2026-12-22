<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template #header>
        <div class="head-row">
          <span>企业主页管理</span>
          <el-tag v-if="data.hasCompany" :type="verifyStatusTag(data.company?.verifyStatus)">{{ verifyStatusText(data.company?.verifyStatus) }}</el-tag>
        </div>
      </template>

      <el-result v-if="loaded && !data.isRecruiter" title="当前账号尚未开通招聘者身份" sub-title="仅招聘者可管理企业主页">
        <template #extra>
          <el-button type="primary" @click="$router.push('/register')">去注册招聘者账号</el-button>
        </template>
      </el-result>

      <el-result v-else-if="loaded && !data.hasCompany" title="尚未创建企业信息" sub-title="请先完成企业入驻认证，创建企业主页">
        <template #extra>
          <el-button type="primary" @click="$router.push('/recruiter/onboarding')">前往企业入驻认证</el-button>
        </template>
      </el-result>

      <template v-else-if="data.hasCompany">
        <el-alert v-if="!data.isAdmin" type="warning" show-icon :closable="false" style="margin-bottom: 14px"
          title="仅企业管理员可修改企业主页信息" />
        <el-alert v-if="data.company?.verifyStatus === 3" type="error" show-icon :closable="false" style="margin-bottom: 14px"
          :title="`企业认证被驳回：${data.company?.verifyRemark || '请前往企业入驻认证修改资料后重新提交'}`" />
        <el-alert v-if="data.company?.verifyStatus === 2" type="info" show-icon :closable="false" style="margin-bottom: 14px"
          title="变更重审提示：修改企业名称、Logo、行业规模、简介、福利或照片等关键信息后，企业认证将重新进入待审核状态" />

        <div class="toolbar">
          <el-button type="primary" :loading="saving" :disabled="!data.isAdmin" @click="save">保存变更</el-button>
          <el-button :disabled="!data.isAdmin" @click="resetForm">重置</el-button>
          <el-button @click="$router.push(`/companies/${data.company?.id}`)">预览企业主页</el-button>
          <el-button @click="$router.push('/recruiter/onboarding')">入驻认证状态</el-button>
        </div>

        <el-form :model="form" label-width="110px" class="form-box">
          <el-divider content-position="left">基本资料</el-divider>
          <el-form-item label="企业名称" required>
            <el-input v-model="form.name" maxlength="128" show-word-limit :disabled="!data.isAdmin" />
          </el-form-item>
          <el-form-item label="企业简称">
            <el-input v-model="form.shortName" maxlength="64" :disabled="!data.isAdmin" />
          </el-form-item>
          <el-form-item label="企业 Logo">
            <div class="upload-row">
              <el-image v-if="form.logo" :src="form.logo" fit="contain" class="logo-preview" />
              <el-input v-model="form.logo" maxlength="500" :disabled="!data.isAdmin" placeholder="Logo 图片 URL，可点击右侧按钮上传" />
              <input ref="fileInput" type="file" accept=".jpg,.jpeg,.png,.webp,.gif" style="display: none" @change="onFileChange" />
              <el-button :disabled="!data.isAdmin" :loading="uploading === 'logo'" @click="pickUpload('logo')">上传 Logo</el-button>
            </div>
            <div v-if="data.isAdmin" class="muted" style="width: 100%">支持 jpg / png / webp / gif，不超过 10MB，保存后生效</div>
          </el-form-item>
          <el-form-item label="所属行业">
            <el-select v-model="form.industryCode" placeholder="请选择行业" clearable filterable style="width: 100%" :disabled="!data.isAdmin">
              <el-option v-for="o in INDUSTRY_OPTIONS" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="人员规模">
            <el-select v-model="form.scaleCode" placeholder="请选择规模" clearable style="width: 100%" :disabled="!data.isAdmin">
              <el-option v-for="o in SCALE_OPTIONS" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="融资阶段">
            <el-select v-model="form.stageCode" placeholder="请选择融资阶段" clearable style="width: 100%" :disabled="!data.isAdmin">
              <el-option v-for="o in STAGE_OPTIONS" :key="o.code" :label="o.name" :value="o.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="所在城市">
            <el-select v-model="form.cityCode" placeholder="请选择城市" clearable style="width: 100%" :disabled="!data.isAdmin">
              <el-option v-for="c in cities" :key="c.code" :label="c.name" :value="c.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="区县">
            <el-input v-model="form.districtCode" maxlength="16" :disabled="!data.isAdmin" />
          </el-form-item>
          <el-form-item label="详细地址">
            <el-input v-model="form.address" maxlength="255" :disabled="!data.isAdmin" />
          </el-form-item>
          <el-form-item label="官网">
            <el-input v-model="form.website" maxlength="255" :disabled="!data.isAdmin" />
          </el-form-item>
          <el-form-item label="企业简介">
            <el-input v-model="form.intro" type="textarea" :rows="5" maxlength="5000" show-word-limit :disabled="!data.isAdmin" />
          </el-form-item>

          <el-divider content-position="left">福利标签与照片</el-divider>
          <el-form-item label="福利标签">
            <el-select v-model="form.benefits" multiple filterable allow-create default-first-option placeholder="选择或输入后回车" style="width: 100%" :disabled="!data.isAdmin">
              <el-option v-for="b in BENEFIT_OPTIONS" :key="b" :label="b" :value="b" />
            </el-select>
          </el-form-item>
          <el-form-item label="企业照片">
            <div style="width: 100%">
              <div v-for="(p, i) in form.photoUrls" :key="i" class="upload-row" style="margin-bottom: 8px">
                <el-image v-if="p" :src="p" fit="cover" class="photo-preview" />
                <el-input v-model="form.photoUrls[i]" maxlength="500" placeholder="环境照片 URL" :disabled="!data.isAdmin" />
                <el-button :disabled="!data.isAdmin" :loading="uploading === 'photo-' + i" @click="pickUpload('photo', i)">上传</el-button>
                <el-button :disabled="!data.isAdmin" @click="form.photoUrls.splice(i, 1)">删除</el-button>
              </div>
              <el-button v-if="data.isAdmin && form.photoUrls.length < 20" @click="form.photoUrls.push('')">+ 添加照片</el-button>
              <span v-if="data.isAdmin" class="muted">支持 jpg / png / webp / gif，单张不超过 10MB</span>
            </div>
          </el-form-item>

          <el-divider content-position="left">认证与资质信息</el-divider>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="营业执照号">{{ data.company?.businessLicenseNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="法定代表人">{{ data.company?.legalPerson || '-' }}</el-descriptions-item>
            <el-descriptions-item label="注册资本">{{ data.company?.registeredCapital || '-' }}</el-descriptions-item>
            <el-descriptions-item label="成立日期">{{ data.company?.foundedDate || '-' }}</el-descriptions-item>
            <el-descriptions-item label="认证通过时间">{{ data.company?.verifiedAt || '-' }}</el-descriptions-item>
            <el-descriptions-item label="审核备注">{{ data.company?.verifyRemark || '-' }}</el-descriptions-item>
          </el-descriptions>
          <div class="muted" style="margin-top: 8px">如需修改营业执照/法人等资质信息，请前往「入驻认证」重新提交审核。</div>

          <template v-if="data.audits?.length">
            <el-divider content-position="left">审核记录</el-divider>
            <el-timeline>
              <el-timeline-item v-for="a in data.audits" :key="a.id" :timestamp="a.createdAt" :type="a.status === 2 ? 'success' : a.status === 3 ? 'danger' : 'warning'">
                <b>{{ a.statusText }}</b>
                <span v-if="a.reviewedAt" class="muted"> · 审核于 {{ a.reviewedAt }}</span>
                <div v-if="a.remark" class="muted">审核意见：{{ a.remark }}</div>
              </el-timeline-item>
            </el-timeline>
          </template>
        </el-form>
      </template>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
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
  emptyCompanyForm,
  fillCompanyForm,
  verifyStatusTag,
  verifyStatusText
} from '@/utils/company'

const store = useUserStore()
const loading = ref(false)
const loaded = ref(false)
const saving = ref(false)
const data = ref<any>({ isRecruiter: false, hasCompany: false, company: null, audits: [] })
const form = reactive<any>(emptyCompanyForm())
const fileInput = ref<HTMLInputElement | null>(null)
const uploading = ref('')
let pendingUpload: { kind: 'logo' | 'photo'; index?: number } | null = null
const imgExts = ['jpg', 'jpeg', 'png', 'webp', 'gif']

function pickUpload(kind: 'logo' | 'photo', index?: number) {
  if (!data.value.isAdmin) return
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
  uploading.value = target.kind === 'logo' ? 'logo' : `photo-${target.index}`
  try {
    const res = await fileApi.upload(file, target.kind === 'logo' ? 'company_logo' : 'company_photo')
    const url = res.url || ''
    if (target.kind === 'logo') {
      form.logo = url
    } else {
      const idx = target.index ?? -1
      if (idx >= 0 && idx < form.photoUrls.length) form.photoUrls[idx] = url
      else if (form.photoUrls.length < 20) form.photoUrls.push(url)
    }
    ElMessage.success('图片已上传，点击「保存变更」后生效')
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
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
    loaded.value = true
  }
}

function resetForm() {
  fillCompanyForm(form, data.value.company)
  ElMessage.info('已重置为当前保存的内容')
}

async function save() {
  if (!(form.name || '').trim()) {
    ElMessage.warning('请填写企业名称')
    return
  }
  saving.value = true
  try {
    const res = await userApi.updateCompanyProfile(companyProfilePayload(form))
    data.value = res
    fillCompanyForm(form, res.company)
    await store.fetchMe().catch(() => {})
    ElMessage.success(res.reaudit ? '企业信息已变更，已提交重新审核' : '企业信息已保存')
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
.form-box { max-width: 820px; }
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.muted { color: #8fa2a3; font-size: 12px; }
.upload-row { display: flex; gap: 8px; align-items: center; width: 100%; flex-wrap: wrap; }
.logo-preview { width: 64px; height: 64px; border: 1px solid #e8f0f0; border-radius: 6px; flex-shrink: 0; }
.photo-preview { width: 48px; height: 48px; border: 1px solid #e8f0f0; border-radius: 6px; flex-shrink: 0; }
</style>
