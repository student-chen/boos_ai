export interface CodeOption {
  code: string
  name: string
}

export const ARTICLE_CATEGORIES = [
  { value: '', label: '全部' },
  { value: 'news', label: '资讯' },
  { value: 'guide', label: '求职指南' },
  { value: 'policy', label: '政策解读' }
]

export function articleCategoryText(c?: string) {
  const o = ARTICLE_CATEGORIES.find((x) => x.value === c)
  return o && o.value ? o.label : c || '资讯'
}

export const FAQ_CATEGORIES: Record<string, string> = {
  job: '求职与沟通',
  company: '企业认证与招聘',
  pay: '支付与会员',
  account: '账号与安全',
  other: '其他'
}

export const REPORT_REASONS = [
  { code: 'fake_job', label: '虚假职位' },
  { code: 'salary_fake', label: '薪资不实' },
  { code: 'fraud', label: '传销/诈骗' },
  { code: 'porn', label: '色情低俗' },
  { code: 'harass', label: '广告骚扰' },
  { code: 'illegal_fee', label: '违规收费' },
  { code: 'company_fake', label: '企业信息不实' },
  { code: 'other', label: '其他' }
]

export const TARGET_TYPE_TEXT: Record<number, string> = { 1: '职位', 2: '企业', 3: '用户', 4: '聊天消息', 5: '简历' }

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

export const COMPANY_BENEFIT_OPTIONS = ['五险一金', '年终奖', '带薪年假', '弹性工作', '定期体检', '股票期权', '餐补', '交通补助', '节日福利', '团建']

function optionName(list: CodeOption[], code?: string) {
  if (!code) return ''
  const o = list.find((x) => x.code === code)
  return o ? o.name : code
}
export const industryName = (code?: string) => optionName(INDUSTRY_OPTIONS, code)
export const scaleName = (code?: string) => optionName(SCALE_OPTIONS, code)
export const stageName = (code?: string) => optionName(STAGE_OPTIONS, code)

export function shortTime(t?: string) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

export function sanitizeHtml(html?: string) {
  let s = String(html || '')
  s = s.replace(/<\s*(script|style|iframe|object|embed|form|link|meta)[^>]*>[\s\S]*?<\s*\/\s*\1\s*>/gi, '')
  s = s.replace(/<\s*(script|style|iframe|object|embed|form|link|meta)[^>]*\/?>/gi, '')
  s = s.replace(/\son[a-z]+\s*=\s*("[^"]*"|'[^']*'|[^\s>]+)/gi, '')
  s = s.replace(/(href|src)\s*=\s*("|')\s*javascript:[^"']*\2/gi, '$1=$2#$2')
  return s
}
