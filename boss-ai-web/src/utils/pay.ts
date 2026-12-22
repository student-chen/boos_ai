export const PAY_CHANNELS = [
  { value: 5, label: 'Mock 支付（联调）', desc: '提交订单后进入 Mock 收银台，模拟支付成功/失败', disabled: false },
  { value: 1, label: '微信支付', desc: '暂未开通，敬请期待', disabled: true },
  { value: 2, label: '支付宝', desc: '暂未开通，敬请期待', disabled: true }
]

export const PACKAGE_GROUPS = [
  { value: 1, label: '会员套餐' },
  { value: 2, label: '直豆充值' },
  { value: 3, label: '道具与卡券' },
  { value: 4, label: '组合套餐' }
]

export const ORDER_STATUS_OPTIONS = [
  { value: '0', label: '待支付' },
  { value: '1', label: '已支付' },
  { value: '2', label: '已取消' },
  { value: '3', label: '已关闭' },
  { value: '4', label: '已退款' },
  { value: '5', label: '支付失败' }
]

export function yuan(cents?: number | null): string {
  return (Number(cents || 0) / 100).toFixed(2)
}

export function shortTime(t?: string | null): string {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 16)
}

export function payStatusText(status?: number): string {
  switch (status) {
    case 0: return '待支付'
    case 1: return '已支付'
    case 2: return '已取消'
    case 3: return '已关闭'
    case 4: return '已退款'
    case 5: return '支付失败'
    default: return '未知'
  }
}

export function payStatusTag(status?: number): 'success' | 'info' | 'warning' | 'danger' {
  switch (status) {
    case 1: return 'success'
    case 0: return 'warning'
    case 4: return 'danger'
    case 5: return 'danger'
    default: return 'info'
  }
}

export function channelText(channel?: number): string {
  switch (channel) {
    case 1: return '微信'
    case 2: return '支付宝'
    case 3: return 'Apple IAP'
    case 4: return '线下对公'
    case 5: return 'Mock'
    default: return '-'
  }
}

export function assetName(type?: number): string {
  switch (type) {
    case 1: return '直豆'
    case 2: return '简历下载券'
    case 3: return '置顶卡'
    case 4: return '加急卡'
    case 5: return '刷新卡'
    default: return '-'
  }
}

export function packageTypeText(type?: number): string {
  switch (type) {
    case 1: return '会员'
    case 2: return '直豆'
    case 3: return '道具'
    case 4: return '组合'
    default: return '商品'
  }
}

export function bizTypeText(bizType?: string): string {
  const map: Record<string, string> = {
    order_pay: '订单购买',
    order_refund: '退款扣回',
    daily_grant: '每日赠送',
    admin_adjust: '后台调整',
    adjust: '补发/调整',
    resume_view: '查看简历',
    resume_download: '下载简历',
    contact_exchange: '联系方式交换',
    job_card: '道具卡使用',
    concurrency_test: '并发测试'
  }
  return map[bizType || ''] || bizType || '-'
}

const GRANT_LABELS: Record<string, (v: any) => string | null> = {
  chatDaily: (v) => `每日沟通 ${v} 次`,
  resumeTop: (v) => `简历置顶 ${v} 次`,
  customGreeting: (v) => `自定义招呼语 ${v} 条`,
  vipBadge: (v) => (v ? 'VIP 标识' : null),
  priority: (v) => (v === true ? '优先展示' : Number(v) > 1 ? `优先展示权重 ${v}` : null),
  jobQuota: (v) => `在线职位 ${v} 个`,
  coinPerDay: (v) => `每日赠 ${v} 直豆`,
  resumeDownload: (v) => `简历下载券 ${v} 张`,
  advancedSearch: (v) => (v ? '高级筛选' : null),
  refreshDaily: (v) => `每日刷新 ${v} 次`,
  coin: (v) => `直豆 ${v}`,
  topCard: (v) => `置顶卡 ${v} 张`,
  urgentCard: (v) => `加急卡 ${v} 张`,
  refreshCard: (v) => `刷新卡 ${v} 张`
}

export function grantTags(grantConfig?: Record<string, any> | null): string[] {
  const out: string[] = []
  if (!grantConfig || typeof grantConfig !== 'object') return out
  for (const [key, val] of Object.entries(grantConfig)) {
    if (val === false || val === null || val === undefined) continue
    const fn = GRANT_LABELS[key]
    if (fn) {
      const text = fn(val)
      if (text) out.push(text)
    } else if (val === true) {
      out.push(key)
    }
  }
  return out
}
