# BossAI 上线验收检查单（Go-Live Checklist）

- 版本：________________　计划上线时间：________________　上线负责人：________________
- 环境：□ 预发　□ 生产　　域名：________________　　数据库：________________
- 对照文档：`docs/08-联调测试与部署运维方案.md §8`、`deploy/ops/RUNBOOK.md`

> 自动项由 `node deploy/ops/ops-check.mjs --mode prod --env-file <prod.env> --report <report.md>` 覆盖，结果记入下方“自动”列；人工项需负责人逐项确认并签字。

## A. 发布前（T-1 ~ T-0）

| # | 检查项 | 方式 | 结果 | 备注 |
| --- | --- | --- | --- | --- |
| A1 | 版本号、变更清单、发布窗口已通知相关方 | 人工 | [ ] | |
| A2 | 全部后端 smoke（最近一轮 DEV-START 标注 100% 通过）无回归 | 人工/DEV-START | [ ] | |
| A3 | 前端 web / admin / app 已手动构建且产物上传至 Nginx 静态目录，接口基地址为生产域名 | 人工 | [ ] | |
| A4 | `prod.env` 已按模板填写，无 `CHANGE_ME` / 弱口令 / 示例域名 | 自动 `env.*` | [ ] | |
| A5 | 密钥（JWT/AES/HMAC/内部调用）≥32 位且为生产独立值；`BOSS_INTERNAL_AUTH_ENABLED=true` | 自动 `env.secrets` | [ ] | |
| A6 | 所有 mock 关闭：`SMS_MOCK=false`、`NTC_SMS_MOCK=false`、`NTC_PUSH_MOCK=false`、`PAY_MOCK_ENABLED=false` | 自动 `env.mock_off` | [ ] | |
| A7 | 风控/审核开关：`CAPTCHA_REQUIRED=true`、`JOB_AUTO_AUDIT=false`、`JOB_AUTO_COMPANY=false` | 自动 `env.mock_off` | [ ] | |
| A8 | 缓存与健康：`CACHE_TYPE=redis`、`REDIS_HEALTH=true`，Redis/PG 连通 | 自动 `env.mock_off` / `db.connect` | [ ] | |
| A9 | 网关路由、内部服务地址、`FILE_PUBLIC_BASE`/`FILE_BASE_URL` 均指向生产地址，无 localhost/127.0.0.1 | 自动 `env.required.routes` / `env.no_localhost_urls` | [ ] | |
| A10 | `CORS_ORIGINS` 仅包含正式域名 | 自动 `env.cors` | [ ] | |
| A11 | 通知渠道：`NTC_SMS_PROVIDER=http`（无 mock 兜底）、`NTC_PUSH_PROVIDER=unipush`、`FILE_STORAGE_PROVIDER=http`，对应账号/模板已审核 | 自动 `env.mock_off` + `channel.*` | [ ] | |
| A12 | 支付渠道：至少一个真实渠道（微信/支付宝）`enabled && configured`，`mock.enabled=false` | 自动 `env.pay_channels` + `channel.payment.*` | [ ] | |
| A13 | 数据库表结构完整（48 张核心表无缺失），迁移脚本已执行 | 自动 `db.schema` | [ ] | |
| A14 | 管理员默认密码 `Admin@123` 已修改 | 自动 `db.admin_password` | [ ] | |
| A15 | 数据库备份已执行且校验通过（含附件 zip 视需要），manifest 存档 | 人工/§备份 | [ ] | |
| A16 | 备份恢复演练在临时库验证过 `RESTORE_OK ... compare=OK` | 人工/RUNBOOK §4.2 | [ ] | |
| A17 | 磁盘剩余空间 ≥ 阈值（默认 2GB，建议生产 >10GB），备份盘与附件盘分离 | 自动 `disk.free_space` | [ ] | |
| A18 | HTTPS 证书有效、80→443 跳转、Nginx 配置 `nginx -t` 通过 | 人工 | [ ] | |
| A19 | 管理后台域名已叠加 IP 白名单 / VPN | 人工 | [ ] | |

## B. 发布中

| # | 检查项 | 方式 | 结果 | 备注 |
| --- | --- | --- | --- | --- |
| B1 | 按依赖顺序发布：file → auth → user → job → search → resume → application → im → notification → payment → admin → gateway | 人工（`deploy-service.ps1`） | [ ] | |
| B2 | 每个服务部署输出 `DEPLOY_OK ... health=UP`，`releases/current/<service>.json` 已更新 | 人工 | [ ] | |
| B3 | 12 个服务健康检查全部 UP（`service.*`） | 自动 | [ ] | |
| B4 | 网关公开接口可用且成功码正确（`gateway.public_api`） | 自动 | [ ] | |
| B5 | 安全响应头齐全：nosniff / DENY / no-referrer / CSP / Permissions-Policy（`gateway.security_headers`） | 自动 | [ ] | |
| B6 | 限流开启且 `TRUST_PROXY=true` 仅信任 Nginx 代理 | 自动 `env.mock_off` + 人工 | [ ] | |
| B7 | 渠道状态实测：通知（短信 HTTP / 推送 unipush）、文件（http）、支付（真实渠道启用、mock 关闭） | 自动 `channel.*` | [ ] | |
| B8 | metrics-exporter 运行正常，`boss_exporter_services_up == boss_exporter_services_total`（12） | 人工/监控 | [ ] | |

## C. 上线后观察（T+0 ~ T+24h）

| # | 检查项 | 方式 | 结果 | 备注 |
| --- | --- | --- | --- | --- |
| C1 | 监控面板：12 服务 `boss_up=1`，无 `BossServiceDown` / `BossExporterDown` 告警 | Prometheus | [ ] | |
| C2 | JVM 堆 <70%、CPU 平稳、无线程/Hikari 连接池耗尽 | Prometheus | [ ] | |
| C3 | 核心链路真实冒烟：注册登录（图形验证码）→ 发布职位（需审核）→ 投递 → IM 聊天 → 支付下单 → 短信/推送到达 → 文件上传下载 | 人工 | [ ] | |
| C4 | 支付回调与对账正常，无金额/状态不一致 | 人工/后台 | [ ] | |
| C5 | 管理后台登录（新密码）、审核队列、运营配置可用 | 人工 | [ ] | |
| C6 | 错误日志无持续异常（5xx、支付回调验签失败、渠道发送失败） | 日志 | [ ] | |
| C7 | 数据库连接数与慢查询正常；当日备份任务已配置（02:30） | 监控/定时任务 | [ ] | |
| C8 | 回滚预案就绪：`releases/rollback/*` 保留最近版本，值班人员知晓 RUNBOOK §3/§6 | 人工 | [ ] | |

## D. 签署

| 角色 | 结论（通过/有条件通过/不通过） | 签字 | 时间 |
| --- | --- | --- | --- |
| 后端负责人 | | | |
| 前端/App 负责人 | | | |
| 运维/发布负责人 | | | |
| 业务/产品负责人 | | | |

## 附：自动检查报告粘贴

```
# 将 ops-check.mjs --report 生成的 go-live-check.md 内容粘贴于此
```
