#!/usr/bin/env node
// BossAI go-live / operational health check (read-only).
// Usage:
//   node deploy/ops/ops-check.mjs --mode dev --allow-stopped boss-search,boss-im,boss-payment --report ops-dev.md
//   node deploy/ops/ops-check.mjs --mode prod --env-file deploy/env/prod.env --report go-live-report.md
// Exit code 0 = no FAIL, 1 = at least one FAIL.
import fs from 'node:fs';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';

const argv = process.argv.slice(2);
const args = {};
for (let i = 0; i < argv.length; i++) {
  const a = argv[i];
  if (!a.startsWith('--')) continue;
  const k = a.slice(2);
  const next = argv[i + 1];
  if (next === undefined || next.startsWith('--')) { args[k] = true; }
  else { args[k] = next; i++; }
}

const MODE = String(args.mode || 'dev').toLowerCase();
const BASE = String(args.base || 'http://127.0.0.1:8080').replace(/\/$/, '');
const ALLOW_STOPPED = new Set(String(args['allow-stopped'] || '').split(',').map(s => s.trim().replace(/^boss-/, '')).filter(Boolean));
const ENV_FILE = args['env-file'] ? String(args['env-file']) : '';
const DISK_PATH = String(args['disk-path'] || 'F:/');
const MIN_FREE_GB = Number(args['min-free-gb'] || 2);
const PG = {
  host: String(args['pg-host'] || process.env.PGHOST || '127.0.0.1'),
  port: String(args['pg-port'] || process.env.PGPORT || '5432'),
  db: String(args['pg-db'] || process.env.PGDATABASE || process.env.PG_DB || 'postgres'),
  user: String(args['pg-user'] || process.env.PGUSER || process.env.PG_USER || 'postgres'),
  password: String(args['pg-password'] || process.env.PGPASSWORD || process.env.PG_PASSWORD || (MODE === 'dev' ? '1qaz2wsx@' : ''))
};
const PSQL = fs.existsSync('D:/postgresql/bin/psql.exe') ? 'D:/postgresql/bin/psql.exe' : 'psql';
const INTERNAL_SECRET = String(args['internal-secret'] || process.env.BOSS_INTERNAL_SECRET || 'bossai-dev-internal-secret-please-change-32bytes');
const REPORT_PATH = args.report ? String(args.report) : '';
const JSON_OUT = args['json-out'] ? String(args['json-out']) : '';

const SERVICES = [
  { name: 'boss-gateway', port: 8080 },
  { name: 'boss-auth', port: 8081 },
  { name: 'boss-user', port: 8082 },
  { name: 'boss-job', port: 8083 },
  { name: 'boss-search', port: 8084 },
  { name: 'boss-resume', port: 8085 },
  { name: 'boss-application', port: 8086 },
  { name: 'boss-im', port: 8087 },
  { name: 'boss-notification', port: 8088 },
  { name: 'boss-payment', port: 8089 },
  { name: 'boss-admin', port: 8090 },
  { name: 'boss-file', port: 8091 }
];

const REQUIRED_TABLES = [
  'boss_user.u_user', 'boss_user.u_user_profile', 'boss_user.u_user_setting', 'boss_user.u_recruiter', 'boss_user.u_company',
  'boss_user.u_company_member', 'boss_job.job', 'boss_job.job_audit_log', 'boss_job.job_favorite', 'boss_job.job_browse_history',
  'boss_resume.resume', 'boss_resume.resume_attachment', 'boss_resume.resume_top_log', 'boss_resume.resume_view_log',
  'boss_application.app_application', 'boss_application.app_interview', 'boss_application.app_interview_feedback', 'boss_application.app_status_log',
  'boss_im.im_conversation', 'boss_im.im_message', 'boss_im.im_contact_exchange', 'boss_payment.pay_order', 'boss_payment.pay_membership',
  'boss_payment.pay_user_asset', 'boss_payment.pay_asset_log', 'boss_payment.pay_refund', 'boss_notification.ntc_notification',
  'boss_notification.ntc_send_record', 'boss_notification.ntc_device', 'boss_notification.ntc_template', 'boss_ops.sys_admin', 'boss_ops.sys_role',
  'boss_ops.sys_menu', 'boss_ops.sys_config', 'boss_ops.sys_operation_log', 'boss_ops.sys_login_log', 'boss_ops.sys_push_task',
  'boss_ops.sys_stat_daily', 'boss_ops.sys_report', 'boss_ops.sys_punishment', 'boss_ops.sys_feedback', 'boss_ops.sys_sensitive_word',
  'boss_ops.cms_banner', 'boss_ops.cms_hot_word', 'boss_ops.cms_article', 'boss_ops.sys_dict_type', 'boss_ops.sys_dict_item', 'boss_ops.sys_region', 'boss_file.file_info'
];

const checks = [];
function record(id, status, detail) {
  const d = String(detail === undefined || detail === null ? '' : (typeof detail === 'string' ? detail : JSON.stringify(detail)));
  checks.push({ id, status, detail: d.length > 400 ? d.slice(0, 397) + '...' : d });
  console.log(`[${status}] ${id} - ${d.length > 400 ? d.slice(0, 397) + '...' : d}`);
}
function pass(id, detail) { record(id, 'PASS', detail); }
function fail(id, detail) { record(id, 'FAIL', detail); }
function warn(id, detail) { record(id, 'WARN', detail); }
function skip(id, detail) { record(id, 'SKIP', detail); }

async function fetchWithTimeout(url, options = {}, timeoutMs = 4000) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const res = await fetch(url, { ...options, signal: ctrl.signal });
    const text = await res.text();
    let body = null;
    try { body = JSON.parse(text); } catch { body = null; }
    return { ok: res.ok, status: res.status, headers: res.headers, text, body };
  } catch (e) {
    return { ok: false, status: 0, headers: new Headers(), text: String(e && e.message ? e.message : e), body: null };
  } finally {
    clearTimeout(timer);
  }
}

function isOk(r) {
  return r && r.body && (r.body.code === 0 || r.body.code === 200);
}

function signHeaders(method, urlPath, ts = String(Date.now()), nonce = crypto.randomBytes(8).toString('hex')) {
  const key = crypto.createHash('sha256').update(INTERNAL_SECRET, 'utf8').digest();
  const canonical = method.toUpperCase() + '\n' + urlPath + '\n' + ts + '\n' + nonce;
  const sign = crypto.createHmac('sha256', key).update(canonical, 'utf8').digest('hex');
  return { 'X-Internal-Token': `${ts}.${nonce}.${sign}`, 'X-Internal-Timestamp': ts };
}

async function internalGet(port, path) {
  const headers = signHeaders('GET', path);
  const r = await fetchWithTimeout(`http://127.0.0.1:${port}${path}`, { headers }, 4000);
  return { ...r, data: isOk(r) && r.body ? r.body.data : null };
}

function parseEnvFile(path) {
  const map = {};
  const content = fs.readFileSync(path, 'utf8').replace(/^\uFEFF/, '');
  for (const raw of content.split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith('#')) continue;
    const idx = line.indexOf('=');
    if (idx < 1) continue;
    const k = line.slice(0, idx).trim();
    let v = line.slice(idx + 1).trim();
    if (v.length >= 2 && ((v.startsWith('"') && v.endsWith('"')) || (v.startsWith("'") && v.endsWith("'")))) v = v.slice(1, -1);
    map[k] = v;
  }
  return map;
}

function psql(sql, db = PG.db) {
  if (!PG.password) return { ok: false, out: '', err: 'PGPASSWORD not provided', ms: 0 };
  const started = Date.now();
  const r = spawnSync(PSQL, ['-h', PG.host, '-p', PG.port, '-U', PG.user, '-d', db, '-v', 'ON_ERROR_STOP=1', '-qAt', '-c', sql], {
    env: { ...process.env, PGPASSWORD: PG.password, PGCLIENTENCODING: 'UTF8' },
    encoding: 'utf8',
    timeout: 15000
  });
  const ms = Date.now() - started;
  return { ok: r.status === 0, out: (r.stdout || '').trim(), err: (r.stderr || '').trim(), ms };
}

function checkEnvFile() {
  if (!ENV_FILE) {
    if (MODE === 'prod') fail('env.file', 'prod mode requires --env-file');
    else pass('env.file', 'no env file supplied (dev mode)');
    return {};
  }
  if (!fs.existsSync(ENV_FILE)) {
    fail('env.file', `env file not found: ${ENV_FILE}`);
    return {};
  }
  const env = parseEnvFile(ENV_FILE);
  const count = Object.keys(env).length;
  if (MODE !== 'prod') {
    pass('env.file', `parsed ${count} keys from ${ENV_FILE} (dev mode, prod checks skipped)`);
    return env;
  }

  const groups = {
    'env.required.db': ['PG_HOST', 'PG_PORT', 'PG_DB', 'PG_USER', 'PG_PASSWORD', 'REDIS_HOST', 'REDIS_PORT', 'REDIS_PASSWORD', 'CACHE_TYPE'],
    'env.required.security': ['JWT_SECRET', 'AES_SECRET', 'HMAC_SECRET', 'BOSS_INTERNAL_SECRET', 'BOSS_INTERNAL_AUTH_ENABLED'],
    'env.required.channels': ['SMS_MOCK', 'CAPTCHA_REQUIRED', 'NTC_SMS_PROVIDER', 'NTC_SMS_MOCK', 'NTC_PUSH_PROVIDER', 'NTC_PUSH_MOCK', 'FILE_STORAGE_PROVIDER', 'PAY_MOCK_ENABLED', 'SMS_HTTP_URL', 'SMS_HTTP_API_KEY', 'SMS_HTTP_SIGN_SECRET', 'UNIPUSH_APP_ID', 'UNIPUSH_APP_KEY', 'UNIPUSH_MASTER_SECRET', 'FILE_HTTP_ENDPOINT', 'FILE_HTTP_API_KEY', 'FILE_HTTP_SIGN_SECRET', 'PAY_GATEWAY_URL', 'PAY_GATEWAY_APP_ID', 'PAY_GATEWAY_SECRET'],
    'env.required.routes': ['CORS_ORIGINS', 'FILE_PUBLIC_BASE', 'FILE_BASE_URL', 'AUTH_URI', 'USER_URI', 'JOB_URI', 'SEARCH_URI', 'RESUME_URI', 'APPLICATION_URI', 'IM_URI', 'NOTIFICATION_URI', 'PAYMENT_URI', 'ADMIN_URI', 'FILE_URI']
  };
  for (const [id, keys] of Object.entries(groups)) {
    const missing = keys.filter(k => !env[k] || !env[k].trim());
    if (missing.length) fail(id, 'missing/empty: ' + missing.join(','));
    else pass(id, `${keys.length} keys present`);
  }

  const secretKeys = ['JWT_SECRET', 'AES_SECRET', 'HMAC_SECRET', 'BOSS_INTERNAL_SECRET', 'PG_PASSWORD', 'REDIS_PASSWORD',
    'SMS_HTTP_API_KEY', 'SMS_HTTP_SIGN_SECRET', 'UNIPUSH_APP_KEY', 'UNIPUSH_MASTER_SECRET', 'FILE_HTTP_API_KEY',
    'FILE_HTTP_SIGN_SECRET', 'PAY_GATEWAY_APP_ID', 'PAY_GATEWAY_SECRET'];
  const weakRe = /CHANGE_ME|please-change|boss123456|1qaz2wsx|admin@123|example/i;
  const weak = [];
  for (const k of secretKeys) {
    const v = env[k] || '';
    if (!v) continue;
    if (weakRe.test(v)) weak.push(`${k}=placeholder`);
    else if (['JWT_SECRET', 'AES_SECRET', 'HMAC_SECRET', 'BOSS_INTERNAL_SECRET'].includes(k) && v.length < 32) weak.push(`${k}=too_short(${v.length})`);
  }
  if (weak.length) fail('env.secrets', weak.join(', '));
  else pass('env.secrets', 'secrets replaced and strong length');

  const expected = [
    ['SMS_MOCK', 'false'], ['NTC_SMS_MOCK', 'false'], ['NTC_PUSH_MOCK', 'false'], ['PAY_MOCK_ENABLED', 'false'],
    ['CAPTCHA_REQUIRED', 'true'], ['JOB_AUTO_AUDIT', 'false'], ['JOB_AUTO_COMPANY', 'false'], ['CACHE_TYPE', 'redis'],
    ['REDIS_HEALTH', 'true'], ['BOSS_INTERNAL_AUTH_ENABLED', 'true'], ['FILE_STORAGE_PROVIDER', 'http'],
    ['NTC_SMS_PROVIDER', 'http'], ['NTC_PUSH_PROVIDER', 'unipush']
  ];
  const badFlags = expected.filter(([k, v]) => (env[k] || '').toLowerCase() !== v).map(([k, v]) => `${k}=${env[k] || '<empty>'} (want ${v})`);
  if ((env.NTC_SMS_FALLBACK_PROVIDER || '').toLowerCase() === 'mock') badFlags.push('NTC_SMS_FALLBACK_PROVIDER=mock (must be empty/non-mock in prod)');
  if (badFlags.length) fail('env.mock_off', badFlags.join(', '));
  else pass('env.mock_off', 'mock/captcha/auto-audit/cache/channel flags match production profile');

  const cors = env.CORS_ORIGINS || '';
  if (!cors || /localhost|127\.0\.0\.1/i.test(cors)) fail('env.cors', `CORS_ORIGINS must not contain localhost/127.0.0.1: ${cors}`);
  else pass('env.cors', cors);

  const urlKeys = Object.keys(env).filter(k => /(_URI|_URL|_BASE|_ENDPOINT)$/.test(k));
  const localUrls = urlKeys.filter(k => /localhost|127\.0\.0\.1/i.test(env[k] || '')).map(k => `${k}=${env[k]}`);
  if (localUrls.length) fail('env.no_localhost_urls', localUrls.join(', '));
  else pass('env.no_localhost_urls', `${urlKeys.length} URLs use non-local hosts`);

  const payChannels = ['PAY_WECHAT_ENABLED', 'PAY_ALIPAY_ENABLED', 'PAY_OFFLINE_ENABLED'].filter(k => (env[k] || '').toLowerCase() === 'true');
  if (payChannels.length === 0) fail('env.pay_channels', 'no real payment channel enabled (PAY_WECHAT_ENABLED/PAY_ALIPAY_ENABLED/PAY_OFFLINE_ENABLED)');
  else pass('env.pay_channels', 'enabled: ' + payChannels.join(', '));

  return env;
}

async function checkServices() {
  const upMap = {};
  for (const svc of SERVICES) {
    const short = svc.name.replace(/^boss-/, '');
    const r = await fetchWithTimeout(`http://127.0.0.1:${svc.port}/actuator/health`, {}, 3000);
    const isUp = r.status === 200 && r.body && r.body.status === 'UP';
    upMap[short] = isUp;
    if (isUp) pass(`service.${short}`, `port=${svc.port} health=UP`);
    else if (MODE === 'dev' && ALLOW_STOPPED.has(short)) warn(`service.${short}`, `port=${svc.port} skipped (allowed stopped in dev)`);
    else fail(`service.${short}`, `port=${svc.port} health=${r.status === 200 && r.body ? r.body.status : 'DOWN/timeout'}`);
  }
  return upMap;
}

async function checkGatewayEdge() {
  const r = await fetchWithTimeout(`${BASE}/api/job/v1/jobs?pageNum=1&pageSize=1`, { headers: { 'X-Client': 'web' } }, 5000);
  const apiOk = r.status === 200 && isOk(r);
  const missing = [];
  const want = {
    'x-content-type-options': 'nosniff',
    'x-frame-options': 'DENY',
    'referrer-policy': 'no-referrer'
  };
  for (const [h, v] of Object.entries(want)) {
    if ((r.headers.get(h) || '').toLowerCase() !== v.toLowerCase()) missing.push(h);
  }
  const csp = r.headers.get('content-security-policy') || '';
  if (!csp.includes("default-src 'none'") || !csp.includes("frame-ancestors 'none'")) missing.push('content-security-policy');
  const pp = r.headers.get('permissions-policy') || '';
  if (!pp.includes('camera=()')) missing.push('permissions-policy');
  if (r.headers.get('x-trace-id') === null) { /* optional, not a failure */ }
  if (!apiOk) fail('gateway.public_api', `GET /api/job/v1/jobs status=${r.status} body=${(r.text || '').slice(0, 120)}`);
  else pass('gateway.public_api', 'GET /api/job/v1/jobs 200 with success code');
  if (missing.length) fail('gateway.security_headers', 'missing=' + missing.join(','));
  else pass('gateway.security_headers', 'nosniff/deny/no-referrer/csp/permissions-policy present');
}

function checkDatabase() {
  const ping = psql('SELECT 1');
  if (!ping.ok) { fail('db.connect', `psql failed: ${ping.err || 'unknown'}`); return; }
  pass('db.connect', `host=${PG.host}:${PG.port} db=${PG.db} ${ping.ms}ms`);

  const list = psql("SELECT table_schema || '.' || table_name FROM information_schema.tables WHERE table_schema LIKE 'boss\\_%' AND table_type='BASE TABLE' ORDER BY 1");
  if (!list.ok) { fail('db.schema', `table list failed: ${list.err}`); }
  else {
    const existing = new Set(list.out.split(/\r?\n/).map(s => s.trim()).filter(Boolean));
    const missing = REQUIRED_TABLES.filter(t => !existing.has(t));
    if (missing.length) fail('db.schema', `boss_* tables=${existing.size}, missing required=${missing.join(',')}`);
    else pass('db.schema', `boss_* tables=${existing.size}, all ${REQUIRED_TABLES.length} required tables present`);
  }

  const pwd = psql("SELECT CASE WHEN password = crypt('Admin@123', password) THEN 't' WHEN password IS NULL THEN 'n' ELSE 'f' END FROM boss_ops.sys_admin WHERE username='admin'");
  if (!pwd.ok) warn('db.admin_password', `cannot evaluate: ${pwd.err}`);
  else if (pwd.out === 't') {
    if (MODE === 'prod') fail('db.admin_password', '默认管理员密码 admin/Admin@123 未修改');
    else warn('db.admin_password', '默认管理员密码 admin/Admin@123 仍在使用（生产上线前必须修改）');
  } else if (pwd.out === 'f' || pwd.out === 'n') pass('db.admin_password', '管理员默认密码已修改');
  else warn('db.admin_password', `unexpected result: ${pwd.out}`);
}

function checkDisk() {
  try {
    const st = fs.statfsSync(DISK_PATH);
    const freeGb = Number(st.bavail) * Number(st.bsize) / 1073741824;
    const detail = `path=${DISK_PATH} free=${freeGb.toFixed(2)}GB threshold=${MIN_FREE_GB}GB`;
    if (freeGb < MIN_FREE_GB) fail('disk.free_space', detail);
    else pass('disk.free_space', detail);
  } catch (e) {
    fail('disk.free_space', `statfs failed: ${e.message}`);
  }
}

async function checkChannels(upMap) {
  const notifUp = upMap.notification;
  const fileUp = upMap.file;
  const payUp = upMap.payment;

  if (!notifUp) skip('channel.notification', 'boss-notification is down; channel check skipped');
  else {
    const r = await internalGet(8088, '/internal/v1/channels/status');
    const d = r.data;
    if (!d || !d.sms || !d.push) fail('channel.notification', `status request failed: http=${r.status} body=${(r.text || '').slice(0, 120)}`);
    else if (MODE !== 'prod') {
      pass('channel.notification', `sms.provider=${d.sms.provider} fallback=${d.sms.fallbackProvider || '<none>'} push.provider=${d.push.provider} (dev defaults accepted)`);
    } else {
      const smsHttp = (d.sms.channels || []).some(c => c.name === 'http' && c.configured === true);
      const smsOk = d.sms.provider === 'http' && d.sms.enabled === true && smsHttp && (d.sms.fallbackProvider || '') !== 'mock';
      if (smsOk) pass('channel.notification.sms', 'provider=http enabled configured=true, no mock fallback');
      else fail('channel.notification.sms', `sms=${JSON.stringify(d.sms)}`);
      const pushUni = (d.push.channels || []).some(c => c.name === 'unipush' && c.configured === true);
      const pushOk = d.push.provider === 'unipush' && d.push.enabled === true && pushUni && (d.push.fallbackProvider || '') !== 'mock';
      if (pushOk) pass('channel.notification.push', 'provider=unipush enabled configured=true, no mock fallback');
      else fail('channel.notification.push', `push=${JSON.stringify(d.push)}`);
    }
  }

  if (!fileUp) skip('channel.file', 'boss-file is down; channel check skipped');
  else {
    const r = await internalGet(8091, '/internal/v1/channels/status');
    const st = r.data && r.data.storage;
    if (!st) fail('channel.file', `status request failed: http=${r.status} body=${(r.text || '').slice(0, 120)}`);
    else if (MODE !== 'prod') {
      const httpCh = (st.channels || []).find(c => c.name === 'http');
      pass('channel.file', `storage.provider=${st.provider} http.configured=${httpCh ? httpCh.configured : 'n/a'} (dev defaults accepted)`);
    } else {
      const httpOk = (st.channels || []).some(c => c.name === 'http' && c.configured === true);
      if (st.provider === 'http' && httpOk) pass('channel.file', 'storage.provider=http configured=true');
      else fail('channel.file', `storage=${JSON.stringify(st)}`);
    }
  }

  if (!payUp) skip('channel.payment', 'boss-payment is down; channel check skipped');
  else {
    const r = await internalGet(8089, '/internal/v1/channels/status');
    const d = r.data;
    if (!d || !d.mock) fail('channel.payment', `status request failed: http=${r.status} body=${(r.text || '').slice(0, 120)}`);
    else if (MODE !== 'prod') {
      const chans = ['wechat', 'alipay', 'offline'].map(k => `${k}=${d[k] ? d[k].enabled : '?'}`).join(' ');
      pass('channel.payment', `mock.enabled=${d.mock.enabled} ${chans} (dev defaults accepted)`);
    } else {
      if (d.mock.enabled === false) pass('channel.payment.mock_disabled', 'payment mock disabled');
      else fail('channel.payment.mock_disabled', `mock.enabled=${d.mock.enabled}`);
      const real = ['wechat', 'alipay', 'offline'].filter(k => d[k] && d[k].enabled === true && d[k].configured === true);
      if (real.length > 0) pass('channel.payment.real_channel', 'enabled+configured: ' + real.join(', '));
      else fail('channel.payment.real_channel', `no real channel enabled+configured: wechat=${JSON.stringify(d.wechat)} alipay=${JSON.stringify(d.alipay)} offline=${JSON.stringify(d.offline)}`);
    }
  }
}

function writeReport(summary) {
  if (REPORT_PATH) {
    const lines = [];
    lines.push(`# BossAI 上线检查报告（mode=${MODE}）`);
    lines.push('');
    lines.push(`- 生成时间：${new Date().toISOString()}`);
    lines.push(`- 网关地址：${BASE}`);
    lines.push(`- 结果：**${summary.fail > 0 ? '未通过' : '通过'}**（PASS ${summary.pass} / WARN ${summary.warn} / FAIL ${summary.fail} / SKIP ${summary.skip}）`);
    if (ENV_FILE) lines.push(`- 环境变量文件：\`${ENV_FILE}\``);
    lines.push('');
    lines.push('| 检查项 | 结果 | 说明 |');
    lines.push('| --- | --- | --- |');
    for (const c of checks) {
      const detail = String(c.detail || '').replace(/\|/g, '\\|').replace(/\r?\n/g, ' ');
      lines.push(`| ${c.id} | ${c.status} | ${detail} |`);
    }
    lines.push('');
    fs.writeFileSync(REPORT_PATH, lines.join('\n'), 'utf8');
    console.log(`REPORT_WRITTEN ${REPORT_PATH}`);
  }
  if (JSON_OUT) {
    fs.writeFileSync(JSON_OUT, JSON.stringify({ mode: MODE, base: BASE, generatedAt: new Date().toISOString(), summary, checks }, null, 2), 'utf8');
    console.log(`JSON_WRITTEN ${JSON_OUT}`);
  }
}

async function main() {
  console.log(`OPS_CHECK start mode=${MODE} base=${BASE}`);
  checkEnvFile();
  const upMap = await checkServices();
  await checkGatewayEdge();
  checkDatabase();
  checkDisk();
  await checkChannels(upMap);

  const summary = { pass: 0, warn: 0, fail: 0, skip: 0 };
  for (const c of checks) summary[c.status.toLowerCase()] += 1;
  writeReport(summary);
  console.log(`OPS_CHECK mode=${MODE} result=${summary.fail > 0 ? 'FAIL' : 'PASS'} pass=${summary.pass} warn=${summary.warn} fail=${summary.fail} skip=${summary.skip}`);
  process.exit(summary.fail > 0 ? 1 : 0);
}

main().catch(e => {
  console.error('OPS_CHECK_CRASH', e && e.stack ? e.stack : e);
  process.exit(2);
});
