# 06 App 端设计（uni-app，Vue 3）

> 一个 App 同时承载 **求职者模式** 与 **招聘者模式**（登录后按身份自动切换 TabBar/首页；具备招聘者身份的用户可在"我的"中切换）。  
> 关联：[01-需求](./01-需求规格说明书.md) ｜ [04-接口](./04-接口与通信协议设计.md) ｜ [05-Web端设计](./05-Web端设计.md)

---

## 1. 技术选型与工程结构

| 类别 | 选型 |
|---|---|
| 框架 | uni-app（Vue 3 + Vite + TypeScript），HBuilderX 3.99+ 或 CLI（`@dcloudio/uni-app` vite 模板） |
| 状态 | Pinia（`pinia-plugin-persistedstate` 适配 uni storage，持久化 token/设置） |
| UI | uview-plus 3.x（主题变量覆盖）+ 自研业务组件；图标 iconfont |
| 样式 | SCSS + `rpx`（设计稿 750）；主题色 `#12ADA9`（BossAI 青绿）与辅助色定义在 `uni.scss` |
| 网络 | `uni.request` 封装（同 Web 的接口契约与错误码）；`uni.uploadFile`；`uni.connectSocket`（全局单例 SocketTask） |
| 地图/定位 | 高德地图（App 端 `uni.getLocation({type:'gcj02'})` + `<map>` 组件；H5 走 JS API；需在 manifest 配置 SDK Key） |
| 推送 | uniPush 2.0（个推；`getPushClientId` 取 cid → `POST /api/notification/v1/devices/register`；离线/厂商通道在 UniPush 后台配置） |
| 登录 | 短信验证码（主）、密码、微信 App 授权（`uni.login provider=weixin`）、一键登录（P2，uni-account / 运营商号码认证） |
| 打包 | HBuilderX 云打包（推荐）或离线打包（Android Studio/Xcode）；iOS 需自有 Apple 开发者账号 |
| 目标平台 | Android 8.0+、iOS 14+（同时兼容 H5 以便分享落地页与快速联调） |

**工程结构**

```
boss-ai-app
├─ package.json / vite.config.ts / tsconfig.json / index.html
├─ src/
│  ├─ main.ts / App.vue                 # App.vue: 启动恢复登录态、初始化推送/版本检查/IM 重连/网络监听
│  ├─ pages.json / manifest.json / uni.scss / androidPrivacy.json
│  ├─ static/                           # 图标、占位图、tabbar 图标（自定义 tabbar 时）
│  ├─ api/                              # 按域封装（复用 shared 思路，uni.request 由 request.ts 适配）
│  ├─ stores/                           # user.ts chat.ts notification.ts search.ts recruiter.ts dict.ts
│  ├─ utils/                            # request.ts storage.ts ws.ts upload.ts format.ts permission.ts push.ts version.ts
│  ├─ components/                       # custom-tabbar/ job-card/ company-card/ resume-card/ chat-bubble/ empty/ skeleton-loading/ filter-drawer/ ...
│  ├─ pages/                            # 主包：tab 级页面
│  │  ├─ index/index.vue                # 首页（推荐+搜索）
│  │  ├─ message/index.vue              # 消息（会话列表）
│  │  ├─ mine/index.vue                 # 我的（求职者）/ 招聘者"我的"
│  │  ├─ workbench/index.vue            # 招聘者工作台（tab 占位，求职者隐藏）
│  │  └─ candidates/index.vue           # 招聘者候选人（tab 占位，求职者隐藏）
│  ├─ subpackages/
│  │  ├─ pkg-account/                   # 登录注册、验证码、绑定、实名、注销、设置、关于
│  │  ├─ pkg-job/                       # 搜索、筛选、职位详情、企业主页、地图找工作、文章、帮助
│  │  ├─ pkg-resume/                    # 在线简历（分区页）、求职意向、附件简历、简历预览
│  │  ├─ pkg-progress/                  # 求职进展、投递记录、面试日程与详情
│  │  ├─ pkg-im/                        # 聊天页（含图片预览）、联系方式交换、举报、快捷回复
│  │  ├─ pkg-vip/                       # 会员中心、订单、支付
│  │  └─ pkg-recruiter/                 # 招聘者：企业认证、职位管理/编辑、人才搜索/推荐/简历查看、候选人详情、面试管理、企业主页、团队、资产、数据
│  └─ libs/                             # 原生插件桥接（一键登录/微信/支付 条件编译）
```

**分包与预下载**：主包只保留 5 个 Tab 页与公共组件；业务页面按域分包，`pages.json` 中配置 `preloadRule`（首页进入后预载 pkg-job、pkg-im）。单包体积控制：主包 < 2MB，总 < 20MB（不含原生 SDK）。

---

## 2. 双身份模式

### 2.1 TabBar 设计（静态 5 页 + 自定义 tabbar 组件）

`pages.json` 的 `tabBar` 声明 5 个 tab 页并设置 `custom: true`（各 Tab 页 `onShow` 调 `uni.hideTabBar()`），由 `components/custom-tabbar` 按身份渲染可见项：

| 身份 | Tab 项（顺序） |
|---|---|
| 求职者（默认） | 首页（`pages/index/index`）、消息（`pages/message/index`）、我的（`pages/mine/index`） |
| 招聘者（`hasRecruiterIdentity && company`） | 工作台（`pages/workbench/index`）、候选人（`pages/candidates/index`）、消息、我的 |

- "我的"页在招聘者身份下展示招聘者信息与招聘者功能入口（企业、职位、套餐、团队、数据），并保留"切换为求职者模式"；
- 身份切换（`userStore.mode = 'seeker' | 'recruiter'`）：持久化到 storage；切换后 `uni.reLaunch` 到对应首页；招聘者未认证时"工作台"显示认证引导卡片（大部分写操作按钮置灰并引导认证）；
- 消息/聊天页两种身份共用同一组件，通过 `role` 参数区分视角（`user`/`recruiter`）。

### 2.2 页面访问控制

- 登录态检查：`utils/permission.ts` 提供 `ensureLogin()`、`ensureRecruiter()`、`ensureCompanyVerified()`，在需要登录的页面 `onLoad/onShow` 调用，未满足则 `uni.navigateTo('/subpackages/pkg-account/pages/login/index?redirect=…')`；
- 页面栈深度控制（`getCurrentPages().length`），深链进入时用 `reLaunch` 兜底返回首页；
- 登录后回跳：`redirect` 经 `encodeURIComponent` 传参，登录成功后 `redirectTo/reLaunch` 到目标页；若目标是 tab 页用 `switchTab`。

---

## 3. 页面清单与功能

### 3.1 主包（Tab 级）

| 页面 | 功能要点 | 关键接口 |
|---|---|---|
| 首页 `pages/index` | 顶部：城市选择（定位默认）+ 搜索框（点击进搜索页）；消息未读红点在 tab；Banner（`public/banners?position=app_home`）；快捷分类宫格（职位分类一级）；推荐职位信息流（无限滚动）；下拉刷新；未登录可浏览 | `search/recommend/jobs`、`search/behaviors`（曝光/点击）、`job/jobs/{id}` |
| 消息 `pages/message` | 会话列表（下拉刷新、实时置顶）；未读角标；点击进聊天页（`pkg-im/chat?convId=`）；空态引导去沟通 | `im/conversations`、WS |
| 我的 `pages/mine` | 用户信息卡片（头像、昵称、求职状态，点击编辑资料）；求职者入口：在线简历、附件简历、求职进展、面试日程、收藏、浏览记录、会员中心、意见反馈、设置、切换招聘者模式；招聘者模式：企业信息、职位管理、团队、资产与套餐、数据、切换求职者模式；未登录展示登录按钮 | `user/me`、`user/me/profile`、`search/me/history` 等 |
| 工作台 `pages/workbench` | 顶部企业名+认证状态；今日数据卡（在线职位、待处理候选人、面试、直豆余额）；快捷入口（发布职位、人才搜索、推荐候选人、面试）；趋势图（简化）；认证引导 | `recruiter/me`、`recruiter/jobs/stats/overview`、`recruiter/applications/stats`、`payment/me/assets` |
| 候选人 `pages/candidates` | 状态 Tab/看板（全部/新投递/沟通中/面试中/已录用/不合适）；候选人卡片（微简历、匹配分、最后状态）；点击进详情；下拉刷新 | `recruiter/applications`、`recruiter/applications/stats` |

### 3.2 pkg-account

| 页面 | 功能要点 |
|---|---|
| `account/login/index` | 手机号验证码登录（自动识别未注册 → 走注册并选择身份：我要找工作/我要招人）；切换密码登录；微信登录（`#ifdef APP-PLUS`）；协议勾选；演示环境验证码自动填充提示（mockCode） |
| `account/register/extra` | 注册后引导：昵称、求职状态（求职者）/ 创建或加入企业（招聘者） |
| `account/realname/index` | 实名认证（姓名 + 身份证号） |
| `account/settings/index` | 隐私设置：简历可见性、隐藏在线状态、屏蔽企业；通知开关（沟通/面试/审核/运营）；黑名单管理 |
| `account/security/index` | 修改密码、注销账号（7 天冷静期提示与撤销） |
| `account/about/index`、`account/agreement`、`account/privacy` | 关于、用户协议、隐私政策 |
| `account/feedback/index` | 意见反馈（文本 + 最多 6 张图 + 联系方式） |

### 3.3 pkg-job

| 页面 | 功能要点 |
|---|---|
| `job/search/index` | 搜索输入（联想 `/suggest`、历史、热搜）；结果列表（综合/最新/薪资/距离排序，筛选抽屉 `filter-drawer`：城市、分类、薪资、经验、学历、福利、职位类型）；下拉刷新/触底加载；无结果推荐；埋点 |
| `job/detail/index` | 职位详情（JD、福利、地址地图卡片可拨号/导航、公司卡片、招聘者卡片、相似职位、举报）；吸底操作栏：收藏、立即沟通（主按钮）、立即投递；已操作态 |
| `job/company/index` | 企业主页：简介、照片预览、福利、工商信息、地址、在招职位分页 |
| `job/map/index` | 地图找工作：`<map>` 打点（当前视野内职位/按城市拉取聚合 + 列表联动），点击气泡进详情；"附近"需授权定位 |
| `job/article/list`、`job/article/detail` | 职场资讯与文章详情（rich-text 渲染清洗后的 HTML） |
| `job/help/index` | 帮助中心 FAQ |
| `job/report/index` | 举报表单（目标类型、原因、描述、图片证据） |

### 3.4 pkg-resume

| 页面 | 功能要点 |
|---|---|
| `resume/index/index` | 简历总览：完整度环、各分区完成状态、"预览简历"；入口进入各分区编辑 |
| `resume/basic/index` | 基本信息（头像上传、姓名、性别、出生年、所在城市、工作年限、最高学历、求职状态、个人优势） |
| `resume/intention/index` | 求职意向列表（最多 3 条，默认意向标记），新增/编辑弹窗页 |
| `resume/education/index`、`resume/education/edit` | 教育经历列表与编辑（学校、专业、学历、起止年月、描述） |
| `resume/work/index`、`resume/work/edit` | 工作/实习经历列表与编辑（公司、职位、部门、起止年月、至今、描述） |
| `resume/project/index`、`resume/project/edit` | 项目经历列表与编辑 |
| `resume/skill/index` | 技能标签（选择推荐 + 自定义，最多 20，可拖拽/长按删除） |
| `resume/attachment/index` | 附件简历列表（上传 `uni.chooseMessageFile`/原生文件选择，上传中进度、解析状态、设默认、删除、预览：下载后 `uni.openDocument`） |
| `resume/preview/index` | 简历预览（求职者视角） |
| `resume/refresh/index` 或操作入口 | 刷新简历（每日 1 次免费）、简历置顶（VIP） |

### 3.5 pkg-progress

| 页面 | 功能要点 |
|---|---|
| `progress/applications/index` | 我的求职进展：状态 Tab（全部/已投递/已查看/沟通中/面试中/已录用/不合适），卡片点击进详情；下拉刷新 |
| `progress/application-detail/index` | 进展详情：职位卡片、状态时间线、关联面试、可撤回（24h 内未查看） |
| `progress/interviews/index` | 面试日程列表（即将开始/已结束），接受/拒绝/改期操作 |
| `progress/interview-detail/index` | 面试详情：时间、方式、地址（一键打开地图导航）、会议链接（复制）、联系人；接受/拒绝/申请改期；已取消/完成状态展示 |
| `progress/favorites/index`、`progress/history/index` | 收藏职位、浏览记录 |

### 3.6 pkg-im

| 页面 | 功能要点 |
|---|---|
| `im/chat/index` | 聊天窗口：顶部对方信息+在线状态（点击看职位/企业）；消息列表（历史加载、新消息滚动、时间分隔、系统消息、卡片消息）；底部输入栏（语音? 不做，文本/表情/图片/附件简历/快捷回复）；"交换联系方式"入口与卡片交互；发送失败重发；拉黑/举报入口；敏感词错误提示；页面可见时标记已读 |
| `im/contact-exchange/index`（或弹窗组件） | 发起/响应联系方式交换（填写手机/微信、同意时填自己的联系方式） |
| `im/report/index` | 举报消息/用户（复用 `job/report`） |

**消息卡片交互**：职位卡片 → 跳职位详情；面试邀请卡片 → 跳面试详情；附件简历卡片 → 下载预览（`uni.downloadFile` + `uni.openDocument`，带权限校验）；联系方式卡片 → 已同意展示号码并可一键拨号（`uni.makePhoneCall`）/复制微信号；系统消息只读。

### 3.7 pkg-vip

| 页面 | 功能要点 |
|---|---|
| `vip/index/index` | 会员中心：当前身份（求职者/招聘者）权益展示、套餐卡片（月/季/年）、立即购买；直豆充值包/道具（招聘者） |
| `vip/pay/index` | 确认订单与支付方式（App 端：微信支付/支付宝 App 支付；iOS 虚拟商品按审核要求走 Apple IAP（P2）；联调 Mock）；调用 `uni.requestPayment` → 轮询 `pay-result` → 成功页 |
| `vip/orders/index` | 我的订单列表（继续支付/详情） |

### 3.8 pkg-recruiter（招聘者）

| 页面 | 功能要点 |
|---|---|
| `recruiter/onboarding/index` | 企业入驻/认证：创建企业信息表单（行业/规模/融资/城市/地址地图/简介/福利/照片）→ 营业执照上传（拍照/相册）→ 提交审核 → 状态页（待审核/驳回原因/重新提交） |
| `recruiter/jobs/index` | 职位列表（状态 Tab：招聘中/待审核/已下线/已关闭/过期/草稿/驳回）；卡片操作：刷新、置顶（用卡）、加急（用卡）、下线/上线/关闭/复制/删除 |
| `recruiter/job-edit/index` | 职位编辑/发布（分步或长表单）：标题、分类选择器、薪资区间、地点（城市/区县 + 地图选点）、经验/学历/类型/人数、描述（多行）、福利多选；保存草稿/提交审核 |
| `recruiter/job-detail/index` | 职位数据（浏览/沟通/投递/收藏）、审核记录、预览 |
| `recruiter/talent/index` | 人才搜索（搜索框 + 筛选面板，会员高级筛选标签）；简历卡片列表；点击打开简历查看页 |
| `recruiter/talent-recommend/index` | 推荐候选人（选择职位）、匹配理由、不感兴趣 |
| `recruiter/resume-view/index` | 简历查看页：微简历免费展示 + "查看完整简历（1直豆，7天内已看过免费）"确认弹窗 → 加载完整简历；附件简历查看/下载（下载券提示）；收藏、立即沟通、发面试邀请按钮 |
| `recruiter/candidate-detail/index` | 候选人详情：求职进展时间线、状态操作（标记不合适/录用/关闭）、面试记录、快捷进入聊天 |
| `recruiter/interview/index`、`recruiter/interview-edit/index` | 面试列表/日历；发起与编辑面试（轮次、方式、时间、地点选点/会议链接、联系人、面试官）、取消、完成、填写反馈 |
| `recruiter/candidates`（主包 tab） | 候选人看板/列表与筛选 |
| `recruiter/company/index` | 企业主页维护与预览 |
| `recruiter/team/index` | 成员列表、邀请（手机号+角色）、改角色、移除 |
| `recruiter/assets/index` | 会员、直豆/卡券余额、流水；购买入口 |
| `recruiter/analytics/index` | 数据概览（职位漏斗、趋势，简化图表） |
| `recruiter/messages`（复用主包消息/聊天） | 招聘者视角会话 |

---

## 4. 核心实现要点

### 4.1 请求封装（`utils/request.ts`）
- 基于 `uni.request` Promise 封装：`request<T>({url, method, data, auth=true, silent=false})`；
- 请求头：`Authorization`、`X-Client: app`、`X-App-Version`、`X-Device-Id`（`uni.getSystemInfoSync().deviceId` 或自生成并 storage 持久化）、`X-Request-Id`；
- 401/10401：单飞 refresh → 重放（最多一次）；失败跳登录；业务错误码统一 `uni.showToast`（`silent` 除外）；网络异常提示"网络不稳定"；
- 上传：`upload(filePath, bizType)` → `uni.uploadFile`（附带 Authorization、X-Client），返回 `fileId/objectKey/url/size`；图片先用 `uni.compressImage` 压缩（聊天图片 quality 80，maxWidth 1600）；上传进度回调；
- 超时 15s；GET 参数序列化（数组 join）；开发环境 `VITE_API_BASE_URL=http://10.0.2.2:8080`（模拟器）/局域网 IP（真机）。

### 4.2 IM 客户端（`utils/ws.ts` + `stores/chat.ts`）
- `uni.connectSocket({url, header:{...}})`（或 token 在 query），全局唯一 `SocketTask`，封装为事件驱动类（`onOpen/onMessage/onClose/onError`）；
- 生命周期：登录后连接；`App.vue` 监听 `onShow/onHide`（应用前后台切换：回前台补齐增量消息并刷新未读）；网络变化 `uni.onNetworkStatusChange` 时重连；
- 心跳 30s（`PING`），60s 无 PONG 重连；重连指数退避（1/2/4/8/16/30s），App 退后台 30s 后可断开并在 `onShow` 重连（省电且避免离线推送与在线冲突：后台由 UniPush 通知栏提醒）；
- 发送文本/图片/表情/附件简历：本地 `pending` 消息先入列表（写 storage 最近消息缓存，冷启动先展示缓存再同步）→ `MSG_SEND` → `MSG_ACK` 更新；失败（超时/ERROR）显示红色感叹号，点击重发（复用 `clientMsgId`）；
- 拉取与同步：会话列表 `GET /conversations`；进入聊天页 `GET /conversations/{id}` + `/messages?limit=20`；重连/回前台对当前会话 `afterSeq` 增量；上拉历史 `beforeSeq`；
- 已读：页面可见时收到新消息回 `MSG_READ`；`onHide` 停止自动已读；
- 推送与 WS 的关系：App 在前台时不发系统通知栏推送（由 WS 更新角标/toast）；后台/离线由 UniPush 通知栏推送，点击通知（`onLaunched`/`plus.push` 事件）解析 `payload`（`{convId, type, bizId}`）跳转对应页面（聊天页/面试详情/职位详情/通知中心）；
- 卡片消息（面试/联系方式）状态更新通过 `MSG_UPDATE` 重渲染。

### 4.3 推送（UniPush 2.0）
1. manifest 配置 UniPush 2.0（获取 cid）；Android 需配置厂商通道（华为/小米/OPPO/vivo 签名与 key），iOS 配置 APNs 证书；
2. `App.vue onLaunch`：`uni.getPushClientId({success: cid => …})` → 登录后 `POST /api/notification/v1/devices/register {platform, deviceId, cid, appVersion}`；退出登录 `DELETE /me/devices/{deviceId}`；
3. 通知点击处理：`plus.push.addEventListener('click', msg => { const payload = JSON.parse(msg.payload); routeByPayload(payload) }, false)`；冷启动通过 `onLaunched(options)` 读取额外参数；
4. 权限引导：Android 13+ 请求通知权限；iOS `uni.getNotificationSettings`/引导设置；用户关闭后仅站内未读。

### 4.4 定位与地图
- 隐私授权：首次使用定位前展示理由弹窗（符合工信部/商店要求），授权失败降级为"选择城市"；
- `uni.getLocation({type:'gcj02'})` 获取经纬度 → 搜索页 `sort=distance` 或地图找工作；坐标系统一 GCJ-02（与高德一致）；
- 地图选点（企业地址/面试地址）：App 端可直接用 `<map>` 点击选点或用高德小程序/原生插件（P1）；最低实现：城市+区县+详细地址文本 + 当前定位经纬度；
- 导航：面试详情"打开地图"用 `plus.runtime.openURL` 调起高德/百度/Apple 地图（Android 用 geo URI 选择器，iOS 用 Apple Maps/高德 URL Scheme）。

### 4.5 登录与原生能力
- 微信登录：`uni.login({provider:'weixin'})` 取 `code` → `POST /api/auth/v1/login/wechat {code, client:'app'}`；未绑定手机号走 `bindTicket` 绑定流程；
- 一键登录（P2）：uni-account 插件取 token → 后端换取手机号（`POST /api/auth/v1/login/onekey`，Mock 可降级短信）；
- 支付：`uni.requestPayment({provider:'wxpay'|'alipay', orderInfo})`；Mock 渠道在 App 内打开 Mock 收银页（WebView 或原生模拟确认弹窗调用内部接口）；
- 文件预览：附件简历下载 `uni.downloadFile` + `uni.openDocument`（pdf/doc/docx）；图片预览 `uni.previewImage`；
- 权限声明（manifest/隐私清单）：网络、定位、相机/相册（头像、营业执照、图片消息、反馈）、存储（下载简历）、通知、电话（可选拨号）；`androidPrivacy.json` 配置首次启动隐私政策弹窗，未同意前不初始化推送/定位 SDK（合规硬要求）。

### 4.6 其他
- 版本更新：`App.vue onLaunch` 调 `GET /api/admin/v1/public/app-version/latest?platform=android|ios&versionCode=`；有新版本弹窗（`forceUpdate=1` 时不可关闭），Android 下载 APK 并 `plus.runtime.install`；iOS 跳 App Store；
- 分享（P1）：职位/企业详情支持 `uni.share` 或生成海报（App 内海报：canvas 绘制二维码 + 职位信息）；
- 主题与适配：`rpx` 布局、安全区域 `env(safe-area-inset-bottom)`、暗色模式不做；大字体不破坏布局；
- 骨架屏与列表性能：长列表（搜索/会话/候选人）使用分页 + 虚拟列表（可选用 `z-paging` 替代手写分页，统一封装）；
- 网络异常 & 离线：无网络时展示缓存（首页缓存、会话列表缓存）与重试按钮。

---

## 5. 构建、签名与上架

| 步骤 | 说明 |
|---|---|
| 开发调试 | `pnpm dev:h5`（浏览器最快联调）；`pnpm dev:app`（HBuilderX 真机运行）；真机接口地址用局域网 IP，`VITE_API_BASE_URL` 切到 `http://192.168.x.x:8080`；WS `ws://192.168.x.x:9099/ws` |
| 打包 | HBuilderX「发行 → 原生 App-云打包」：Android 使用自有 keystore（保存好 SHA256 与密码，厂商推送与微信开放平台需一致）；iOS 使用 Apple 开发者证书 + Profile（Bundle ID `com.bossai.app`），开启 Push、Associated Domains（微信登录/分享） |
| Android 权限与隐私 | 隐私政策弹窗先于 SDK 初始化；"个人信息保护清单"与权限用途说明；适配 Android 13 通知权限与 14 前台服务类型（如使用） |
| 上架合规 | **招聘类 App 上架国内应用商店需提供《人力资源服务许可证》等资质**（需公司主体提前办理，属项目前置风险）；同时准备隐私政策 URL、用户协议、账号注销路径（必须 App 内可完成）、ICP 备案号、App 备案号；iOS 审核注意：虚拟支付（会员）若涉及数字内容需评估 IAP，建议一期 iOS 通过价格展示 + 企业/个人服务类目合规方案并提前咨询；对招聘信息真实性与审核机制在隐私/帮助页说明 |
| 渠道包（P2） | 华为/小米/OPPO/vivo/应用宝 等渠道分包与统计（DCloud 提供渠道标识） |

---

## 6. 测试与验收清单

- [ ] 双身份：求职者/招聘者注册→模式切换→TabBar 正确；未认证招聘者引导认证；认证通过后功能解锁；
- [ ] 登录注册：验证码、密码、微信（真机）、一键登录 Mock、协议勾选、退出登录清理推送设备；
- [ ] 首页推荐无限滚动、搜索筛选/排序/联想/历史、地图找工作定位授权与降级；
- [ ] 简历各分区增删改、附件上传/预览、刷新/置顶、完整度变化；
- [ ] 直聊：App↔App、App↔Web 实时收发（文本/图片/附件/卡片）、离线推送通知栏点击跳转、后台回前台增量补齐、断网重连、弱网重发、已读回执、撤回、拉黑、敏感词、交换联系方式；
- [ ] 投递/进展/面试：全流程通知到达、接受/拒绝/改期/取消、提醒推送、反馈提交；
- [ ] 招聘者：入驻认证全流程、职位发布/驳回重提/刷新/道具、人才搜索与查看简历扣豆提示、推荐候选人、候选人状态流转、面试全流程；
- [ ] 支付：Mock/微信/支付宝（真机沙箱）、权益到账、订单状态同步；
- [ ] 推送：前台不弹通知栏、后台/杀进程可达（各厂商通道）、点击路由正确；
- [ ] 升级检测与强更；隐私首次弹窗（不同意不初始化 SDK）；权限拒绝降级；
- [ ] 弱网/横竖屏/小屏（iPhone SE/大屏 Android）/深色系统下 UI 不遮挡；性能：首页列表滚动帧率流畅、冷启动 < 3s。
