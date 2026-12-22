export const JOB_STATUS_TABS = [
  { value: '', label: '全部' },
  { value: '0', label: '草稿' },
  { value: '1', label: '待审核' },
  { value: '2', label: '招聘中' },
  { value: '3', label: '审核驳回' },
  { value: '4', label: '已下线' },
  { value: '5', label: '已关闭' },
  { value: '6', label: '已过期' }
]

const JOB_STATUS_TEXT = ['草稿', '待审核', '招聘中', '审核驳回', '已下线', '已关闭', '已过期']

export function jobStatusText(s: any) {
  return JOB_STATUS_TEXT[Number(s)] || '未知'
}

export function jobStatusColor(s: any) {
  switch (Number(s)) {
    case 1: return '#e6a23c'
    case 2: return '#67c23a'
    case 3: return '#f56c6c'
    case 4:
    case 5:
    case 6: return '#8fa2a3'
    default: return '#5f7375'
  }
}

export const JOB_EXP_OPTIONS = [
  { value: '0', label: '经验不限' },
  { value: '1', label: '在校/应届' },
  { value: '2', label: '1年以内' },
  { value: '3', label: '1-3年' },
  { value: '4', label: '3-5年' },
  { value: '5', label: '5-10年' },
  { value: '6', label: '10年以上' }
]

export const JOB_DEGREE_OPTIONS = [
  { value: '0', label: '学历不限' },
  { value: '1', label: '初中及以下' },
  { value: '2', label: '中专/中技' },
  { value: '3', label: '大专' },
  { value: '4', label: '本科' },
  { value: '5', label: '硕士' },
  { value: '6', label: '博士' }
]

export const JOB_TYPE_OPTIONS = [
  { value: 1, label: '全职' },
  { value: 2, label: '兼职' },
  { value: 3, label: '实习' }
]

export const JOB_SALARY_OPTIONS = [3000, 5000, 6000, 8000, 10000, 12000, 15000, 20000, 25000, 30000, 40000, 50000, 60000, 80000, 100000]

export const SALARY_MONTH_OPTIONS = [12, 13, 14, 15, 16, 18, 20, 24]

export const JOB_BENEFIT_OPTIONS = ['五险一金', '年终奖', '带薪年假', '弹性工作', '定期体检', '股票期权', '餐补', '交通补助', '节日福利', '团建']

export const DURATION_OPTIONS = [15, 30, 45, 60, 90, 120, 180, 240]

export const ROUND_OPTIONS = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]

export const IV_TYPE_OPTIONS = [
  { value: 1, label: '现场面试' },
  { value: 2, label: '视频面试' },
  { value: 3, label: '电话面试' }
]

export const FB_RESULT_OPTIONS = [
  { value: 1, label: '通过' },
  { value: 2, label: '待定' },
  { value: 3, label: '不通过' }
]

export function fbResultText(r: any) {
  const o = FB_RESULT_OPTIONS.find((x) => x.value === Number(r))
  return o ? o.label : '已反馈'
}

export function verifyStatusText(s: any) {
  switch (Number(s)) {
    case 0: return '未认证'
    case 1: return '待审核'
    case 2: return '已认证'
    case 3: return '认证驳回'
    default: return '未认证'
  }
}

export function verifyStatusColor(s: any) {
  switch (Number(s)) {
    case 2: return '#67c23a'
    case 1: return '#e6a23c'
    case 3: return '#f56c6c'
    default: return '#8fa2a3'
  }
}

export function canToAppStatus(from: any, to: number) {
  const f = Number(from)
  switch (to) {
    case 2: return [0, 1, 2, 3].includes(f)
    case 4: return f === 3
    case 5: return [0, 1, 2, 3].includes(f)
    case 6: return [0, 1, 2].includes(f)
    default: return false
  }
}

const STATUS_ACTION_LABEL: Record<number, string> = { 2: '设为沟通中', 4: '录用', 5: '不合适', 6: '关闭' }

export function appStatusActions(from: any, current?: any) {
  return [2, 4, 5, 6]
    .filter((to) => Number(to) !== Number(current) && canToAppStatus(from, to))
    .map((to) => ({ to, label: STATUS_ACTION_LABEL[to] }))
}

export interface JobActionItem {
  action: 'submit' | 'offline' | 'online' | 'close' | 'copy' | 'refresh' | 'delete'
  label: string
  warn?: boolean
}

export function jobActions(status: any): JobActionItem[] {
  const s = Number(status)
  const list: JobActionItem[] = []
  if (s === 0 || s === 3) list.push({ action: 'submit', label: s === 3 ? '重新提交审核' : '提交审核' })
  if (s === 2) {
    list.push({ action: 'refresh', label: '刷新职位' })
    list.push({ action: 'offline', label: '下线' })
  }
  if (s === 4 || s === 6) list.push({ action: 'submit', label: '重新提交审核' })
  if ([1, 2, 4].includes(s)) list.push({ action: 'close', label: '关闭', warn: true })
  list.push({ action: 'copy', label: '复制' })
  if (s === 0 || s === 5) list.push({ action: 'delete', label: '删除', warn: true })
  return list
}

export const JOB_ACTION_CONFIRM: Record<string, { title: string; content: (job: any) => string; ok: string }> = {
  submit: { title: '提交审核', content: (j) => `确认提交「${j.title}」进行审核？`, ok: '提交审核' },
  offline: { title: '下线职位', content: (j) => `下线后求职者将无法看到「${j.title}」，确认下线？`, ok: '确认下线' },
  online: { title: '重新上线', content: (j) => `确认将「${j.title}」重新上线？`, ok: '重新上线' },
  close: { title: '关闭职位', content: (j) => `关闭后「${j.title}」将不再接收投递，确认关闭？`, ok: '确认关闭' },
  refresh: { title: '刷新职位', content: (j) => `刷新后「${j.title}」将排在更靠前的位置，确认刷新？`, ok: '确认刷新' },
  copy: { title: '复制职位', content: (j) => `将复制「${j.title}」为新草稿，确认复制？`, ok: '确认复制' },
  delete: { title: '删除职位', content: (j) => `删除后不可恢复，确认删除「${j.title}」？`, ok: '确认删除' }
}
