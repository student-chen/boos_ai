#!/usr/bin/env node
// BossAI Prometheus metrics exporter.
// Scrapes each service's Spring Boot Actuator /actuator/health and key /actuator/metrics gauges
// and exposes them in Prometheus text format on OPS_EXPORTER_PORT (default 9190).
// NOTE: services must expose the `metrics` actuator endpoint, e.g. env
//       MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,info,metrics
import http from 'node:http';

const DEFAULT_SERVICES = [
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

function parseServices(raw) {
  if (!raw || !raw.trim()) return DEFAULT_SERVICES;
  const s = raw.trim();
  if (s.startsWith('[')) {
    const arr = JSON.parse(s);
    return arr.map(x => ({ name: String(x.name), port: Number(x.port) }));
  }
  return s.split(',').map(part => {
    const [name, port] = part.trim().split(':');
    return { name: name.trim(), port: Number(port) };
  }).filter(x => x.name && Number.isFinite(x.port));
}

const SERVICES = parseServices(process.env.OPS_SERVICES);
const HOST = process.env.OPS_EXPORTER_HOST || '127.0.0.1';
const PORT = Number(process.env.OPS_EXPORTER_PORT || 9190);
const CACHE_MS = Number(process.env.OPS_EXPORTER_CACHE_MS || 10000);
const TIMEOUT_MS = Number(process.env.OPS_EXPORTER_TIMEOUT_MS || 2500);

async function fetchJson(url) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), TIMEOUT_MS);
  try {
    const res = await fetch(url, { signal: ctrl.signal });
    if (!res.ok) return { ok: false, status: res.status, body: null };
    const text = await res.text();
    let body = null;
    try { body = JSON.parse(text); } catch { body = null; }
    return { ok: true, status: res.status, body };
  } catch (e) {
    return { ok: false, status: 0, body: null };
  } finally {
    clearTimeout(timer);
  }
}

async function metricValue(port, name, tag) {
  const q = tag ? `?tag=${encodeURIComponent(tag)}` : '';
  const r = await fetchJson(`http://127.0.0.1:${port}/actuator/metrics/${encodeURIComponent(name)}${q}`);
  if (!r.ok || !r.body || !Array.isArray(r.body.measurements)) return null;
  const m = r.body.measurements.find(x => x && x.statistic === 'VALUE') || r.body.measurements[0];
  const v = m ? Number(m.value) : NaN;
  return Number.isFinite(v) ? v : null;
}

function esc(v) {
  return String(v).replace(/\\/g, '\\\\').replace(/"/g, '\\"').replace(/\n/g, '\\n');
}

function num(v) {
  if (!Number.isFinite(v)) return '0';
  if (Number.isInteger(v)) return String(v);
  return String(Number(v.toPrecision(6)));
}

async function scrapeService(svc) {
  const out = { name: svc.name, port: svc.port, up: 0, metricsExposed: 0, values: {} };
  const health = await fetchJson(`http://127.0.0.1:${svc.port}/actuator/health`);
  if (!health.ok || !health.body || health.body.status !== 'UP') return out;
  out.up = 1;

  const list = await fetchJson(`http://127.0.0.1:${svc.port}/actuator/metrics`);
  if (!list.ok || !list.body || !Array.isArray(list.body.names)) return out;
  out.metricsExposed = 1;

  const defs = [
    ['heapUsed', 'jvm.memory.used', 'area:heap'],
    ['heapMax', 'jvm.memory.max', 'area:heap'],
    ['heapCommitted', 'jvm.memory.committed', 'area:heap'],
    ['threadsLive', 'jvm.threads.live', null],
    ['processCpu', 'process.cpu.usage', null],
    ['systemCpu', 'system.cpu.usage', null],
    ['hikariActive', 'hikaricp.connections.active', null]
  ];
  const results = await Promise.all(defs.map(([key, metric, tag]) => metricValue(svc.port, metric, tag)));
  defs.forEach(([key], i) => {
    if (results[i] !== null) out.values[key] = results[i];
  });
  return out;
}

let cache = { at: 0, text: '' };

function render(results, durationSec) {
  const nowSec = Date.now() / 1000;
  const lines = [];
  const addHead = (name, help, type) => {
    lines.push(`# HELP ${name} ${help}`);
    lines.push(`# TYPE ${name} ${type}`);
  };
  const labels = (r, extra) => `service="${esc(r.name)}",port="${r.port}"${extra ? ',' + extra : ''}`;
  let upCount = 0;

  addHead('boss_up', 'Whether the BossAI service actuator health endpoint reports UP (1) or not (0).', 'gauge');
  for (const r of results) lines.push(`boss_up{${labels(r)}} ${r.up}`);
  addHead('boss_metrics_exposed', 'Whether the service exposes the actuator metrics endpoint (1) or not (0).', 'gauge');
  for (const r of results) lines.push(`boss_metrics_exposed{${labels(r)}} ${r.metricsExposed}`);

  addHead('boss_jvm_heap_used_bytes', 'JVM heap memory used in bytes.', 'gauge');
  for (const r of results) if (r.values.heapUsed !== undefined) lines.push(`boss_jvm_heap_used_bytes{${labels(r)}} ${num(r.values.heapUsed)}`);
  addHead('boss_jvm_heap_max_bytes', 'JVM heap memory max in bytes.', 'gauge');
  for (const r of results) if (r.values.heapMax !== undefined) lines.push(`boss_jvm_heap_max_bytes{${labels(r)}} ${num(r.values.heapMax)}`);
  addHead('boss_jvm_heap_committed_bytes', 'JVM heap memory committed in bytes.', 'gauge');
  for (const r of results) if (r.values.heapCommitted !== undefined) lines.push(`boss_jvm_heap_committed_bytes{${labels(r)}} ${num(r.values.heapCommitted)}`);
  addHead('boss_jvm_heap_used_ratio', 'JVM heap used / max ratio (0-1).', 'gauge');
  for (const r of results) {
    if (r.values.heapUsed !== undefined && r.values.heapMax !== undefined && r.values.heapMax > 0) {
      lines.push(`boss_jvm_heap_used_ratio{${labels(r)}} ${num(r.values.heapUsed / r.values.heapMax)}`);
    }
  }
  addHead('boss_jvm_threads_live', 'Live JVM thread count.', 'gauge');
  for (const r of results) if (r.values.threadsLive !== undefined) lines.push(`boss_jvm_threads_live{${labels(r)}} ${num(r.values.threadsLive)}`);
  addHead('boss_process_cpu_usage', 'Recent CPU usage for the JVM process (0-1).', 'gauge');
  for (const r of results) if (r.values.processCpu !== undefined) lines.push(`boss_process_cpu_usage{${labels(r)}} ${num(r.values.processCpu)}`);
  addHead('boss_system_cpu_usage', 'Recent CPU usage for the whole system (0-1).', 'gauge');
  for (const r of results) if (r.values.systemCpu !== undefined) lines.push(`boss_system_cpu_usage{${labels(r)}} ${num(r.values.systemCpu)}`);
  addHead('boss_hikaricp_connections_active', 'Active HikariCP connections.', 'gauge');
  for (const r of results) if (r.values.hikariActive !== undefined) lines.push(`boss_hikaricp_connections_active{${labels(r)}} ${num(r.values.hikariActive)}`);

  for (const r of results) upCount += r.up;
  addHead('boss_exporter_services_total', 'Number of configured BossAI services.', 'gauge');
  lines.push(`boss_exporter_services_total ${results.length}`);
  addHead('boss_exporter_services_up', 'Number of BossAI services reporting UP.', 'gauge');
  lines.push(`boss_exporter_services_up ${upCount}`);
  addHead('boss_exporter_scrape_duration_seconds', 'Duration of the last scrape across all services.', 'gauge');
  lines.push(`boss_exporter_scrape_duration_seconds ${num(durationSec)}`);
  addHead('boss_exporter_scrape_timestamp_seconds', 'Unix timestamp of the last scrape.', 'gauge');
  lines.push(`boss_exporter_scrape_timestamp_seconds ${num(nowSec)}`);
  return lines.join('\n') + '\n';
}

async function scrapeAll() {
  const started = Date.now();
  const results = await Promise.all(SERVICES.map(scrapeService));
  const durationSec = (Date.now() - started) / 1000;
  return { text: render(results, durationSec), results, durationSec };
}

async function getMetricsText() {
  const now = Date.now();
  if (cache.text && now - cache.at < CACHE_MS) return cache.text;
  const fresh = await scrapeAll();
  cache = { at: now, text: fresh.text, results: fresh.results };
  return fresh.text;
}

const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url, `http://${HOST}:${PORT}`);
    if (url.pathname === '/metrics') {
      const text = await getMetricsText();
      res.writeHead(200, { 'Content-Type': 'text/plain; version=0.0.4; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(text);
      return;
    }
    if (url.pathname === '/healthz') {
      const body = JSON.stringify({ status: 'ok', services: SERVICES.length, cacheAgeMs: cache.at ? Date.now() - cache.at : null });
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(body);
      return;
    }
    res.writeHead(404, { 'Content-Type': 'text/plain' });
    res.end('not found; use /metrics or /healthz\n');
  } catch (e) {
    res.writeHead(500, { 'Content-Type': 'text/plain' });
    res.end('exporter error: ' + (e && e.message ? e.message : String(e)) + '\n');
  }
});

server.listen(PORT, HOST, () => {
  console.log(`METRICS_EXPORTER_READY http://${HOST}:${PORT}/metrics services=${SERVICES.length}`);
});

process.on('SIGINT', () => server.close(() => process.exit(0)));
process.on('SIGTERM', () => server.close(() => process.exit(0)));
