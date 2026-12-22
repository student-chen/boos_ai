export const PAY_CHANNELS = [
  { value: 5, label: 'Mock 支付', desc: '演示环境模拟支付，点击后即时到账', disabled: false },
  { value: 1, label: '微信支付', desc: '暂未开通，敬请期待', disabled: true },
  { value: 2, label: '支付宝', desc: '暂未开通，敬请期待', disabled: true }
]

export const ORDER_STATUS_TABS = [
  { value: '', label: '全部' },
  { value: '0', label: '待支付' },
  { value: '1', label: '已支付' },
  { value: '2', label: '已取消' },
  { value: '3', label: '已关闭' },
  { value: '4', label: '已退款' },
  { value: '5', label: '支付失败' }
]

export const ASSET_TYPES = [
  { value: 1, label: '直豆' },
  { value: 2, label: '简历下载券' },
  { value: 3, label: '置顶卡' },
  { value: 4, label: '加急卡' },
  { value: 5, label: '刷新卡' }
]

export const PACKAGE_GROUPS = [
  { value: 1, label: '会员套餐' },
  { value: 2, label: '直豆充值' },
  { value: 3, label: '道具与卡券' },
  { value: 4, label: '组合套餐' }
]

export function yuan(cents: any) {
  return (Number(cents || 0) / 100).toFixed(2)
}

export function shortTime(t?: string) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

const STATUS_TEXT: Record<string, string> = {
  '0': '待支付',
  '1': '已支付',
  '2': '已取消',
  '3': '已关闭',
  '4': '已退款',
  '5': '支付失败'
}
export function payStatusText(s: any) {
  return STATUS_TEXT[String(s)] || '未知状态'
}
export function payStatusColor(s: any) {
  switch (Number(s)) {
    case 1: return '#67c23a'
    case 0: return '#e6a23c'
    case 4:
    case 5: return '#f56c6c'
    default: return '#8fa2a3'
  }
}

const CHANNEL_TEXT: Record<string, string> = { '1': '微信支付', '2': '支付宝', '3': 'Apple 支付', '4': '线下支付', '5': 'Mock 支付' }
export function channelText(c: any) {
  return CHANNEL_TEXT[String(c)] || '未知方式'
}

const ASSET_NAME: Record<string, string> = { '1': '直豆', '2': '简历下载券', '3': '置顶卡', '4': '加急卡', '5': '刷新卡' }
export function assetName(t: any) {
  return ASSET_NAME[String(t)] || '资产'
}

export function packageTypeText(t: any) {
  switch (Number(t)) {
    case 1: return '会员套餐'
    case 2: return '直豆充值'
    case 3: return '道具与卡券'
    case 4: return '组合套餐'
    default: return '商品'
  }
}

const BIZ_TEXT: Record<string, string> = {
  order_pay: '订单购买',
  order_refund: '退款扣回',
  daily_grant: '每日赠送',
  admin_adjust: '后台调整',
  adjust: '补发或调整',
  resume_view: '查看简历',
  resume_download: '下载简历',
  contact_exchange: '联系方式交换',
  job_card: '道具卡使用',
  concurrency_test: '并发测试'
}
export function bizTypeText(t?: string) {
  return (t && BIZ_TEXT[t]) || t || '—'
}

const GRANT_LABELS: Record<string, (v: any) => string> = {
  chatDaily: (v) => `每日沟通 ${v} 次`,
  resumeTop: (v) => `简历置顶 ${v} 次/月`,
  customGreeting: () => '专属招呼语',
  vipBadge: () => 'VIP 身份标识',
  priority: () => '优先展示',
  jobQuota: (v) => `在线职位 ${v} 个`,
  coinPerDay: (v) => `每日赠直豆 ${v}`,
  resumeDownload: (v) => `简历下载 ${v} 份/月`,
  advancedSearch: () => '高级筛选',
  refreshDaily: (v) => `每日刷新 ${v} 次`,
  coin: (v) => `直豆 ${v} 个`,
  topCard: (v) => `置顶卡 ${v} 张`,
  urgentCard: (v) => `加急卡 ${v} 张`,
  refreshCard: (v) => `刷新卡 ${v} 张`
}

export function grantTags(grantConfig: any): string[] {
  if (!grantConfig || typeof grantConfig !== 'object') return []
  const tags: string[] = []
  Object.keys(grantConfig).forEach((k) => {
    const v = grantConfig[k]
    if (v === false || v === null || v === undefined) return
    const fn = GRANT_LABELS[k]
    if (fn) tags.push(fn(v))
    else tags.push(k)
  })
  return tags
}
