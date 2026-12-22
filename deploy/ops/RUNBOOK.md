# BossAI 部署运维 Runbook

适用对象：运维 / 后端值班同学。配套脚本位于 `deploy/ops/`，生产环境变量模板见 `deploy/env/prod.env.example`，Nginx 示例见 `deploy/nginx/boss-ai.conf`，监控配置见 `deploy/monitoring/`。
所有 PowerShell 脚本仅使用 ASCII 字符，Windows 本机可直接执行；Linux 服务器可同理替换为等价 shell 命令或容器发布。

## 1. 目录与端口约定

| 服务 | 端口 | 模块 | 默认堆 | 日志前缀 |
| --- | --- | --- | --- | --- |
| boss-gateway | 8080 | boss-gateway | -Xmx256m | gateway |
| boss-auth | 8081 | boss-auth | 默认 | auth |
| boss-user | 8082 | boss-user | -Xmx384m | user |
| boss-job | 8083 | boss-job | 默认 | job |
| boss-search | 8084 | boss-search | 默认 | search |
| boss-resume | 8085 | boss-resume | 默认 | resume |
| boss-application | 8086 | boss-application | 默认 | app |
| boss-im | 8087 | boss-im | 默认 | im |
| boss-notification | 8088 | boss-notification | 默认 | ntc |
| boss-payment | 8089 | boss-payment | 默认 | pay |
| boss-admin | 8090 | boss-admin | -Xmx512m | admin |
| boss-file | 8091 | boss-file | 默认 | file |
| IM WebSocket | 9099 | boss-im（WS 端口） | - | im |
| metrics-exporter | 9190 | deploy/ops/metrics-exporter.mjs | - | - |

- 发布包目录：`F:\boss_ai\releases\<version>\jars\` 与 `manifest.json`
- 当前部署记录：`F:\boss_ai\releases\current\<service>.json`
- 回滚备份：`F:\boss_ai\releases\rollback\<service>\<时间戳>-<sha8>.jar`
- 数据库备份：`F:\boss_ai\backups\db\`（`.dump` + `.sha256` + `.json` manifest，可选 `.zip` 附件备份）

## 2. 首次部署 / 生产启动

1. 复制并填写环境变量：`copy deploy\env\prod.env.example deploy\env\prod.env`，逐项替换 `CHANGE_ME_*`，至少确认：
   - `PG_*`、`REDIS_*`、`CACHE_TYPE=redis`、`REDIS_HEALTH=true`；
   - `JWT_SECRET / AES_SECRET / HMAC_SECRET / BOSS_INTERNAL_SECRET`（≥ 32 位随机串）与 `BOSS_INTERNAL_AUTH_ENABLED=true`；
   - 所有 mock 开关关闭：`SMS_MOCK=false`、`CAPTCHA_REQUIRED=true`、`JOB_AUTO_AUDIT=false`、`JOB_AUTO_COMPANY=false`、`NTC_SMS_MOCK=false`、`NTC_PUSH_MOCK=false`、`PAY_MOCK_ENABLED=false`；
   - 渠道切换：`NTC_SMS_PROVIDER=http`、`NTC_SMS_FALLBACK_PROVIDER=`（留空）、`NTC_PUSH_PROVIDER=unipush`、`FILE_STORAGE_PROVIDER=http`；
   - 网关路由与内部调用地址改为生产域名/IP（不能含 localhost/127.0.0.1）；
   - `CORS_ORIGINS` 只保留正式域名；
   - `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,info,metrics`（exporter 依赖）。
2. 数据库初始化：先执行 `sql/01_init_schema.sql`，再通过 `psql` 运行 `sql/02_init_data.sql`；按隐藏提示设置至少 12 位的管理员初始密码，并在首次登录后修改。
3. 构建并发布：
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\build-release.ps1 -Version 2026.12.20-r1
   powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\deploy-service.ps1 -Service gateway -Version 2026.12.20-r1 -EnvFile F:\boss_ai\deploy\env\prod.env
   # 其余服务同理：auth user job search resume application im notification payment admin file
   ```
   依赖顺序建议：file → auth → user → job → search → resume → application → im → notification → payment → admin → gateway（gateway 最后切换流量入口）。
4. 启动 metrics-exporter：`node F:\boss_ai\deploy\ops\metrics-exporter.mjs`，确认 `http://127.0.0.1:9190/metrics` 中 `boss_exporter_services_up` 等于总数。
5. 按 `deploy\nginx\boss-ai.conf` 配置 Nginx，静态资源目录指向各前端 `dist`。
6. 运行上线自检：
   ```powershell
   node F:\boss_ai\deploy\ops\ops-check.mjs --mode prod --env-file F:\boss_ai\deploy\env\prod.env --report F:\boss_ai\reports\go-live-check.md
   ```
   `result=PASS` 且 `fail=0` 才允许切流量；对照 `GO-LIVE-CHECKLIST.md` 人工项签字。

## 3. 常规发布流程（单服务灰度/滚动）

1. **构建版本包**（离线可加 `-SkipBuild` 复用已构建 jar）：
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\build-release.ps1 -Version 2026.12.20-r2 -Modules boss-job
   ```
   产物校验 `manifest.json` 中的 `sha256`、`sizeBytes`。
2. **部署单服务**：
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\deploy-service.ps1 -Service job -Version 2026.12.20-r2 -EnvFile F:\boss_ai\deploy\env\prod.env
   ```
   脚本会：停旧进程 → 备份旧 jar 到 `releases\rollback\job\` → 覆盖新 jar → 启动并轮询 `actuator/health`（默认 120s）→ 成功输出 `DEPLOY_OK ... health=UP` 并写 `releases\current\job.json`。失败会打印日志尾部并**自动回滚**到备份 jar，输出 `DEPLOY_FAILED ... AUTO_ROLLBACK`，退出码 1。
3. **观察**：至少观察 10 分钟 `boss_up`、heap、CPU、错误日志、核心接口 smoke；确认正常再发布下一服务。网关重启会清空限流窗口，建议低峰执行。
4. **手工回滚**（随时可执行）：
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\deploy-service.ps1 -Service job -Rollback -EnvFile F:\boss_ai\deploy\env\prod.env
   ```
   取 `releases\rollback\<service>\` 下最新时间的 jar 恢复，输出 `ROLLBACK_OK ...`。
5. **停止服务**（仅排障/维护）：
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\deploy-service.ps1 -Service job -Stop
   ```

## 4. 数据备份与恢复

### 4.1 定时备份（建议每天 02:30 + 发布前手工执行一次）

```powershell
$env:PGPASSWORD = '<pg_password>'
powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\backup-db.ps1 -IncludeFiles -KeepDays 30
```
- 输出 `BACKUP_OK dump=... bytes=... sha256=... tocLines=... bossTables=... manifest=...`
- 生成 `boss_ai_<db>_<stamp>.dump`（pg_dump custom 格式）、`.dump.sha256` 校验文件、`.json` manifest；`-IncludeFiles` 时额外打包 `F:\boss_ai\data\files` 为 zip；自动清理超过 `KeepDays` 的旧文件。
- 生产建议将备份目录同步至异地/对象存储，并每月做一次恢复演练。

### 4.2 恢复演练（恢复到临时库并逐表比对，不影响线上）

```powershell
$env:PGPASSWORD = '<pg_password>'
powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\restore-db.ps1 -DumpFile F:\boss_ai\backups\db\boss_ai_postgres_YYYYMMDD-HHMMSS.dump -TargetDb boss_ai_restore_drill -CompareDb postgres -Force
```
- 自动校验 `.sha256` 边车文件；`-TargetDb` 与生产库不同时自动 `dropdb/createdb`；恢复后会对比全部 `boss_%` 表的行数，输出 `RESTORE_OK target=... tables=... rows=... compare=OK(...)`。
- 演练完成后清理临时库：`dropdb -h 127.0.0.1 -U postgres boss_ai_restore_drill`。

### 4.3 真实现场恢复（覆盖线上库）

```powershell
$env:PGPASSWORD = '<pg_password>'
powershell -NoProfile -ExecutionPolicy Bypass -File F:\boss_ai\deploy\ops\restore-db.ps1 -DumpFile <dump> -ConfirmRestore
```
- 必须先停除数据库外的全部业务服务（`deploy-service.ps1 -Service <name> -Stop`），恢复完按顺序启动。
- 不带 `-ConfirmRestore` 覆盖与源库同名的库会被拒绝；`-TargetDb` 与源库同名且存在时需加 `-Force`。
- 附件恢复：解压对应 `<filesZip>` 覆盖 `F:\boss_ai\data\files`。

## 5. 监控与告警处理

部署 `deploy/monitoring/prometheus.yml` + `alerts.yml`，Prometheus 抓取 `metrics-exporter`（9190），告警经 Alertmanager 发飞书/钉钉/短信。核心告警处置：

| 告警 | 含义 | 处置 |
| --- | --- | --- |
| BossServiceDown (`boss_up==0` 1m) | 某服务 health 非 UP | 查 `target\<log>.err.log` / `.out.log` 与端口占用；确认是否刚发布，必要时 `-Rollback`；数据库/Redis 故障先恢复依赖 |
| BossServicesPartiallyDown | UP 数 < 总数 2m | 查看 `/metrics` 中哪些 `boss_up=0`；确认是否为计划内维护（计划停机请加维护静默） |
| BossMetricsEndpointMissing | 服务 UP 但未暴露 metrics 10m | 检查该服务环境变量 `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,info,metrics`，重启服务 |
| BossJvmHeapHigh (>85% 5m) | 堆内存持续高 | `jcmd <pid> GC.heap_info` / 看 GC 日志；检查大报表/导出接口；临时扩容或调 `-Xmx`，持续增长按内存泄漏处理并回滚最近版本 |
| BossProcessCpuHigh (>90% 5m) | 进程 CPU 高 | 查热点接口（gateway access log / actuator metrics）、慢 SQL、死循环任务；限流或降级 |
| BossExporterDown (`absent(boss_up)`) | exporter 无数据 | 检查 exporter 进程（`node deploy/ops/metrics-exporter.mjs`）与 9190 端口/防火墙 |
| BossExporterScrapeSlow (>5s) | 采集慢 | 某服务 actuator 响应慢或超时（默认 2500ms），逐个 `curl /actuator/health` 定位 |

业务告警阈值（支付成功率、对账差异、短信失败率、待审职位积压）见 `docs/08 §7.2`，结合 `ops-check.mjs --mode prod` 中的渠道检查确认是否误切 mock。

## 6. 故障处理手册

### 6.1 发布后异常
1. 确认现象与影响服务；2. 立即 `deploy-service.ps1 -Service <name> -Rollback`；3. 验证 `/actuator/health` 与核心 smoke；4. 保留失败版本日志与 `releases\<version>` 供复盘。

### 6.2 支付异常
- 检查 `PAY_MOCK_ENABLED=false`、`PAY_WECHAT_ENABLED/PAY_ALIPAY_ENABLED=true`、`PAY_GATEWAY_URL/APP_ID/SECRET` 配置；
- 通过内部接口 `GET /internal/v1/channels/status`（需内部签名）确认 `wechat/alipay` `enabled && configured` 且 `mock.enabled=false`；
- 回调验签失败优先核对 `PAY_GATEWAY_SECRET` 与服务器时间偏移（`PAY_CALLBACK_SKEW_SECONDS`，默认 300s）；
- 对账差异：暂停自动补单，导出 `boss_pay.order` / `payment_order` 与渠道账单人工核对，保留现场后再修复数据。

### 6.3 短信/推送异常
- 确认 `NTC_SMS_PROVIDER=http`、`NTC_SMS_MOCK=false`、`SMS_HTTP_URL/KEY/TEMPLATE_ID` 与 `UNIPUSH_*` 填写；
- 检查 `deploy/ops/ops-check.mjs --mode prod` 的 `channel.notification.*` 项；连续失败可联系渠道查签名/模板审核状态；应急时可临时切回备用通道（需评估）。

### 6.4 文件存储异常
- 确认 `FILE_STORAGE_PROVIDER=http`、`FILE_HTTP_ENDPOINT/BUCKET/ACCESS_KEY/SECRET_KEY`、`FILE_PUBLIC_BASE` 与 `FILE_BASE_URL` 配置；
- 本地 `/data/files` 磁盘满会直接导致上传失败：清理临时/回收站文件并扩容，检查 `disk.free_space` 告警。

### 6.5 数据库/缓存故障
- PostgreSQL 不可用：停止写流量（网关限流或维护页），按 §4.3 用最近备份恢复，再依次启动服务；
- Redis 不可用：`CACHE_TYPE=redis` 下验证码、登录态、限流依赖 Redis，优先恢复 Redis 实例；严禁未经审批切回内存缓存（多实例会不一致）。

### 6.6 IM WebSocket 异常
- 检查 9099 端口与 Nginx `/ws` 代理（Upgrade/Connection、`proxy_read_timeout 3600s`）；查看 `target\im*.log`；重启 `im` 后用 `wscat`/smoke 验证握手与心跳。

## 7. 常用命令速查

```powershell
# 单服务健康
curl.exe -s http://127.0.0.1:8080/actuator/health ; curl.exe -s http://127.0.0.1:8081/actuator/health

# exporter 指标
curl.exe -s http://127.0.0.1:9190/metrics | Select-String 'boss_up|boss_exporter_services_up|boss_jvm_heap_used_ratio'

# 开发态自检（允许部分服务未启动）
node F:\boss_ai\deploy\ops\ops-check.mjs --mode dev --allow-stopped boss-search,boss-im,boss-payment

# 生产上线自检
node F:\boss_ai\deploy\ops\ops-check.mjs --mode prod --env-file F:\boss_ai\deploy\env\prod.env --report F:\boss_ai\reports\go-live-check.md
```
