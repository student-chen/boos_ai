export interface Opt {
  value: any
  label: string
  type?: string
}

function l(rows: any[][]): Opt[] {
  return rows.map((r) => ({ value: r[0], label: r[1], type: r[2] || 'info' }))
}

export const labelOf = (opts: Opt[], v: any): string => {
  if (v === null || v === undefined || v === '') return '-'
  const f = opts.find((o) => String(o.value) === String(v))
  return f ? f.label : String(v)
}

export const tagFor = (opts: Opt[], v: any): any => {
  const f = opts.find((o) => String(o.value) === String(v))
  return f?.type || 'info'
}

export const opt = {
  userStatus: l([[0, '正常', 'success'], [1, '封禁', 'danger'], [2, '注销', 'info']]),
  recruiterStatus: l([[0, '正常', 'success'], [1, '禁用', 'danger'], [2, '注销', 'info']]),
  realNameStatus: l([[0, '未认证', 'info'], [1, '已认证', 'success'], [2, '认证失败', 'danger']]),
  gender: l([[0, '未知', 'info'], [1, '男', 'primary'], [2, '女', 'success']]),
  userRole: l([[1, '求职者', 'primary'], [2, '招聘者', 'success']]),
  enableStatus: l([[0, '启用', 'success'], [1, '禁用', 'info']]),
  packageStatus: l([[0, '上架', 'success'], [1, '下架', 'info']]),
  articleStatus: l([[0, '草稿/下线', 'info'], [1, '已发布', 'success']]),
  auditStatus: l([[0, '草稿', 'info'], [1, '待审核', 'warning'], [2, '通过', 'success'], [3, '驳回', 'danger']]),
  companyVerifyStatus: l([[0, '未认证', 'info'], [1, '审核中', 'warning'], [2, '已认证', 'success'], [3, '认证驳回', 'danger']]),
  recruiterVerifyStatus: l([[0, '未认证', 'info'], [1, '已认证', 'success']]),
  companyStatus: l([[0, '正常', 'success'], [1, '禁用', 'danger']]),
  jobStatus: l([[0, '草稿', 'info'], [1, '待审核', 'warning'], [2, '招聘中', 'success'], [3, '审核驳回', 'danger'], [4, '已下线', 'info'], [5, '已关闭', 'info'], [6, '已过期', 'info']]),
  jobType: l([[1, '全职', 'primary'], [2, '兼职', 'warning'], [3, '实习', 'success']]),
  degree: l([[0, '不限'], [1, '初中及以下'], [2, '高中/中专'], [3, '大专'], [4, '本科'], [5, '硕士'], [6, '博士']]),
  experience: l([[0, '不限'], [1, '在校/应届'], [2, '1年以内'], [3, '1-3年'], [4, '3-5年'], [5, '5-10年'], [6, '10年以上']]),
  reportStatus: l([[0, '待受理', 'warning'], [1, '已受理', 'primary'], [2, '已处理', 'success'], [3, '不予处理', 'info']]),
  targetType: l([[1, '职位', 'primary'], [2, '企业', 'success'], [3, '用户', 'warning'], [4, '简历', 'info'], [5, '会话', 'info']]),
  reportReason: l([['fake_job', '虚假职位', 'danger'], ['salary_fake', '薪资不实', 'warning'], ['fraud', '传销/诈骗', 'danger'], ['porn', '色情低俗', 'danger'], ['harass', '广告骚扰', 'warning'], ['illegal_fee', '违规收费', 'danger'], ['company_fake', '企业信息不实', 'warning'], ['other', '其他', 'info']]),
  punishType: l([[1, '警告', 'warning'], [2, '禁言', 'danger'], [3, '限制功能', 'danger'], [4, '封禁账号', 'danger']]),
  punishStatus: l([[1, '生效中', 'warning'], [2, '已解除', 'success']]),
  handleAction: l([['DISMISS', '不予处理'], ['WARNING', '警告'], ['MUTE', '禁言'], ['RESTRICT', '限制功能'], ['BAN_USER', '封禁账号'], ['FORCE_OFFLINE_JOB', '强制下线职位'], ['DISABLE_COMPANY', '禁用企业']]),
  feedbackStatus: l([[0, '待回复', 'warning'], [1, '已回复', 'success']]),
  wordType: l([[1, '其他', 'info'], [2, '广告营销', 'warning'], [3, '色情低俗', 'danger'], [4, '站外引流', 'warning'], [5, '违法违规', 'danger']]),
  wordAction: l([[1, '替换为*', 'info'], [2, '拦截', 'danger'], [3, '标记审核', 'warning']]),
  packageType: l([[1, '会员套餐', 'primary'], [2, '资产包', 'success'], [3, '卡券', 'warning'], [4, '其他', 'info']]),
  orderStatus: l([[0, '待支付', 'warning'], [1, '已支付', 'success'], [2, '已取消', 'info'], [3, '已关闭', 'info'], [4, '已退款', 'danger'], [5, '支付失败', 'danger']]),
  payChannel: l([[1, '微信', 'success'], [2, '支付宝', 'primary'], [3, 'Apple IAP', 'info'], [4, '线下对公', 'warning'], [5, 'Mock', 'info']]),
  refundStatus: l([[0, '待处理', 'warning'], [1, '已退款', 'success'], [2, '已驳回', 'danger']]),
  refundChannel: l([[1, '原路退回', 'primary'], [2, '线下退款', 'warning']]),
  assetType: l([[1, '直豆', 'warning'], [2, '简历下载券', 'primary'], [3, '置顶卡', 'success'], [4, '加急卡', 'danger'], [5, '刷新卡', 'info']]),
  memberStatus: l([[1, '生效中', 'success'], [2, '已终止', 'info']]),
  bannerLinkType: l([[0, '无链接', 'info'], [1, '职位', 'primary'], [2, '企业', 'success'], [3, '站内页面', 'info'], [4, '文章', 'warning']]),
  pushAudience: l([['all', '全部用户', 'primary'], ['user', '求职者', 'success'], ['recruiter', '招聘者', 'warning'], ['ids', '指定用户', 'info']]),
  pushChannel: l([[1, '站内信', 'primary'], [2, 'Push', 'success']]),
  pushTaskStatus: l([[0, '待发送', 'warning'], [1, '已发送', 'success'], [2, '发送失败', 'danger'], [3, '发送中', 'primary'], [4, '已取消', 'info']]),
  templateChannel: l([[1, '站内信', 'primary'], [2, 'Push', 'success'], [3, '短信', 'warning']]),
  platform: l([['android', 'Android', 'success'], ['ios', 'iOS', 'primary']]),
  forceUpdate: l([[0, '否', 'info'], [1, '是', 'warning']]),
  menuType: l([[1, '目录', 'info'], [2, '菜单', 'primary'], [3, '按钮', 'warning']]),
  visible: l([[0, '显示', 'success'], [1, '隐藏', 'info']]),
  regionLevel: l([[1, '省', 'primary'], [2, '市', 'success'], [3, '区/县', 'info']]),
  hot: l([[0, '否', 'info'], [1, '是', 'warning']]),
  memberRole: l([[1, '企业管理员', 'primary'], [2, 'HR', 'success'], [3, '面试官', 'info']]),
  contactStatus: l([[1, '待同意', 'warning'], [2, '同意', 'success'], [3, '拒绝', 'danger'], [4, '过期', 'info']]),
  msgType: l([[1, '文本', 'primary'], [2, '图片', 'success'], [3, '附件', 'info'], [4, '职位卡片', 'warning'], [5, '系统消息', 'info']]),
  senderRole: l([[1, '求职者', 'primary'], [2, '招聘者', 'success']]),
  logStatus: l([[1, '成功', 'success'], [0, '失败', 'danger']]),
  resumeOpen: l([[1, '公开', 'success'], [0, '隐藏', 'info']])
}
