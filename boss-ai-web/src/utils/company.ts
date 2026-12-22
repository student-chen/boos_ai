export interface CodeOption {
  code: string
  name: string
}

export const INDUSTRY_OPTIONS: CodeOption[] = [
  { code: 'internet', name: '互联网/IT' },
  { code: 'finance', name: '金融' },
  { code: 'education', name: '教育培训' },
  { code: 'medical', name: '医疗健康' },
  { code: 'manufacture', name: '制造业' },
  { code: 'realestate', name: '房地产/建筑' },
  { code: 'consumer', name: '消费/零售' },
  { code: 'logistics', name: '物流/交通' },
  { code: 'media', name: '文化/传媒' },
  { code: 'other', name: '其他' }
]

export const SCALE_OPTIONS: CodeOption[] = [
  { code: '0-20', name: '20人以下' },
  { code: '20-99', name: '20-99人' },
  { code: '100-499', name: '100-499人' },
  { code: '500-999', name: '500-999人' },
  { code: '1000-9999', name: '1000-9999人' },
  { code: '10000+', name: '10000人以上' }
]

export const STAGE_OPTIONS: CodeOption[] = [
  { code: 'none', name: '未融资' },
  { code: 'angel', name: '天使轮' },
  { code: 'a', name: 'A轮' },
  { code: 'b', name: 'B轮' },
  { code: 'c', name: 'C轮' },
  { code: 'd', name: 'D轮及以上' },
  { code: 'ipo', name: '已上市' },
  { code: 'other', name: '不需要融资' }
]

export const BENEFIT_OPTIONS = ['五险一金', '年终奖', '带薪年假', '弹性工作', '定期体检', '股票期权', '餐补', '交通补助', '节日福利', '团建']

function optionName(list: CodeOption[], code?: string) {
  if (!code) return ''
  return list.find((x) => x.code === code)?.name || code
}

export const industryName = (code?: string) => optionName(INDUSTRY_OPTIONS, code)
export const scaleName = (code?: string) => optionName(SCALE_OPTIONS, code)
export const stageName = (code?: string) => optionName(STAGE_OPTIONS, code)

export const VERIFY_STATUS: Record<number, string> = { 0: '未认证', 1: '待审核', 2: '已认证', 3: '认证驳回' }
export const verifyStatusText = (s?: number | null) => VERIFY_STATUS[Number(s ?? 0)] || '未认证'
export const verifyStatusTag = (s?: number | null) => {
  const n = Number(s ?? 0)
  return n === 2 ? 'success' : n === 1 ? 'warning' : n === 3 ? 'danger' : 'info'
}

export const AUDIT_STATUS: Record<number, string> = { 1: '待审核', 2: '已通过', 3: '已驳回' }
export const auditStatusText = (s?: number | null) => AUDIT_STATUS[Number(s ?? 0)] || ''
export const auditStatusTag = (s?: number | null) => {
  const n = Number(s ?? 0)
  return n === 2 ? 'success' : n === 3 ? 'danger' : 'warning'
}

export const MEMBER_ROLES = [
  { value: 2, label: 'HR' },
  { value: 3, label: '面试官' }
]

export const emptyCompanyForm = () => ({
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

export function fillCompanyForm(target: any, c: any) {
  if (!c) return
  Object.assign(target, {
    name: c.name || '',
    shortName: c.shortName || '',
    logo: c.logo || '',
    industryCode: c.industryCode || '',
    scaleCode: c.scaleCode || '',
    stageCode: c.stageCode || '',
    cityCode: c.cityCode || '',
    districtCode: c.districtCode || '',
    address: c.address || '',
    website: c.website || '',
    intro: c.intro || '',
    benefits: Array.isArray(c.benefits) ? [...c.benefits] : [],
    photoUrls: Array.isArray(c.photoUrls) ? [...c.photoUrls] : [],
    businessLicenseNo: c.businessLicenseNo || '',
    businessLicenseUrl: c.businessLicenseUrl || '',
    legalPerson: c.legalPerson || '',
    registeredCapital: c.registeredCapital || '',
    foundedDate: c.foundedDate || ''
  })
}

export function companyProfilePayload(f: any) {
  return {
    name: (f.name || '').trim(),
    shortName: (f.shortName || '').trim(),
    logo: (f.logo || '').trim(),
    industryCode: f.industryCode || '',
    scaleCode: f.scaleCode || '',
    stageCode: f.stageCode || '',
    cityCode: f.cityCode || '',
    districtCode: (f.districtCode || '').trim(),
    address: (f.address || '').trim(),
    website: (f.website || '').trim(),
    intro: (f.intro || '').trim(),
    benefits: f.benefits || [],
    photoUrls: (f.photoUrls || []).map((s: string) => (s || '').trim()).filter((s: string) => s)
  }
}

export function companyVerifyPayload(f: any) {
  return {
    businessLicenseNo: (f.businessLicenseNo || '').trim(),
    businessLicenseUrl: (f.businessLicenseUrl || '').trim(),
    legalPerson: (f.legalPerson || '').trim(),
    registeredCapital: (f.registeredCapital || '').trim(),
    foundedDate: f.foundedDate || ''
  }
}
