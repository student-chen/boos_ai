# BossAI 智能招聘平台 —— 完整需求与设计文档集（v1.0）

> 对标 BOSS 直聘的"直聊 + 推荐"招聘平台，覆盖 **求职者 C 端（Web + App）**、**招聘者 B 端（Web + App）**、**平台运营管理后台（Web）** 三端，基于 Spring Cloud Alibaba 微服务架构落地。
>
> 文档定位：可直接指导产品、UI、后端、Web 前端、uni-app、管理后台、测试、运维进行排期、开发与联调。

---

## 1. 产品定位与范围

| 端 | 形态 | 使用者 | 核心能力 |
|---|---|---|---|
| 求职者端 | Web（Vue3）+ App（uni-app） | 求职者 | 注册登录、在线简历、职位搜索/推荐、与 Boss 直聊、投递、面试管理、会员权益 |
| 招聘者端 | Web（Vue3 工作台）+ App（uni-app 招聘者模式） | 企业老板/HR/面试官 | 企业认证、职位发布与审核、人才搜索与推荐、候选人管理、直聊、面试、数据看板、套餐购买 |
| 管理后台 | Web（Vue3 + Element Plus） | 平台管理员/运营/审核/财务/客服 | 用户与企业审核、职位审核、举报风控、订单财务、内容运营、数据看板、RBAC 权限 |

**一期范围（MVP → 完整版）**：注册登录/实名、企业与求职者资料、职位发布与审核、职位搜索/推荐、IM 直聊、投递与面试流程、消息通知（站内信/推送/短信）、会员与直豆支付（Mock + 微信/支付宝适配层）、管理后台全模块、统计报表。  
**二期规划**：职场社区/面试题库、AI 简历优化/岗位匹配、直播招聘、企业评价、开放平台（ISV）、多城市站、数据仓库。

---

## 2. 技术栈版本矩阵（已对齐兼容）

### 2.1 后端

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 1.8（OpenJDK 8u312+） | 全链路 Java 8 语法 |
| Spring Boot | 2.2.13.RELEASE | 2.2.x 最终版 |
| Spring Cloud | Hoxton.SR12 | 与 Boot 2.2.x 对应 |
| Spring Cloud Alibaba | 2.2.6.RELEASE | Nacos / Sentinel / Seata / RocketMQ(Binder) |
| Nacos Server | 2.0.4 | 注册中心 + 配置中心（命名空间隔离环境） |
| Sentinel | 1.8.1 | 网关与服务限流、熔断、热点参数限流 |
| Seata | 1.4.2 | AT 模式，用于支付/投递等跨服务写事务 |
| RocketMQ | 4.9.3 | 异步事件：审核结果、ES 同步、通知、统计、行为采集 |
| XXL-Job | 2.3.1 | 定时任务：职位过期、统计汇总、消息补偿、简历刷新 |
| MyBatis-Plus | 3.4.3.4 | ORM、逻辑删除、分页、自动填充、多租户插件 |
| PostgreSQL | 14.x | 主库（每服务独立 Schema）；JDBC 驱动 42.2.24 |
| Redis | 6.2.x | 缓存、分布式锁（Redisson 3.13.6）、Token、未读计数、限流 |
| Elasticsearch | 7.17.9 + IK 7.17.9 | 职位搜索/推荐召回/搜索联想 |
| MinIO | RELEASE.2023-03-20+ | 对象存储（本地/私有化），生产可切换阿里云 OSS（S3 协议） |
| Knife4j | 2.0.9 | 接口文档（Swagger2，Boot 2.2 兼容） |
| 其他 | Hutool 5.8.16、EasyExcel 3.2.1、Lombok 1.18.24、MapStruct 1.5.3.Final、Redisson 3.13.6、Netty 4.1.86.Final、JJWT 0.11.5、TransmittableThreadLocal 2.14.2 | — |

### 2.2 前端

| 端 | 技术栈 |
|---|---|
| Web 端（求职者门户 + 招聘工作台） | Vue 3.4 + Vite 5 + TypeScript 5 + Pinia 2 + Vue Router 4 + Element Plus 2.5（B 端工作台）+ UnoCSS + Axios + ECharts 5 + `@stomp` 不使用（自研 WS 客户端） |
| App 端 | uni-app（Vue3 + Vite + TS）+ Pinia + uview-plus 3.2（或 uni-ui）+ Sass + uniPush 2.0（个推）+ 高德/腾讯地图 SDK + uni.connectSocket |
| 管理后台 | Vue 3.4 + Vite 5 + TypeScript + Pinia + Element Plus 2.5 + ECharts 5 + wangEditor 5 + vxe-table（可选）+ UnoCSS |
| 工程化 | pnpm 8 workspace、ESLint + Prettier、Stylelint、Husky + lint-staged、commitlint、Vitest、Playwright（E2E） |

---

## 3. 文档索引

| 编号 | 文档 | 内容 |
|---|---|---|
| 00 | [README.md](./README.md) | 总览、技术栈、服务清单、全局约定 |
| 01 | [docs/01-需求规格说明书.md](./docs/01-需求规格说明书.md) | 角色、业务流程图、功能清单、用例、业务规则、非功能需求、验收标准 |
| 02 | [docs/02-系统架构设计.md](./docs/02-系统架构设计.md) | 总体架构、微服务拆分、网关/鉴权、核心时序、中间件使用、工程结构 |
| 03 | [docs/03-数据库设计.md](./docs/03-数据库设计.md) | ER 关系、分 Schema 设计说明、63 张表字典、索引与分区策略 |
| 04 | [docs/04-接口与通信协议设计.md](./docs/04-接口与通信协议设计.md) | REST 规范、错误码、鉴权、各域接口清单、WebSocket 协议、MQ 事件、ES 索引 |
| 05 | [docs/05-Web端设计.md](./docs/05-Web端设计.md) | 求职者门户 + 招聘工作台：路由、页面、组件、状态管理、核心实现 |
| 06 | [docs/06-App端设计.md](./docs/06-App端设计.md) | uni-app 工程、双身份模式、页面/组件、IM、推送、原生能力、上架合规 |
| 07 | [docs/07-管理后台设计.md](./docs/07-管理后台设计.md) | 布局、RBAC、动态路由、审核工作台、数据看板、各页面设计 |
| 08 | [docs/08-联调测试与部署运维方案.md](./docs/08-联调测试与部署运维方案.md) | 环境规划、联调顺序、Mock、测试策略、CI/CD、监控告警、上线检查单 |
| 09 | [docs/09-项目计划与里程碑.md](./docs/09-项目计划与里程碑.md) | WBS、团队与排期、里程碑、风险、DoD |
| 10 | [docs/10-安全合规与非功能设计.md](./docs/10-安全合规与非功能设计.md) | 等保、PIPL/网络招聘规定、数据加密脱敏、风控反爬、性能/高可用 |
| — | [sql/01_init_schema.sql](./sql/01_init_schema.sql) | PostgreSQL 全量 DDL（8 个 Schema、63 张表、索引、分区、触发器函数） |
| — | [sql/02_init_data.sql](./sql/02_init_data.sql) | 初始化数据：地区、字典、职位分类、套餐、管理员/角色/菜单、敏感词示例 |
| — | [deploy/docker-compose-infra.yml](./deploy/docker-compose-infra.yml) | 本地/联调基础设施编排（PG/Redis/Nacos/RocketMQ/ES/MinIO/Sentinel/Seata/XXL-Job） |

---

## 4. 微服务清单与端口

| 服务 | 端口 | 职责 | 所属 Schema |
|---|---|---|---|
| `boss-gateway` | 8080 | 统一入口、JWT 校验、路由、限流、灰度/日志 | — |
| `boss-auth` | 8081 | 登录注册、验证码、Token 签发/刷新、第三方登录、后台登录鉴权 | `boss_user`（读写 oauth/token） |
| `boss-user` | 8082 | 求职者资料、招聘者身份、企业/团队/认证、黑名单 | `boss_user` |
| `boss-job` | 8083 | 职位发布/管理/刷新、职位分类、收藏、浏览、审核提交、企业主页数据 | `boss_job` |
| `boss-search` | 8084 | ES 职位搜索/联想/热词、个性化推荐、相似职位、行为采集 | ES / Redis |
| `boss-resume` | 8085 | 在线简历、附件简历、简历解析、简历被查看记录 | `boss_resume` |
| `boss-application` | 8086 | 投递、求职进展状态机、面试邀请与反馈、候选人收藏 | `boss_application` |
| `boss-im` | 8087 / WS 9099 | 会话与消息、Netty WebSocket、离线/未读、联系方式交换、敏感词过滤 | `boss_im` |
| `boss-notification` | 8088 | 站内信、App Push（UniPush）、短信、模板与发送记录 | `boss_notification` |
| `boss-payment` | 8089 | 套餐商品、订单、支付回调、会员/直豆/道具资产、退款对账 | `boss_payment` |
| `boss-admin` | 8090 | 管理后台 API、RBAC、审核流、举报风控、内容运营、统计看板、字典/地区 | `boss_ops` |
| `boss-file` | 8091 | 上传下载、预签名 URL、图片压缩/水印、文件安全校验 | MinIO / OSS |
| 公共模块 | — | `boss-common`（通用工具/异常/响应/鉴权上下文）、`boss-api`（Feign 接口与 DTO） | — |

**基础设施端口**：PostgreSQL 5432、Redis 6379、Nacos 8848/9848、Sentinel Dashboard 8858、Seata 8092、RocketMQ NameSrv 9876 / Broker 10911 / Console 8180、Elasticsearch 9200、MinIO 9000/9001、XXL-Job Admin 8095。

```mermaid
flowchart LR
    subgraph Client[客户端]
        W[Web Vue3 求职者+招聘工作台]
        A[App uni-app 双身份]
        M[管理后台 Vue3]
    end
    G[boss-gateway :8080]
    W --> G
    A --> G
    M --> G
    subgraph Svc[业务服务 Spring Cloud Alibaba]
        AU[auth :8081]
        U[user :8082]
        J[job :8083]
        SE[search :8084]
        R[resume :8085]
        AP[application :8086]
        IM[im :8087 / ws :9099]
        N[notification :8088]
        P[payment :8089]
        AD[admin :8090]
        F[file :8091]
    end
    G --> AU & U & J & SE & R & AP & IM & N & P & AD & F
    subgraph Infra[基础设施]
        NACOS[Nacos 注册/配置]
        PG[(PostgreSQL 14)]
        RD[(Redis 6)]
        MQ[RocketMQ]
        ES[(Elasticsearch 7.17)]
        MINIO[(MinIO/OSS)]
    end
    Svc --> PG & RD & MQ & ES & MINIO
    Svc --> NACOS
    APP_ONLY[App/Web] -->|WebSocket| IM
```

---

## 5. 核心业务主链路

```mermaid
sequenceDiagram
    autonumber
    participant U as 求职者(Web/App)
    participant G as Gateway
    participant JOB as job-service
    participant ADM as admin-service
    participant SE as search-service(ES)
    participant R as resume-service
    participant IM as im-service
    participant APP as application-service
    participant PAY as payment-service
    participant NTC as notification-service

    Note over U,ADM: 招聘者发布职位
    participant R_ as 招聘者
    R_->>G: 发布职位(草稿→提交审核)
    G->>JOB: POST /api/job/v1/jobs
    JOB->>ADM: Feign 敏感词/审核策略校验
    JOB-->>R_: status=待审核
    ADM->>JOB: 审核通过事件(内部接口)
    JOB-->>SE: MQ job.sync → 建立/更新索引
    JOB->>NTC: MQ → 审核结果通知

    Note over U,PAY: 求职者求职闭环
    U->>G: 搜索/推荐职位
    G->>SE: GET /api/search/v1/jobs
    U->>G: 点击"立即沟通"
    G->>IM: POST /api/im/v1/conversations (幂等创建会话+首条打招呼)
    IM->>NTC: 离线推送/未读
    U->>G: 发送文本/图片/附件简历
    G->>IM: WebSocket 投递 + HTTP 上传
    R_->>IM: 在线聊天(WS)
    R_->>G: 查看在线简历
    G->>R: GET /api/resume/v1/resumes/{userId}
    R_->>G: 查看/索取附件简历
    R_->>G: 发起面试邀请
    G->>APP: POST /api/application/v1/interviews
    APP->>NTC: 面试通知(站内+Push)
    U->>G: 接受/拒绝/改期面试
    R_->>G: 填写面试反馈
    APP->>NTC: 进展通知

    Note over R_,PAY: 增值付费
    R_->>G: 购买套餐/直豆
    G->>PAY: POST /api/payment/v1/orders
    PAY-->>R_: 支付参数(Mock/微信/支付宝)
    PAY->>PAY: 支付回调 → 发放会员/资产
    PAY->>NTC: 支付成功通知
```

---

## 6. 全局约定（所有端/服务共同遵守）

1. **接口前缀**：`/api/{domain}/v1/**`，domain ∈ `auth | user | job | search | resume | application | im | notification | payment | admin | file`。网关按前缀路由并剥离，服务内 Controller 路径从 `/v1` 开始。
2. **统一响应体**：
   ```json
   { "code": 0, "message": "ok", "data": {}, "traceId": "b1c2..." }
   ```
   `code=0` 成功；业务错误使用 5 位错误码（见文档 04）；HTTP 状态码语义保留（400/401/403/404/429/500）。
3. **分页约定**：请求 `pageNum`（从 1 开始）、`pageSize`（默认 10，最大 100）；响应 `{ "list": [], "total": 0, "pageNum": 1, "pageSize": 10 }`。
4. **认证**：`Authorization: Bearer <accessToken>`；Access Token 2h，Refresh Token 14d（Redis 白名单）；网关验签后向下传递 `X-User-Id`、`X-User-Roles`、`X-Recruiter-Id`、`X-Company-Id`、`X-Client`（web/app/admin）、`X-Trace-Id`，**下游服务信任网关头，不直接解析 Token**；内部 Feign 调用携带 `X-Internal-Token`。
5. **时间**：接口统一 ISO-8601 带时区或 `yyyy-MM-dd HH:mm:ss`（东八区），数据库使用 `timestamptz`；服务间统一东八区。
6. **金额**：全部使用 `integer` 分（`amount_fen` / 字段后缀 `Amount`），前端展示元，禁用浮点。
7. **ID**：数据库自增 `bigint`；对外可暴露雪花 `*_no` 业务编号（如 `order_no`、`application_no`）。主键在 JSON 中序列化为字符串防精度丢失。
8. **逻辑删除**：`deleted smallint default 0`（0 正常 1 删除），MyBatis-Plus `@TableLogic`；唯一索引需带 `deleted` 或使用部分唯一索引（见 DDL）。
9. **审计字段**：`created_at timestamptz default now()`、`updated_at timestamptz default now()`（触发器/MP 填充）。
10. **敏感数据**：手机号库内密文 `phone_cipher` + 检索哈希 `phone_hash`（HMAC-SHA256，盐在 KMS/配置中心）；接口返回一律脱敏（`138****1234`）；简历附件使用私有桶 + 预签名 URL（5 分钟有效）。
11. **事件驱动**：跨服务写后副作用统一走 RocketMQ（Topic/Event 见文档 04 §7），生产端本地消息表或事务同步双写由各服务按重要性选择；消费者幂等（`messageId`/业务唯一键）。
12. **代码规范**：后端包名 `com.bossai.<service>`，DTO/VO/Entity/Converter 分层；前端 TS 严格模式；Git 分支 `main / develop / feature/* / hotfix/*`，Conventional Commits。

---

## 7. 目录结构（文档产物）

```
F:\boss_ai
├─ README.md                         # 本文档
├─ docs\
│  ├─ 01-需求规格说明书.md
│  ├─ 02-系统架构设计.md
│  ├─ 03-数据库设计.md
│  ├─ 04-接口与通信协议设计.md
│  ├─ 05-Web端设计.md
│  ├─ 06-App端设计.md
│  ├─ 07-管理后台设计.md
│  ├─ 08-联调测试与部署运维方案.md
│  ├─ 09-项目计划与里程碑.md
│  └─ 10-安全合规与非功能设计.md
├─ sql\
│  ├─ 01_init_schema.sql
│  └─ 02_init_data.sql
└─ deploy\
   ├─ docker-compose-infra.yml       # 本地/联调基础设施（PG/Redis/Nacos/Sentinel/Seata/RocketMQ/ES/MinIO/XXL-Job）
   ├─ rocketmq\broker.conf           # RocketMQ Broker 单机配置
   └─ init\xxl_job.sql               # XXL-Job 调度中心 MySQL 初始化脚本
```

> 说明：当前交付为**完整版需求与设计文档 + 可执行数据库脚本 + 本地基础设施编排**。后续代码仓库建议拆分为 `boss-ai-backend`（Maven 多模块）、`boss-ai-web`、`boss-ai-admin`、`boss-ai-app`、`boss-ai-deploy`，各端的目录规划详见文档 02/05/06/07。
