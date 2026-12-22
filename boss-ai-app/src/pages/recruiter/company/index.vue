<template>
  <view class="page">
    <view v-if="!store.token" class="card tip">
      <text class="tip-title">请先登录后管理企业信息</text>
      <button type="primary" size="mini" class="mt" @click="goLogin">去登录</button>
    </view>

    <view v-else-if="loaded && data && !data.isRecruiter" class="card tip">
      <text class="tip-title">当前账号暂无招聘者身份</text>
      <text class="muted small mt8">请使用招聘者账号登录后管理企业信息与认证</text>
    </view>

    <template v-else>
      <view v-if="loading && !loaded" class="card tip">加载中...</view>

      <template v-else>
        <view class="hero" :style="{ background: statusColor(company.verifyStatus) }">
          <view class="hero-top">
            <view class="hero-logo">
              <image v-if="form.logo" :src="form.logo" class="logo-img" mode="aspectFill" />
              <text v-else>{{ (form.shortName || form.name || '企')[0] }}</text>
            </view>
            <view class="hero-info">
              <text class="c-name">{{ form.name || '尚未创建企业' }}</text>
              <view class="hero-meta">
                <text class="verify-tag">{{ verifyStatusText(company.verifyStatus) }}</text>
                <text v-if="data.myRoleText" class="hero-role">{{ data.myRoleText }}</text>
              </view>
            </view>
          </view>
          <view v-if="bannerText" class="verify-tip">
            <text class="small">{{ bannerText }}</text>
          </view>
        </view>

        <view v-if="data.hasCompany && !data.isAdmin" class="notice">
          <text class="notice-text">您当前不是企业管理员，仅可查看企业信息与认证状态；如需修改请联系企业管理员。</text>
        </view>

        <view class="card">
          <view class="sec-head">
            <text class="sec-title">认证状态</text>
            <text class="status-tag" :style="{ color: statusColor(company.verifyStatus) }">{{ verifyStatusText(company.verifyStatus) }}</text>
          </view>
          <view class="info-row"><text class="muted">企业名称</text><text class="info-val">{{ company.name || '—' }}</text></view>
          <view class="info-row"><text class="muted">营业执照号</text><text class="info-val">{{ company.businessLicenseNo || '—' }}</text></view>
          <view class="info-row"><text class="muted">法定代表人</text><text class="info-val">{{ company.legalPerson || '—' }}</text></view>
          <view class="info-row"><text class="muted">注册资本</text><text class="info-val">{{ company.registeredCapital || '—' }}</text></view>
          <view class="info-row"><text class="muted">成立日期</text><text class="info-val">{{ company.foundedDate || '—' }}</text></view>
          <view class="info-row"><text class="muted">认证通过时间</text><text class="info-val">{{ company.verifiedAt || '—' }}</text></view>
          <view v-if="company.verifyRemark" class="info-row"><text class="muted">审核备注</text><text class="info-val remark">{{ company.verifyRemark }}</text></view>

          <template v-if="audits.length">
            <view class="sub-title">审核记录</view>
            <view v-for="a in audits" :key="a.id" class="audit-item">
              <view class="audit-dot" :style="{ background: statusColor(a.status === 1 ? 1 : a.status === 2 ? 2 : 3) }"></view>
              <view class="audit-main">
                <view class="audit-head">
                  <text class="audit-status">{{ a.statusText }}</text>
                  <text class="muted small">{{ shortTime(a.createdAt) }}</text>
                </view>
                <text v-if="a.reviewedAt" class="muted small">审核于 {{ shortTime(a.reviewedAt) }}</text>
                <text v-if="a.remark" class="audit-remark">审核意见：{{ a.remark }}</text>
              </view>
            </view>
          </template>
        </view>

        <view class="card">
          <view class="sec-head">
            <text class="sec-title">企业信息</text>
            <text v-if="!canEdit" class="muted small">只读</text>
          </view>
          <text v-if="Number(company.verifyStatus) === 2" class="hint-block">企业已认证，修改关键信息后将重新进入认证审核。</text>

          <view class="field">
            <text class="field-label">企业名称 <text class="req">*</text></text>
            <input v-model="form.name" class="input" :disabled="!canEdit" maxlength="128" placeholder="请填写营业执照上的企业全称" />
          </view>
          <view class="field">
            <text class="field-label">企业简称</text>
            <input v-model="form.shortName" class="input" :disabled="!canEdit" maxlength="64" placeholder="对外展示的简称，如：BOSS AI" />
          </view>
          <view class="field">
            <text class="field-label">企业 Logo</text>
            <view class="upload-row">
              <view class="logo-box">
                <image v-if="form.logo" :src="form.logo" class="logo-preview" mode="aspectFill" />
                <text v-else class="upload-placeholder">暂无</text>
              </view>
              <view class="upload-btns">
                <button v-if="canEdit" size="mini" type="primary" plain :loading="uploading === 'logo'" @click="pickImage('company_logo', 'logo')">上传 Logo</button>
                <button v-if="canEdit && form.logo" size="mini" plain @click="form.logo = ''">移除</button>
              </view>
            </view>
            <text class="field-hint">支持 jpg / png / webp，不超过 10MB</text>
          </view>

          <view class="field">
            <text class="field-label">所属行业</text>
            <picker mode="selector" :range="industryOpts" range-key="name" :value="industryIndex" :disabled="!canEdit" @change="onPick('industryCode', industryOpts, $event)">
              <view class="picker">{{ selectedName(industryOpts, form.industryCode) }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="field-label">人员规模</text>
            <picker mode="selector" :range="scaleOpts" range-key="name" :value="scaleIndex" :disabled="!canEdit" @change="onPick('scaleCode', scaleOpts, $event)">
              <view class="picker">{{ selectedName(scaleOpts, form.scaleCode) }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="field-label">融资阶段</text>
            <picker mode="selector" :range="stageOpts" range-key="name" :value="stageIndex" :disabled="!canEdit" @change="onPick('stageCode', stageOpts, $event)">
              <view class="picker">{{ selectedName(stageOpts, form.stageCode) }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="field-label">所在城市</text>
            <picker mode="selector" :range="cityOpts" range-key="name" :value="cityIndex" :disabled="!canEdit" @change="onPick('cityCode', cityOpts, $event)">
              <view class="picker">{{ selectedName(cityOpts, form.cityCode) }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="field-label">区县</text>
            <input v-model="form.districtCode" class="input" :disabled="!canEdit" maxlength="16" placeholder="如：浦东新区（选填）" />
          </view>
          <view class="field">
            <text class="field-label">详细地址</text>
            <input v-model="form.address" class="input" :disabled="!canEdit" maxlength="255" placeholder="办公地址" />
          </view>
          <view class="field">
            <text class="field-label">官网</text>
            <input v-model="form.website" class="input" :disabled="!canEdit" maxlength="255" placeholder="https://（选填）" />
          </view>
          <view class="field">
            <text class="field-label">企业简介</text>
            <textarea v-model="form.intro" class="textarea" :disabled="!canEdit" maxlength="5000" placeholder="介绍公司业务、团队与文化" />
          </view>

          <view class="field">
            <text class="field-label">福利标签</text>
            <view class="chips">
              <text v-for="b in COMPANY_BENEFIT_OPTIONS" :key="b" :class="['chip', form.benefits.includes(b) ? 'chip-on' : '']" @click="toggleBenefit(b)">{{ b }}</text>
            </view>
            <view v-if="canEdit" class="custom-row">
              <input v-model="customBenefit" class="input custom-input" maxlength="30" placeholder="自定义福利标签" @confirm="addBenefit" />
              <button size="mini" plain @click="addBenefit">添加</button>
            </view>
            <view v-if="form.benefits.length" class="chips mt12">
              <text v-for="(b, i) in form.benefits" :key="b + i" class="chip chip-on">{{ b }}<text v-if="canEdit" class="chip-x" @click="removeBenefit(i)"> ×</text></text>
            </view>
          </view>

          <view class="field">
            <text class="field-label">企业照片（{{ form.photoUrls.length }}/20）</text>
            <view class="photo-grid">
              <view v-for="(p, i) in form.photoUrls" :key="p + i" class="photo-item">
                <image :src="p" class="photo" mode="aspectFill" @click="previewPhoto(i)" />
                <text v-if="canEdit" class="photo-del" @click="removePhoto(i)">×</text>
              </view>
              <view v-if="canEdit && form.photoUrls.length < 20" class="photo-add" @click="pickImage('company_photo', 'photo')">
                <text class="photo-add-plus">＋</text>
                <text class="photo-add-text">{{ uploading === 'photo' ? '上传中...' : '添加照片' }}</text>
              </view>
            </view>
            <text class="field-hint">支持 jpg / png / webp，单张不超过 10MB</text>
          </view>

          <button v-if="canEdit" type="primary" class="mt" :loading="saving" :disabled="saving || uploading" @click="saveInfo">保存企业信息</button>
        </view>

        <view v-if="canEdit && showVerifyForm" class="card">
          <view class="sec-head">
            <text class="sec-title">企业认证资料</text>
            <text class="muted small">提交后由平台审核</text>
          </view>
          <text class="hint-block">请填写与营业执照一致的认证资料，审核通过后企业将获得认证标识与更多曝光。</text>
          <view class="field">
            <text class="field-label">营业执照号 <text class="req">*</text></text>
            <input v-model="verifyForm.businessLicenseNo" class="input" maxlength="64" placeholder="统一社会信用代码/营业执照号（6-64位字母数字）" />
          </view>
          <view class="field">
            <text class="field-label">法定代表人 <text class="req">*</text></text>
            <input v-model="verifyForm.legalPerson" class="input" maxlength="32" placeholder="法人真实姓名（2-32位中文或字母）" />
          </view>
          <view class="field">
            <text class="field-label">注册资本</text>
            <input v-model="verifyForm.registeredCapital" class="input" maxlength="64" placeholder="如：1000万元人民币（选填）" />
          </view>
          <view class="field">
            <text class="field-label">成立日期</text>
            <picker mode="date" :value="verifyForm.foundedDate" @change="onFoundedChange">
              <view class="picker">{{ verifyForm.foundedDate || '选择成立日期（选填）' }}</view>
            </picker>
          </view>
          <view class="field">
            <text class="field-label">营业执照图片 <text class="req">*</text></text>
            <view class="upload-row">
              <view class="license-box" @click="previewLicense">
                <image v-if="verifyForm.businessLicenseUrl" :src="verifyForm.businessLicenseUrl" class="license-preview" mode="aspectFit" />
                <text v-else class="upload-placeholder">未上传</text>
              </view>
              <view class="upload-btns">
                <button size="mini" type="primary" plain :loading="uploading === 'license'" @click="pickImage('license', 'license')">上传执照</button>
                <button v-if="verifyForm.businessLicenseUrl" size="mini" plain @click="verifyForm.businessLicenseUrl = ''">移除</button>
              </view>
            </view>
            <text class="field-hint">支持 jpg / png / webp，不超过 10MB</text>
          </view>
          <button type="primary" class="mt" :loading="saving" :disabled="saving || uploading" @click="submitVerify">提交认证审核</button>
        </view>

        <view v-else-if="canEdit && Number(company.verifyStatus) === 1" class="card pending-card">
          <text class="pending-title">认证资料已提交，等待平台审核</text>
          <text class="muted small mt8">审核期间如需修改企业信息可保存更新，审核结果将通过站内通知告知。</text>
        </view>
      </template>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { companyApi } from '@/api/company'
import { fileApi } from '@/api/file'
import { uploadFile } from '@/utils/upload'
import { verifyStatusColor, verifyStatusText } from '@/utils/recruiter'
import { shortTime } from '@/utils/content'
import { RESUME_CITIES } from '@/utils/resume'
import { COMPANY_BENEFIT_OPTIONS, INDUSTRY_OPTIONS, SCALE_OPTIONS, STAGE_OPTIONS } from '@/utils/content'

const store = useUserStore()
const loading = ref(false)
const loaded = ref(false)
const saving = ref(false)
const uploading = ref('')
const data = ref<any>({ isRecruiter: false, hasCompany: false, company: {}, audits: [] })
const customBenefit = ref('')

const industryOpts = [{ code: '', name: '请选择行业' }, ...INDUSTRY_OPTIONS]
const scaleOpts = [{ code: '', name: '请选择规模' }, ...SCALE_OPTIONS]
const stageOpts = [{ code: '', name: '请选择融资阶段' }, ...STAGE_OPTIONS]
const cityOpts = [{ code: '', name: '请选择城市' }, ...RESUME_CITIES]

const form = reactive<any>({
  name: '',
  shortName: '',
  logo: '',
  industryCode: '',
  scaleCode: '',
  stageCode: '',
  cityCode: '',
  districtCode: '',
  address: '',
  website: '',
  intro: '',
  benefits: [] as string[],
  photoUrls: [] as string[],
  businessLicenseNo: '',
  businessLicenseUrl: '',
  legalPerson: '',
  registeredCapital: '',
  foundedDate: ''
})
const verifyForm = reactive<any>({
  businessLicenseNo: '',
  legalPerson: '',
  registeredCapital: '',
  foundedDate: '',
  businessLicenseUrl: ''
})

const company = computed<any>(() => data.value?.company || {})
const audits = computed<any[]>(() => (Array.isArray(data.value?.audits) ? data.value.audits : []))
const canEdit = computed(() => !!data.value?.isRecruiter && (!!data.value?.isAdmin || !data.value?.hasCompany))
const showVerifyForm = computed(() => {
  const vs = Number(company.value.verifyStatus || 0)
  return !data.value?.hasCompany || vs === 0 || vs === 3
})
const bannerText = computed(() => {
  const vs = Number(company.value.verifyStatus || 0)
  if (!data.value?.hasCompany) return '尚未创建企业，请填写企业基本信息并提交认证'
  if (vs === 1) return '企业认证审核中，请耐心等待审核结果'
  if (vs === 2) return `企业已完成认证${company.value.verifiedAt ? '（' + shortTime(company.value.verifiedAt) + '）' : ''}，修改关键信息后将重新审核`
  if (vs === 3) return company.value.verifyRemark ? `认证被驳回：${company.value.verifyRemark}` : '企业认证被驳回，请修改资料后重新提交'
  return '企业尚未提交认证，完善信息并提交认证可获得认证标识'
})

const industryIndex = computed(() => Math.max(0, industryOpts.findIndex((x: any) => x.code === form.industryCode)))
const scaleIndex = computed(() => Math.max(0, scaleOpts.findIndex((x: any) => x.code === form.scaleCode)))
const stageIndex = computed(() => Math.max(0, stageOpts.findIndex((x: any) => x.code === form.stageCode)))
const cityIndex = computed(() => Math.max(0, cityOpts.findIndex((x: any) => x.code === form.cityCode)))

function statusColor(s: any) {
  return verifyStatusColor(s)
}
function selectedName(list: any[], code: string) {
  const o = list.find((x) => x.code === code)
  return o ? o.name : list[0].name
}
function onPick(key: string, list: any[], e: any) {
  if (!canEdit.value) return
  const idx = Number(e?.detail?.value) || 0
  const o = list[idx]
  ;(form as any)[key] = o ? o.code : ''
}
function onFoundedChange(e: any) {
  verifyForm.foundedDate = String(e?.detail?.value || '')
}

function goLogin() {
  uni.navigateTo({ url: '/pages/login/login' })
}

function fillForm(c: any) {
  if (!c) return
  form.name = c.name || ''
  form.shortName = c.shortName || ''
  form.logo = c.logo || ''
  form.industryCode = c.industryCode || ''
  form.scaleCode = c.scaleCode || ''
  form.stageCode = c.stageCode || ''
  form.cityCode = c.cityCode || ''
  form.districtCode = c.districtCode || ''
  form.address = c.address || ''
  form.website = c.website || ''
  form.intro = c.intro || ''
  form.benefits = Array.isArray(c.benefits) ? [...c.benefits] : []
  form.photoUrls = Array.isArray(c.photoUrls) ? [...c.photoUrls] : []
  form.businessLicenseNo = c.businessLicenseNo || ''
  form.businessLicenseUrl = c.businessLicenseUrl || ''
  form.legalPerson = c.legalPerson || ''
  form.registeredCapital = c.registeredCapital || ''
  form.foundedDate = c.foundedDate || ''
  verifyForm.businessLicenseNo = c.businessLicenseNo || ''
  verifyForm.legalPerson = c.legalPerson || ''
  verifyForm.registeredCapital = c.registeredCapital || ''
  verifyForm.foundedDate = c.foundedDate || ''
  verifyForm.businessLicenseUrl = c.businessLicenseUrl || ''
}

function toggleBenefit(b: string) {
  if (!canEdit.value) return
  const idx = form.benefits.indexOf(b)
  if (idx >= 0) form.benefits.splice(idx, 1)
  else if (form.benefits.length < 20) form.benefits.push(b)
}
function addBenefit() {
  if (!canEdit.value) return
  const v = customBenefit.value.trim()
  if (!v) return
  if (v.length > 30) {
    uni.showToast({ title: '福利标签不超过 30 字', icon: 'none' })
    return
  }
  if (form.benefits.includes(v)) {
    customBenefit.value = ''
    return
  }
  if (form.benefits.length >= 20) {
    uni.showToast({ title: '最多添加 20 个福利标签', icon: 'none' })
    return
  }
  form.benefits.push(v)
  customBenefit.value = ''
}
function removeBenefit(i: number) {
  if (!canEdit.value) return
  form.benefits.splice(i, 1)
}
function removePhoto(i: number) {
  if (!canEdit.value) return
  form.photoUrls.splice(i, 1)
}
function previewPhoto(i: number) {
  uni.previewImage({ urls: form.photoUrls, current: i })
}
function previewLicense() {
  if (verifyForm.businessLicenseUrl) {
    uni.previewImage({ urls: [verifyForm.businessLicenseUrl] })
  }
}

function pickImage(bizType: string, kind: 'logo' | 'photo' | 'license') {
  if (uploading.value) return
  if (kind === 'photo' && form.photoUrls.length >= 20) {
    uni.showToast({ title: '最多上传 20 张企业照片', icon: 'none' })
    return
  }
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: async (res: any) => {
      const rawPath = String(res?.tempFilePaths?.[0] || '')
      if (!rawPath) return
      const file = res?.tempFiles?.[0] || {}
      const base = String(file.name || rawPath.split('?')[0].split('/').pop() || '')
      const ext = base.indexOf('.') >= 0 ? (base.split('.').pop() || '').toLowerCase() : 'jpg'
      if (['jpg', 'jpeg', 'png', 'webp'].indexOf(ext) < 0) {
        uni.showToast({ title: '仅支持 jpg / png / webp 图片', icon: 'none' })
        return
      }
      const size = Number(file.size) || 0
      if (size > 10 * 1024 * 1024) {
        uni.showToast({ title: '图片大小需在 10MB 以内', icon: 'none' })
        return
      }
      uploading.value = kind
      try {
        const up = await uploadFile(rawPath, bizType)
        let url = up.url || ''
        if (!url && up.fileId != null) {
          const info = await fileApi.fileUrl(up.fileId)
          url = (info && info.url) || ''
        }
        if (!url) {
          uni.showToast({ title: '图片上传失败，未获取到访问地址', icon: 'none' })
          return
        }
        if (kind === 'logo') form.logo = url
        else if (kind === 'license') verifyForm.businessLicenseUrl = url
        else if (form.photoUrls.length < 20) form.photoUrls.push(url)
        uni.showToast({ title: '图片已上传', icon: 'success' })
      } catch {
        /* 已 toast */
      } finally {
        uploading.value = ''
      }
    }
  })
}

function profilePayload() {
  return {
    name: String(form.name || '').trim(),
    shortName: String(form.shortName || '').trim(),
    logo: String(form.logo || '').trim(),
    industryCode: form.industryCode || '',
    scaleCode: form.scaleCode || '',
    stageCode: form.stageCode || '',
    cityCode: form.cityCode || '',
    districtCode: String(form.districtCode || '').trim(),
    address: String(form.address || '').trim(),
    website: String(form.website || '').trim(),
    intro: String(form.intro || '').trim(),
    benefits: [...form.benefits],
    photoUrls: form.photoUrls.map((s: string) => String(s || '').trim()).filter((s: string) => !!s)
  }
}

function applyResult(res: any) {
  if (!res) return
  data.value = res
  fillForm(res.company || null)
}

async function load() {
  loading.value = true
  try {
    if (!store.me) {
      try {
        await store.fetchMe()
      } catch {
        /* ignore */
      }
    }
    const res = await companyApi.profile()
    data.value = res || { isRecruiter: false, hasCompany: false, company: {}, audits: [] }
    fillForm(data.value.company)
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
    loaded.value = true
  }
}

async function saveInfo() {
  if (saving.value) return
  if (!String(form.name || '').trim()) {
    uni.showToast({ title: '请填写企业名称', icon: 'none' })
    return
  }
  if (String(form.name || '').trim().length < 2) {
    uni.showToast({ title: '企业名称长度需为 2-128 个字符', icon: 'none' })
    return
  }
  saving.value = true
  try {
    const res = await companyApi.updateProfile(profilePayload())
    applyResult(res)
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
    uni.showToast({ title: res && res.reaudit ? '信息已变更，重新进入认证审核' : '企业信息已保存', icon: 'none' })
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

async function submitVerify() {
  if (saving.value) return
  if (!String(form.name || '').trim()) {
    uni.showToast({ title: '请先填写企业名称', icon: 'none' })
    return
  }
  const licenseNo = String(verifyForm.businessLicenseNo || '').trim()
  const legalPerson = String(verifyForm.legalPerson || '').trim()
  const licenseUrl = String(verifyForm.businessLicenseUrl || '').trim()
  if (!licenseNo || !legalPerson || !licenseUrl) {
    uni.showToast({ title: '请完整填写营业执照号、法定代表人和营业执照图片', icon: 'none' })
    return
  }
  if (!/^[0-9A-Za-z\-]{6,64}$/.test(licenseNo)) {
    uni.showToast({ title: '营业执照号需为 6-64 位字母数字', icon: 'none' })
    return
  }
  if (!/^[\u4e00-\u9fa5A-Za-z·]{2,32}$/.test(legalPerson)) {
    uni.showToast({ title: '请填写正确的法人姓名（2-32位中文或字母）', icon: 'none' })
    return
  }
  saving.value = true
  try {
    const saved = await companyApi.updateProfile(profilePayload())
    applyResult(saved)
    const res = await companyApi.submitVerify({
      businessLicenseNo: licenseNo,
      businessLicenseUrl: licenseUrl,
      legalPerson,
      registeredCapital: String(verifyForm.registeredCapital || '').trim(),
      foundedDate: verifyForm.foundedDate || ''
    })
    applyResult(res)
    try {
      await store.fetchMe()
    } catch {
      /* ignore */
    }
    uni.showToast({ title: '认证资料已提交，等待平台审核', icon: 'none' })
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

onShow(() => {
  if (store.token) load()
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 28rpx; margin-top: 20rpx; }
.card.tip { display: flex; flex-direction: column; align-items: center; padding: 64rpx 32rpx; font-size: 28rpx; color: #5f7375; }
.tip-title { font-size: 30rpx; font-weight: 600; color: #5f7375; }
.mt { margin-top: 26rpx; }
.mt8 { margin-top: 10rpx; }
.mt12 { margin-top: 12rpx; }
.muted { color: #8fa2a3; font-size: 24rpx; }
.small { font-size: 23rpx; }
.hero { border-radius: 16rpx; padding: 32rpx; }
.hero-top { display: flex; align-items: center; }
.hero-logo { width: 100rpx; height: 100rpx; border-radius: 20rpx; background: rgba(255, 255, 255, 0.22); display: flex; align-items: center; justify-content: center; font-size: 40rpx; font-weight: 700; color: #fff; overflow: hidden; flex-shrink: 0; }
.logo-img { width: 100rpx; height: 100rpx; }
.hero-info { margin-left: 22rpx; flex: 1; min-width: 0; display: flex; flex-direction: column; }
.c-name { font-size: 34rpx; font-weight: 700; color: #fff; }
.hero-meta { margin-top: 10rpx; display: flex; align-items: center; gap: 14rpx; flex-wrap: wrap; }
.verify-tag { font-size: 21rpx; background: #fff; padding: 2rpx 14rpx; border-radius: 8rpx; color: #1f2d2f; }
.hero-role { font-size: 22rpx; color: rgba(255, 255, 255, 0.9); }
.verify-tip { margin-top: 18rpx; background: rgba(255, 255, 255, 0.18); border-radius: 10rpx; padding: 14rpx 18rpx; color: #fff; }
.notice { margin-top: 20rpx; background: #fdf6ec; border-radius: 12rpx; padding: 18rpx 22rpx; }
.notice-text { font-size: 24rpx; color: #b88230; line-height: 1.6; }
.sec-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8rpx; }
.sec-title { font-size: 30rpx; font-weight: 600; color: #1f2d2f; }
.status-tag { font-size: 24rpx; font-weight: 600; }
.sub-title { margin-top: 24rpx; font-size: 27rpx; font-weight: 600; color: #1f2d2f; }
.info-row { display: flex; justify-content: space-between; align-items: flex-start; padding: 18rpx 0; border-bottom: 1rpx solid #edf4f4; font-size: 27rpx; gap: 20rpx; }
.info-row:last-of-type { border-bottom: none; }
.info-val { color: #1f2d2f; text-align: right; flex: 1; word-break: break-all; }
.info-val.remark { color: #e6a23c; }
.audit-item { display: flex; gap: 16rpx; padding: 16rpx 0; }
.audit-dot { width: 16rpx; height: 16rpx; border-radius: 50%; margin-top: 10rpx; flex-shrink: 0; }
.audit-main { flex: 1; display: flex; flex-direction: column; }
.audit-head { display: flex; justify-content: space-between; align-items: center; gap: 14rpx; }
.audit-status { font-size: 26rpx; font-weight: 600; color: #1f2d2f; }
.audit-remark { margin-top: 6rpx; font-size: 24rpx; color: #8fa2a3; line-height: 1.5; }
.hint-block { display: block; margin: 10rpx 0 6rpx; font-size: 23rpx; color: #8fa2a3; line-height: 1.6; }
.field { margin-top: 20rpx; display: flex; flex-direction: column; }
.field-label { font-size: 25rpx; color: #5f7375; margin-bottom: 10rpx; }
.req { color: #f56c6c; }
.input { background: #f2f8f8; border-radius: 12rpx; padding: 18rpx 22rpx; font-size: 27rpx; min-height: 42rpx; }
.textarea { width: 100%; height: 200rpx; box-sizing: border-box; background: #f2f8f8; border-radius: 12rpx; padding: 18rpx 22rpx; font-size: 27rpx; }
.picker { background: #f2f8f8; border-radius: 12rpx; padding: 18rpx 22rpx; font-size: 27rpx; color: #1f2d2f; }
.field-hint { margin-top: 8rpx; font-size: 22rpx; color: #a9b8b9; }
.upload-row { display: flex; align-items: center; gap: 20rpx; }
.logo-box { width: 120rpx; height: 120rpx; border-radius: 16rpx; background: #f2f8f8; border: 1rpx dashed #dcdfe6; display: flex; align-items: center; justify-content: center; overflow: hidden; flex-shrink: 0; }
.logo-preview { width: 120rpx; height: 120rpx; }
.license-box { width: 220rpx; height: 150rpx; border-radius: 12rpx; background: #f2f8f8; border: 1rpx dashed #dcdfe6; display: flex; align-items: center; justify-content: center; overflow: hidden; flex-shrink: 0; }
.license-preview { width: 220rpx; height: 150rpx; }
.upload-placeholder { font-size: 22rpx; color: #a9b8b9; }
.upload-btns { display: flex; flex-direction: column; gap: 14rpx; }
.upload-btns button { margin: 0; }
.chips { display: flex; flex-wrap: wrap; gap: 12rpx; }
.chip { font-size: 24rpx; padding: 8rpx 20rpx; border-radius: 28rpx; background: #f4f4f5; color: #5f7375; }
.chip-on { background: #e8f8f7; color: #0aa59c; }
.chip-x { color: #8fa2a3; }
.custom-row { margin-top: 14rpx; display: flex; align-items: center; gap: 14rpx; }
.custom-input { flex: 1; }
.custom-row button { margin: 0; flex-shrink: 0; }
.photo-grid { display: flex; flex-wrap: wrap; gap: 16rpx; }
.photo-item { position: relative; width: 160rpx; height: 120rpx; border-radius: 12rpx; overflow: hidden; }
.photo { width: 160rpx; height: 120rpx; }
.photo-del { position: absolute; top: 0; right: 0; width: 38rpx; height: 38rpx; line-height: 34rpx; text-align: center; background: rgba(0, 0, 0, 0.55); color: #fff; font-size: 28rpx; border-bottom-left-radius: 12rpx; }
.photo-add { width: 160rpx; height: 120rpx; border-radius: 12rpx; border: 2rpx dashed #dcdfe6; background: #f3f9f9; display: flex; flex-direction: column; align-items: center; justify-content: center; box-sizing: border-box; }
.photo-add-plus { font-size: 40rpx; color: #8fa2a3; line-height: 1; }
.photo-add-text { margin-top: 6rpx; font-size: 21rpx; color: #8fa2a3; }
.pending-card { display: flex; flex-direction: column; align-items: center; padding: 44rpx 32rpx; }
.pending-title { font-size: 29rpx; font-weight: 600; color: #e6a23c; }
</style>
