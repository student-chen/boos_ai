# 05 Web 端设计（Vue 3）

> 范围：**求职者门户（C 端 Web）** + **招聘者工作台（B 端 Web）**，同一工程 `boss-ai-web` 内按路由与布局隔离。  
> 关联：[01-需求](./01-需求规格说明书.md) ｜ [04-接口](./04-接口与通信协议设计.md) ｜ [07-管理后台设计](./07-管理后台设计.md)（后台为独立工程 `boss-ai-admin`）

---

## 1. 技术栈与工程化

| 类别 | 选型 |
|---|---|
| 框架 | Vue 3.4（`<script setup lang="ts">`）+ Vite 5 + TypeScript 5（strict） |
| 路由/状态 | Vue Router 4（history 模式）、Pinia 2（+ pinia-plugin-persistedstate 仅持久化 token/设置） |
| UI | Element Plus 2.5（按需自动导入，用于表单/对话框/日期/上传等；工作台组件与门户定制样式统一用 UnoCSS）；门户视觉走自定义设计 token（CSS Variables） |
| 样式 | UnoCSS（presetUno + presetAttributify + 快捷类）+ SCSS（主题变量、断点） |
| HTTP | Axios 1.6 封装（拦截器、刷新单飞、取消、错误码映射） |
| 实时通信 | 自研 `ImSocket`（WebSocket + 心跳 + 重连 + 消息队列，协议见文档 04 §8.2） |
| 图表 | ECharts 5（工作台数据看板） |
| 工具 | VueUse、dayjs、lodash-es、qrcode（微信扫码登录）、@vueuse/integrations、vuedraggable（简历条目排序，可选） |
| 质量 | ESLint + Prettier + Stylelint、Vitest + Vue Test Utils、Playwright（关键路径 E2E） |
| 包管理 | pnpm 8 workspace |

**设计原则**
- 门户面向 SEO/首屏：首页与职位详情做关键内容直出（SSR 一期不做，预留 Nuxt/预渲染；SEO 通过合理的语义化标签 + 动态 `title/meta` + 服务端 `sitemap` 缓解，二期可迁移 Nuxt3）；
- 工作台面向效率：表格/表单/详情三栏、快捷键、未读角标实时、长列表虚拟滚动；
- 响应式：门户适配 ≥1280 桌面 + ≥768 平板（移动端引导下载 App/跳 H5）；工作台最低 1366×768。

---

## 2. 工程目录结构

```
boss-ai-web
├─ package.json / pnpm-workspace.yaml / vite.config.ts / tsconfig.json
├─ packages/
│  └─ shared/                         # 可复用：API SDK、类型、工具、WS、通用组件
│     ├─ api/                         # auth.ts user.ts job.ts search.ts resume.ts application.ts im.ts notification.ts payment.ts file.ts meta.ts
│     ├─ types/                       # 与后端 DTO 对应的 TS 类型
│     ├─ utils/                       # request.ts(axios封装) token.ts format.ts(薪资/时间/脱敏) validators.ts
│     ├─ ws/ImSocket.ts
│     └─ components/                  # JobCard、CompanyLogo、SalaryText、EmptyState、ImageUploader、MapPicker…
└─ apps/web/
   ├─ index.html
   ├─ src/
   │  ├─ main.ts / App.vue
   │  ├─ router/                      # index.ts + routes/seeker.ts + routes/recruiter.ts + guard.ts
   │  ├─ layouts/                     # SeekerLayout.vue(顶栏+页脚) RecruiterLayout.vue(侧栏+顶栏+消息抽屉)
   │  ├─ stores/                      # user.ts chat.ts notification.ts search.ts recruiter.ts app.ts
   │  ├─ views/
   │  │  ├─ seeker/                   # 求职者门户页面
   │  │  ├─ recruiter/                # 招聘工作台页面
   │  │  └─ common/                   # Login、Register、404、403、Article、Help…
   │  ├─ components/                  # 业务组件（按域分目录）
   │  ├─ styles/                      # tokens.scss variables.scss reset.scss
   │  └─ assets/
   └─ .env.development / .env.production
```

**环境变量**

| 变量 | 开发 | 生产 |
|---|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8080` | `https://api.bossai.example.com` |
| `VITE_WS_URL` | `ws://localhost:9099/ws` | `wss://ws.bossai.example.com/ws` |
| `VITE_CDN_URL` | `http://localhost:9000/boss-public` | `https://cdn.bossai.example.com` |
| `VITE_AMAP_KEY` | 高德 JS API Key | 同 |

---

## 3. 路由设计

### 3.1 求职者门户（`SeekerLayout`，前缀 `/`）

| 路径 | name | 页面 | 登录 | 说明 |
|---|---|---|---|---|
| `/` | home | 首页（推荐流） | 否 | 顶部搜索框 + 职位分类入口 + Banner + 推荐职位无限滚动 |
| `/jobs` | job-search | 职位搜索列表 | 否 | 支持 query：`keyword/cityCode/categoryId/salaryMin/salaryMax/experienceCodes/degreeCodes/jobType/industryCodes/sort/pageNum` |
| `/jobs/:id` | job-detail | 职位详情 | 否 | 右侧吸底"立即沟通/立即投递/收藏"；相似职位 |
| `/companies/:id` | company-detail | 企业主页 | 否 | 公司信息、照片、在招职位、地图 |
| `/login`、`/register` | login/register | 登录/注册（Tab 切换） | 否 | 验证码/密码/微信扫码；登录后回跳 `redirect` |
| `/articles`、`/articles/:id` | article-list/article-detail | 职场资讯 | 否 | 分类筛选、正文渲染（清理 HTML） |
| `/help` | help | 帮助中心 | 否 | FAQ 手风琴 |
| `/me` | account | 个人中心布局 | 是 | 子路由见下（侧边菜单） |
| `/me/profile` | me-profile | 基本资料 + 求职状态 | 是 | 头像、昵称、性别、出生年、城市、求职状态、自我评价 |
| `/me/resume` | me-resume | 在线简历 | 是 | 左侧实时预览 + 右侧分区编辑（意向/教育/工作/项目/技能），自动保存草稿；顶部刷新/置顶/完整度 |
| `/me/attachments` | me-attachments | 附件简历 | 是 | 上传（拖拽）、解析状态、设默认、删除、预览（预签名） |
| `/me/applications` | me-applications | 求职进展 | 是 | 状态 Tab + 列表 + 详情抽屉（时间线、面试） |
| `/me/interviews` | me-interviews | 面试日程 | 是 | 列表/日历切换；接受/拒绝/改期弹窗 |
| `/me/favorites` | me-favorites | 我的收藏 | 是 | 分页列表 |
| `/me/history` | me-history | 浏览记录 | 是 | 时间分组 |
| `/me/messages` | me-messages | 消息（IM） | 是 | 左会话列表 + 右聊天窗口（路由可带 `?convId=` 深链） |
| `/me/notifications` | me-notifications | 通知中心 | 是 | 类型 Tab、全部已读、点击跳转 biz |
| `/me/vip` | me-vip | 会员中心 | 是 | 权益对比、套餐卡片、下单支付（Mock/微信/支付宝） |
| `/me/orders` | me-orders | 我的订单 | 是 | 订单列表与状态 |
| `/me/settings` | me-settings | 设置与隐私 | 是 | 隐私（简历可见性/屏蔽企业/隐藏在线）、通知开关、账号安全（改密/实名/注销） |
| `/me/feedback` | me-feedback | 意见反馈 | 是 | 文本+图片 |
| `/403`、`/404`、`/:pathMatch(.*)*` | error | 异常页 | 否 | — |

### 3.2 招聘者工作台（`RecruiterLayout`，前缀 `/recruiter`，`meta.requiresRecruiter=true`）

| 路径 | name | 页面 | 说明 |
|---|---|---|---|
| `/recruiter/onboarding` | recruiter-onboarding | 企业入驻/认证 | 未加入企业或未认证时引导（3 步：企业信息→营业执照/资质→提交待审）；已认证也可进入查看状态 |
| `/recruiter` | rc-dashboard | 工作台首页 | 指标卡（在线职位/待审职位/今日新候选人/今日沟通）、待办、趋势图、额度（直豆/卡券/会员） |
| `/recruiter/jobs` | rc-jobs | 职位管理 | Tab：全部/招聘中/待审核/已下线/已关闭/已过期/草稿/驳回；行内操作：刷新/置顶/加急/下线/上线/关闭/复制/删除 |
| `/recruiter/jobs/new`、`/recruiter/jobs/:id/edit` | rc-job-edit | 职位发布/编辑 | 分步表单（基本信息→薪资地点→职位描述→福利确认）；草稿自动保存；提交审核 |
| `/recruiter/jobs/:id` | rc-job-detail | 职位详情与数据 | 求职者视角预览 + 审核记录 + 数据漏斗 |
| `/recruiter/talent` | rc-talent | 人才搜索 | 顶部搜索 + 左侧筛选（含会员高级筛选）+ 简历卡片列表 + 分页；查看完整简历弹窗（确认扣直豆） |
| `/recruiter/talent/recommend` | rc-talent-recommend | 推荐候选人 | 按职位推荐（选择职位下拉），理由标签，不感兴趣反馈 |
| `/recruiter/candidates` | rc-candidates | 候选人看板 | 状态列看板/列表切换；卡片：头像、微简历、匹配度、状态、最后沟通；拖拽或菜单变更状态（合法流转） |
| `/recruiter/candidates/favorites` | rc-favorites | 收藏候选人 | 备注/标签编辑 |
| `/recruiter/messages` | rc-messages | 沟通（IM） | 同 IM 组件（招聘者视角），深链 `?convId=` |
| `/recruiter/interviews` | rc-interviews | 面试管理 | 列表/日历视图；新建邀请、改期、取消、完成、填写反馈 |
| `/recruiter/company` | rc-company | 企业主页管理 | 基本资料、Logo/照片上传、福利标签、地址地图、预览企业主页、变更重审提示 |
| `/recruiter/team` | rc-team | 团队成员 | 成员列表、邀请（手机号+角色）、改角色、移除、转让管理员 |
| `/recruiter/assets` | rc-assets | 套餐与资产 | 当前会员、直豆/卡券余额、流水；套餐购买（跳支付） |
| `/recruiter/orders` | rc-orders | 订单记录 | 订单列表、支付（待支付继续支付） |
| `/recruiter/notifications` | rc-notifications | 消息通知 | 通知中心 |
| `/recruiter/analytics` | rc-analytics | 数据看板 | 职位漏斗、7/30 日趋势、团队排行（P1） |
| `/recruiter/settings` | rc-settings | 账号与偏好 | 招聘者资料（姓名/头衔/工作邮箱）、密码、通知 |

**路由守卫逻辑**（`router/guard.ts`）：
1. 设置 `document.title = meta.title + ' - BossAI'`；
2. `meta.requiresAuth` 且无 token → `/login?redirect=fullPath`；
3. `/recruiter/**`：用户无 `RECRUITER` 身份 → 引导 `/recruiter/onboarding`；有身份但企业未认证 → 仅允许 `/recruiter/onboarding`、`/recruiter/settings`、通知，其余重定向 onboarding 并提示"完成企业认证后可用"；
4. 已登录访问 `/login` → 跳 `redirect || '/'`；
5. 首次加载 `userStore.fetchMe()`（失败清 token）。

---

## 4. 布局与核心组件

### 4.1 SeekerLayout
- 顶栏（sticky）：Logo、城市切换、主导航（首页/职位/公司/资讯）、搜索框（小尺寸，回车跳 `/jobs`）、消息图标（未读角标，WS 实时）、用户头像下拉（个人中心/招聘者工作台入口/退出）；
- 主内容区 `max-width: 1200px`；
- 页脚：关于/帮助/协议/隐私/联系/备案号。

### 4.2 RecruiterLayout
- 左侧 220px 深色侧栏：工作台、职位管理、人才搜索、推荐候选人、候选人、沟通（未读角标）、面试管理、企业主页、团队、套餐资产、数据、消息；
- 顶栏：当前企业名+认证徽标、余额直豆、会员到期提示、消息铃铛（通知中心）、用户菜单；
- 内容区灰色背景 + 白色卡片；面包屑。

### 4.3 复用业务组件（`components/`）

| 组件 | 说明 |
|---|---|
| `JobCard.vue` | 职位卡片：标题/薪资（`SalaryText` 格式化 `20-35K·15薪`）/标签（置顶、急聘）/公司行/招聘者行（在线绿点）/福利标签；`variant: list|detail|compact`；hover 高亮；点击跳详情 |
| `FilterPanel.vue` | 搜索筛选（城市区县级联、职位分类多选、薪资区间、经验/学历、行业/规模/阶段、福利、排序）→ 同步 URL query（可分享/刷新保留） |
| `JobSearchBar.vue` | 城市选择 + 关键词输入（`/suggest` 防抖 300ms 联想）+ 搜索历史/热搜下拉 |
| `CompanyCard.vue` / `CompanyHeader.vue` | 企业卡片与主页头部（Logo、名称、规模/行业/融资、认证标识） |
| `RecruiterCard.vue` | 招聘者名片（头像、姓名、头衔、在线状态、活跃文案） |
| `ApplyDialog.vue` | 投递确认：选择简历/默认在线简历 + 附言（≤200 字） |
| `ContactExchangeDialog.vue` | 交换联系方式：填写手机号/微信号（授权勾选说明）+ 状态视图（待同意/已同意/已拒绝/已过期） |
| `ChatWindow.vue` | IM 核心：顶部对方信息+职位卡片入口；消息列表（气泡、时间分隔、系统消息、卡片消息组件：职位/面试/联系方式/附件简历）；输入区（表情、图片、附件简历选择、快捷回复、也可在招聘者侧选择"发送职位卡片/面试邀请"）；滚动到最新；加载历史；已读回执；重发失败消息 |
| `ConversationList.vue` | 会话列表项：头像+在线点、名称、职位名/公司、最后消息预览、时间、未读红点（99+）、置顶 |
| `ResumeEditor`（分区子组件） | 意向/教育/工作/项目/技能子表单，支持新增、编辑、删除、上移下移；保存即调接口并刷新完整度 |
| `ResumePreview.vue` | 简历预览（求职者侧/A 端查看侧共用样式，支持脱敏模式） |
| `ResumeViewerDialog.vue` | 招聘者查看在线简历（先展示微简历，点击"查看完整简历"提示消耗 1 直豆，确认后加载完整数据并标记已查看） |
| `ImageUploader.vue` | 通用图片上传（裁剪可选、压缩、上传进度、`bizType` 参数、返回 fileId/objectKey/url） |
| `MapView.vue` / `MapPicker.vue` | 高德地图展示职位/企业位置（只读）；企业/职位地址选择器（搜索地点 + 回填 lng/lat） |
| `PayDialog.vue` | 确认订单 → 展示支付方式（微信/支付宝/Mock）→ 跳转/二维码 → 轮询结果 → 成功回调 |
| `ProTable`（工作台简化版） | 查询表单 + 表格 + 分页 组合（仅工作台用，轻量封装，不引入重型框架） |
| `EmptyState.vue` / `PageLoading.vue` | 空状态与骨架屏 |

---

## 5. 状态管理（Pinia）

| Store | state（要点） | actions |
|---|---|---|
| `useUserStore` | `token{accessToken, refreshToken, expiresAt}`, `user{id, nickname, avatar, phone, roles, realNameStatus, hasRecruiterIdentity}`, `profile`, `recruiter{id, companyId, memberRole, verifyStatus, company}`, `membership`, `assetsSummary` | `loginBySms/loginByPassword/loginByWechat`, `refreshMe`, `logout`, `updateProfile`, `switchRole`, `ensureResumeInit` |
| `useChatStore` | `conversations[]`, `activeConvId`, `messagesMap: Record<convId, Message[]>`, `unreadTotal`, `peerReadSeqMap`, `socketStatus` | `initSocket()`, `loadConversations()`, `openConversation(convId)`（拉详情+历史+标记已读）, `sendMessage(payload)`（乐观插入 pending → ACK 更新）, `resend(clientMsgId)`, `onPush(msg)`, `onReadPush`, `markRead(seq)`, `closeSocket()` |
| `useNotificationStore` | `unreadCount`, `byType`, `list` | `fetchUnread()`, `fetchList()`, `markRead(ids/all)` |
| `useSearchStore` | `history[]`, `hotWords[]`, `filters`, `aggregations` | `search()`, `updateFilters()`（写 URL） |
| `useRecruiterStore` | `quota{onlineCount, onlineLimit, ...}`, `jobStats`, `company`, `members` | `fetchQuota()`, `fetchCompany()` 等（按需） |
| `useAppStore` | `dictionaries`（字典缓存，启动/按需加载）, `regionsCache`, `config` | `loadDict(type)`, `loadRegion(parent)` |

**持久化**：仅 `token` 与少量 UI 偏好（如聊天草稿、搜索历史本地副本）写入 localStorage；其余每次进入拉取，保证多端一致（如在 App 修改简历后 Web 刷新可见）。

---

## 6. 核心实现要点

### 6.1 Axios 封装（`packages/shared/utils/request.ts`）
- 请求拦截：注入 `Authorization`、`X-Client: web`、`X-Request-Id`（uuid）；GET 取消重复请求（同 key 保留最后一个）；`paramsSerializer` 处理数组逗号拼接；
- 响应拦截：
  - `code === 0` 返回 `data`；
  - `10401 / HTTP 401`：进入**单飞刷新**（共享同一个 refresh Promise；刷新成功重放原请求队列；失败清 token 跳登录并保留 `redirect`）；后台接口 401 不刷新直接跳登录；
  - 业务错误码：`message` 用 ElMessage 提示（静默白名单除外，如 24001/22006 由组件自行处理）；`10429` 提示限流；`10501` 提示"服务繁忙"；
  - 网络错误/超时（15s）统一提示并上报 `X-Trace-Id` 便于排查；
  - 大整数 ID 保持 string（不转 number）。

### 6.2 `ImSocket`（`packages/shared/ws/ImSocket.ts`）
- 构造函数 `new ImSocket({url, getToken, onFrame, onStatus})`；
- `connect()`：`ws(s)://…/ws?token=…&client=web&deviceId=…`（Web 端 deviceId 存 sessionStorage）；
- 心跳：每 30s 发 `PING`；超过 90s 未收到任何帧则判定断开；
- 重连：指数退避 1s/2s/4s/8s… 最大 30s，带随机抖动；`KICK` 帧：`login_other_device` 提示不重连，`token_expired` 刷新 token 后重连，`banned` 跳登录；
- 发送：`send(cmd, data)` 返回 Promise（按 `requestId` 匹配 `MSG_ACK`/`ERROR`，10s 超时 reject）；
- 重连成功后触发 `CONV_SYNC`：`chatStore` 重新拉会话列表并对活跃会话用 `afterSeq=本地最大 seq` 拉增量；
- 全局单例，登录后连接、退出断开；页面关闭 `beforeunload` 断开。

### 6.3 页面关键交互

**职位搜索页 `/jobs`**
- 筛选条件全部映射到 URL query（`router.replace`），刷新/分享可还原；筛选变更调 `/api/search/v1/jobs` 并重置 `pageNum=1`；
- 无限滚动（列表底部 sentinel + IntersectionObserver）或"加载更多"按钮（兼容性好，默认按钮 + 滚底自动）；防并发与重复；
- 聚合项（城市/薪资/经验）来自响应 `aggregations` 做筛选栏计数；
- 搜索联想防抖 300ms + 竞态丢弃（记录最新 requestId）；空结果展示热词与推荐职位；
- 埋点：曝光（卡片进入视口 ≥1s 批量上报）、点击、收藏、沟通、投递 → `POST /api/search/v1/behaviors`（5s/批或 20 条/批，`navigator.sendBeacon` 离页发送）。

**职位详情 `/jobs/:id`**
- 加载 `/api/job/v1/jobs/{id}`；未登录点击"立即沟通"：允许先弹出轻量登录框（登录后自动继续动作）；
- 点击"立即沟通"：`POST /api/im/v1/conversations` → 成功跳转 `/me/messages?convId=…` 或 `/recruiter/messages?convId=…`；若已存在会话直接进入；
- "立即投递"：`ApplyDialog` → `POST /api/application/v1/applications` → 成功 toast + 按钮态变更；
- 职位已下线/关闭：按钮置灰并展示相似职位。

**聊天页面（`ChatWindow` + `useChatStore`）**
- 进入会话：加载 `/conversations/{id}` 与 `/messages?limit=20`；置已读（`/read` + 本地清未读）；
- 发送文本：本地生成 `clientMsgId`（uuid）→ 乐观插入 `sending` 气泡 → WS `MSG_SEND` → `MSG_ACK` 更新为 `sent`（含 `msgId/seq/createdAt`）→ 超时/错误标红并可重发（重发复用同一 `clientMsgId` 幂等）；WS 不可用时降级 `POST /conversations/{id}/messages` 并提示"实时连接中断，重连中"；
- 接收：`MSG_PUSH` 若为当前会话且页面可见 → 回 `MSG_READ`；否则更新会话未读与全局角标；
- 上拉加载历史（`beforeSeq`）；新消息时若用户未在底部显示"有新消息"浮标；
- 卡片消息渲染：职位卡片（点击跳详情）、面试邀请卡片（招聘者/求职者各自操作按钮）、联系方式卡片（已同意显示号码+复制，点击拨号 Web 用 `tel:`）、附件简历卡片（点击申请预签名 URL 查看/下载）；
- 图片消息点击放大预览（el-image-viewer）；
- 敏感词拦截：收到 `ERROR`（25003）时在输入框上方提示并保留输入内容；
- 输入框支持 Enter 发送、Shift+Enter 换行、粘贴图片上传、发送中禁用；
- 联系方式交换入口在聊天头部/输入区上方：发起弹窗（填写手机/微信）→ 等待对方 → 收到 `CONTACT_EXCHANGE` 卡片或 `MSG_PUSH` 通知 → 点击卡片"同意/拒绝"弹窗（同意时可填自己的联系方式）→ 双方卡片更新为已交换。

**在线简历编辑**
- 分区折叠面板 + 右侧实时预览（`ResumePreview` 接收草稿数据）；
- 每个分区保存调对应接口，成功后刷新聚合（或局部更新完整度接口 `GET /me/resume` 的轻量字段）；
- 时间选择用 `el-date-picker type="month"`，输出 `yyyy-MM`；"至今"勾选置 `end_ym=null, is_current=1`；
- 头像/姓名等基础信息走 `PUT /api/user/v1/me` 与 `/me/profile`；
- 附件简历：`ImageUploader` 的文档版本（`POST /api/file/v1/upload` bizType=`resume_attachment` → `POST /api/resume/v1/me/resume/attachments`）；解析中显示转圈，失败可重试。

**职位发布/编辑（分步表单）**
- Step1 基本信息（标题、分类级联、招聘人数、职位类型、经验/学历）；Step2 薪资与地点（薪资区间 min<max、校验 1k–999k；城市/区县/商圈、详细地址、地图选点回填经纬度）；Step3 职位描述（textarea 富文本简版，字数上限 5000，实时敏感词前端提示 + 后端校验）；Step4 福利与确认（从 `welfare` 字典选择，最多 10 个）；最后"保存草稿"或"提交审核"；
- 草稿本地缓存 + 服务端草稿双保险；驳回职位顶部展示驳回原因。

**支付（`PayDialog`）**
- 选择商品 → 打开弹窗展示订单摘要 → 选择渠道（Web：支付宝/微信扫码，联调 Mock）→ `POST /orders`（`Idempotency-Key`）→ 展示二维码/跳转链接 → 每 2s 轮询 `pay-result`（最多 2 分钟）；Mock 渠道直接打开 `mockPayUrl` 新窗口/内嵌 iframe 或跳转收银台页 `/pay/mock?orderNo=`（页面内"模拟支付成功/失败"按钮）→ 回调完成 → 前端轮询到 `PAID` → 成功页刷新 `userStore` 权益。

### 6.4 安全与合规（前端）
- Token 存储 localStorage（XSS 防护：后端内容 HTML 清洗 + 前端 v-html 仅用于可信文章且经 DOMPurify 处理）；后台/工作台关键操作（投递等）不额外确认；
- 手机号/微信等明文仅本人可见场景展示，其余一律脱敏展示后端返回值；
- 上传校验类型/大小；图片预览使用后端预签名 URL，不拼接永久地址；
- 隐私政策/用户协议在登录注册页底部链接，注册必须勾选；敏感信息页面禁止被搜索引擎索引的 `meta robots`（个人中心）；
- 埋点与行为数据仅上报匿名化 ID/用户 ID，不采集敏感信息。

### 6.5 性能与体验
- 路由懒加载 + 组件异步（聊天页、简历页独立 chunk）；Element Plus 按需；图片懒加载 + 缩略图（后缀 OSS 处理或 CDN 参数）；
- 列表使用 `v-memo`/虚拟滚动（长会话、长消息列表、人才搜索）；搜索输入防抖；骨架屏；
- 缓存：字典/地区/热门词 sessionStorage + Pinia；职位详情页返回时保留列表滚动位置（`keep-alive` + scrollBehavior）；
- Web 推送：页面在前台时由 WS `MSG_PUSH`/轮询通知未读；不使用 Service Worker 推送（Web 仅站内角标 + 登录后轮询 `unread-count` 兜底 30s）。

---

## 7. 联调与交付检查单

- [ ] 接口 SDK 与 Knife4j/OpenAPI 对齐（字段、错误码、分页结构），无 mock 残留；
- [ ] 登录全流程（验证码/密码/微信扫码 Mock）与 401 刷新单飞验证；
- [ ] 搜索筛选 URL 同步、分页、空态、聚合计数与后端一致；
- [ ] 直聊：Web↔App 双向实时、离线补齐、已读、撤回、图片、卡片、敏感词、拉黑、交换联系方式；
- [ ] 简历编辑器全字段增删改、完整度、刷新/置顶、附件上传预览；
- [ ] 招聘者：认证引导、职位发布审核流、刷新/道具、候选人状态流转、面试全流程、人才搜索扣豆确认；
- [ ] 支付 Mock 全链路与权益生效（职位额度、沟通上限、简历置顶）；
- [ ] 响应式与主流浏览器（Chrome/Edge/Firefox/Safari）冒烟；Lighthouse 首页性能 ≥ 80；
- [ ] 错误监控（Sentry 或自建）与埋点上报验证；无控制台报错。
