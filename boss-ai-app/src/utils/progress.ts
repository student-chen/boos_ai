export const APP_STATUS_TABS = [
  { value: '', label: '全部' },
  { value: '0', label: '已投递' },
  { value: '1', label: '已查看' },
  { value: '2', label: '沟通中' },
  { value: '3', label: '面试中' },
  { value: '4', label: '已录用' },
  { value: '5', label: '不合适' },
  { value: '6', label: '已关闭' },
  { value: '7', label: '已撤回' }
]

export const IV_STATUS_TABS = [
  { value: '', label: '全部' },
  { value: '0', label: '待确认' },
  { value: '1', label: '已接受' },
  { value: '2', label: '已拒绝' },
  { value: '3', label: '改期申请中' },
  { value: '4', label: '已取消' },
  { value: '5', label: '已完成' },
  { value: '6', label: '已爽约' }
]

const APP_STATUS_TEXT = ['已投递', '已查看', '沟通中', '面试中', '已录用', '不合适', '已关闭', '已撤回']
const IV_STATUS_TEXT = ['待确认', '已接受', '已拒绝', '改期申请中', '已取消', '已完成', '已爽约']

export function appStatusText(s: any) {
  return APP_STATUS_TEXT[Number(s)] || '未知'
}

export function appStatusColor(s: any) {
  switch (Number(s)) {
    case 1:
    case 2: return '#0aa59c'
    case 3: return '#e6a23c'
    case 4: return '#67c23a'
    case 5: return '#f56c6c'
    default: return '#8fa2a3'
  }
}

export function ivStatusText(s: any) {
  return IV_STATUS_TEXT[Number(s)] || '未知'
}

export function ivStatusColor(s: any) {
  switch (Number(s)) {
    case 0: return '#e6a23c'
    case 1: return '#67c23a'
    case 2: return '#f56c6c'
    case 3: return '#e6a23c'
    case 4: return '#8fa2a3'
    case 5: return '#67c23a'
    case 6: return '#f56c6c'
    default: return '#8fa2a3'
  }
}

export function interviewTypeText(t: any) {
  switch (Number(t)) {
    case 1: return '现场面试'
    case 2: return '视频面试'
    case 3: return '电话面试'
    default: return '面试'
  }
}

export function shortTime(t?: string) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}
