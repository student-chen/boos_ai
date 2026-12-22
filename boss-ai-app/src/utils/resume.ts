export const RESUME_CITIES = [
  { code: '110100', name: '北京' },
  { code: '310100', name: '上海' },
  { code: '440100', name: '广州' },
  { code: '440300', name: '深圳' },
  { code: '330100', name: '杭州' },
  { code: '320100', name: '南京' },
  { code: '510100', name: '成都' },
  { code: '420100', name: '武汉' },
  { code: '500100', name: '重庆' },
  { code: '610100', name: '西安' }
]

export const WORK_YEARS_OPTIONS = [
  { code: '0', name: '经验不限' },
  { code: '1', name: '在校/应届' },
  { code: '2', name: '1年以内' },
  { code: '3', name: '1-3年' },
  { code: '4', name: '3-5年' },
  { code: '5', name: '5-10年' },
  { code: '6', name: '10年以上' }
]

export const DEGREE_OPTIONS = [
  { code: '1', name: '初中及以下' },
  { code: '2', name: '高中/中专' },
  { code: '3', name: '大专' },
  { code: '4', name: '本科' },
  { code: '5', name: '硕士' },
  { code: '6', name: '博士' }
]

export const JOB_STATUS_OPTIONS = [
  { value: 0, name: '离职-随时到岗' },
  { value: 1, name: '在职-月内到岗' },
  { value: 2, name: '在职-考虑机会' },
  { value: 3, name: '在职-暂不考虑' }
]

export const JOB_TYPE_OPTIONS = [
  { value: 1, name: '全职' },
  { value: 2, name: '兼职' },
  { value: 3, name: '实习' }
]

export const SKILL_LEVELS = [
  { value: 1, label: '了解' },
  { value: 2, label: '熟悉' },
  { value: 3, label: '掌握' },
  { value: 4, label: '熟练' },
  { value: 5, label: '精通' }
]

export const RECOMMEND_SKILLS = [
  'Java', 'Spring Boot', 'MySQL', 'PostgreSQL', 'Redis', 'Vue', 'React', 'TypeScript',
  'Python', 'Node.js', '微服务', '高并发', '数据分析', '产品设计', '项目管理', '算法', '测试', '运维'
]

export const SALARY_OPTIONS = [0, 3000, 5000, 8000, 10000, 15000, 20000, 25000, 30000, 40000, 50000, 60000]

export function cityLabel(code?: string) {
  const c = RESUME_CITIES.find((x) => x.code === code)
  return c ? c.name : code || ''
}

export function genderText(g: any) {
  const n = Number(g)
  return n === 1 ? '男' : n === 2 ? '女' : '未知'
}

export function workYearsText(code?: string) {
  const o = WORK_YEARS_OPTIONS.find((x) => x.code === String(code ?? '0'))
  return o ? o.name : '经验不限'
}

export function degreeLabel(code?: string) {
  const o = DEGREE_OPTIONS.find((x) => x.code === String(code ?? ''))
  return o ? o.name : code || '学历不限'
}

export function jobStatusText(s: any) {
  const o = JOB_STATUS_OPTIONS.find((x) => x.value === Number(s ?? 0))
  return o ? o.name : JOB_STATUS_OPTIONS[0].name
}

export function jobTypeText(t: any) {
  const o = JOB_TYPE_OPTIONS.find((x) => x.value === Number(t ?? 1))
  return o ? o.name : '全职'
}

export function skillLevelText(l: any) {
  const o = SKILL_LEVELS.find((x) => x.value === Number(l ?? 3))
  return o ? o.label : '掌握'
}

export function salaryOptionText(v: number) {
  if (!v) return '面议'
  return v >= 1000 ? `${Math.round(v / 1000)}K` : `${v}元`
}

export function attachmentSizeText(size: any) {
  const n = Number(size) || 0
  if (n <= 0) return '0KB'
  if (n >= 1024 * 1024) return `${(n / 1024 / 1024).toFixed(1)}MB`
  return `${Math.max(1, Math.round(n / 1024))}KB`
}

export function isTopActive(topUntil?: string) {
  if (!topUntil) return false
  const t = new Date(String(topUntil).replace(/-/g, '/')).getTime()
  return !isNaN(t) && t > Date.now()
}

export function shortTime(t?: string) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}
