# BossAI 部署与运维目录

与 `docs/08-联调测试与部署运维方案.md` 对齐的部署资产与运维脚本。

| 路径 | 说明 |
| --- | --- |
| `env/prod.env.example` | 生产环境变量模板（数据库/Redis/Nacos/密钥/开关/路由/渠道/支付/actuator metrics），复制为 `prod.env` 后填写 |
| `ops/common.ps1` | PowerShell 公共库：12 服务端口/堆/日志映射、进程停止、环境变量加载、启动、健康轮询 |
| `ops/build-release.ps1` | 离线 Maven 构建并归档版本包到 `releases/<version>/jars` + `manifest.json`（sha256/size） |
| `ops/deploy-service.ps1` | 单服务部署（自动备份旧 jar、健康检查、失败自动回滚）、`-Rollback` 手工回滚、`-Stop` 停止 |
| `ops/backup-db.ps1` | `pg_dump -Fc` 备份 + sha256 边车 + manifest，可选 `-IncludeFiles` 打包附件目录，自动清理过期备份 |
| `ops/restore-db.ps1` | 校验 sha256、恢复到目标库（演练库自动重建）、与源库逐表行数比对、覆盖线上库需 `-ConfirmRestore` |
| `ops/metrics-exporter.mjs` | Node 实现的 Prometheus exporter（默认 9190），聚合 12 服务 `/actuator/health` 与 `/actuator/metrics` 指标 |
| `ops/ops-check.mjs` | 上线/开发自检 CLI：环境变量基线、12 服务健康、网关接口与安全头、数据库连接/表结构/管理员默认密码、磁盘、通知/文件/支付渠道状态，可输出 Markdown/JSON 报告 |
| `ops/RUNBOOK.md` | 发布流程、回滚、备份恢复、告警处置、故障手册、命令速查 |
| `ops/GO-LIVE-CHECKLIST.md` | 上线验收检查单（发布前/发布中/上线后/签署） |
| `monitoring/prometheus.yml` | Prometheus 抓取配置（scrape `boss-ai` exporter 127.0.0.1:9190） |
| `monitoring/alerts.yml` | 告警规则：服务不可用、UP 数不足、metrics 未暴露、JVM 堆高、CPU 高、exporter 无数据/采集慢 |
| `nginx/boss-ai.conf` | 生产 Nginx 反向代理示例：web/admin/app H5 静态站点 + `/api/` 代理网关、`ws` 域名代理 IM WebSocket、TLS/HSTS/安全头 |
| `docker-compose-infra.yml` | 本地基础设施（PostgreSQL/Redis/RocketMQ 等） |
| `init/`、`rocketmq/` | 初始化 SQL 与 RocketMQ 配置 |

## 常用命令

```powershell
# 构建版本包（不传 -Modules 则构建全部 12 个服务）
powershell -NoProfile -ExecutionPolicy Bypass -File deploy\ops\build-release.ps1 -Version 2026.12.20-r1

# 部署 / 回滚 / 停止单服务
powershell -NoProfile -ExecutionPolicy Bypass -File deploy\ops\deploy-service.ps1 -Service gateway -Version 2026.12.20-r1 -EnvFile deploy\env\prod.env
powershell -NoProfile -ExecutionPolicy Bypass -File deploy\ops\deploy-service.ps1 -Service gateway -Rollback -EnvFile deploy\env\prod.env
powershell -NoProfile -ExecutionPolicy Bypass -File deploy\ops\deploy-service.ps1 -Service gateway -Stop

# 备份与恢复演练
$env:PGPASSWORD = '<pg_password>'
powershell -NoProfile -ExecutionPolicy Bypass -File deploy\ops\backup-db.ps1 -IncludeFiles
powershell -NoProfile -ExecutionPolicy Bypass -File deploy\ops\restore-db.ps1 -DumpFile backups\db\boss_ai_postgres_YYYYMMDD-HHMMSS.dump -TargetDb boss_ai_restore_drill -CompareDb postgres -Force

# 监控 exporter
node deploy\ops\metrics-exporter.mjs

# 开发态 / 生产上线自检
node deploy\ops\ops-check.mjs --mode dev --allow-stopped boss-search,boss-im,boss-payment
node deploy\ops\ops-check.mjs --mode prod --env-file deploy\env\prod.env --report reports\go-live-check.md
```

脚本默认执行环境：Windows + Git Bash / PowerShell 5.1，仓库根 `F:\boss_ai`，PG 工具 `D:\postgresql\bin`，JDK8 `D:\java\jdk1.8.0_514`（可用 `JAVA_HOME` 覆盖）。详见 `ops/RUNBOOK.md`。
