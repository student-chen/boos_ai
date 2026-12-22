export const cities = [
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

export function cityName(code?: string) {
  if (!code) return ''
  return cities.find((c) => c.code === code)?.name || code
}

export function salaryText(job: any) {
  if (!job || job.salaryMin == null || job.salaryMax == null) return '面议'
  const fmt = (n: number) => (n >= 1000 ? Math.round(n / 1000) + 'K' : n + '')
  return `${fmt(job.salaryMin)}-${fmt(job.salaryMax)}·${job.salaryMonths || 12}薪`
}

const EXP: Record<string, string> = {
  '0': '经验不限', '1': '在校/应届', '2': '1年以内', '3': '1-3年', '4': '3-5年', '5': '5-10年', '6': '10年以上'
}
const DEGREE: Record<string, string> = {
  '0': '学历不限', '1': '初中及以下', '2': '中专/中技', '3': '大专', '4': '本科', '5': '硕士', '6': '博士'
}
const JOB_TYPE: Record<number, string> = { 1: '全职', 2: '兼职', 3: '实习' }
const JOB_STATUS: Record<number, string> = {
  0: '草稿', 1: '待审核', 2: '招聘中', 3: '审核驳回', 4: '已下线', 5: '已关闭', 6: '已过期'
}
const JOB_STATUS_TAG: Record<number, string> = {
  0: 'info', 1: 'warning', 2: 'success', 3: 'danger', 4: 'info', 5: 'info', 6: 'info'
}

export const expText = (c?: string) => EXP[c || '0'] || '经验不限'
export const degreeText = (c?: string) => DEGREE[c || '0'] || '学历不限'
export const jobTypeText = (t?: number) => JOB_TYPE[t || 1] || '全职'
export const jobStatusText = (s?: number) => JOB_STATUS[s ?? 0] || '未知'
export const jobStatusTag = (s?: number) => (JOB_STATUS_TAG[s ?? 0] as any) || 'info'
