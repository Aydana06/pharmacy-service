const fs = require('fs');
const path = require('path');

const INPUT = process.argv[2] || 'k6-results.json';
const OUTPUT = 'k6-report.html';

if (!fs.existsSync(INPUT)) {
  console.error('File not found: ' + INPUT);
  process.exit(1);
}

console.log('Parsing ' + INPUT + ' ...');

const latency = {};
const errors  = {};
const durations = [];
let totalRequests = 0;
let startTs = null, endTs = null;

const lines = fs.readFileSync(INPUT, 'utf8').split('\n');

for (const line of lines) {
  if (!line.trim()) continue;
  let row;
  try { row = JSON.parse(line); } catch(e) { continue; }

  if (row.type !== 'Point') continue;

  const metric = row.metric || '';
  const val    = (row.data && row.data.value) || 0;
  const ts     = (row.data && row.data.time) || '';
  const tags   = (row.data && row.data.tags) || {};
  const ep     = tags.endpoint || 'overall';

  if (ts) { if (!startTs) startTs = ts; endTs = ts; }

  if (metric === 'http_req_duration') {
    if (!latency[ep]) latency[ep] = [];
    latency[ep].push(val);
    durations.push(val);
    totalRequests++;
  }

  if (metric === 'http_req_failed') {
    if (!errors[ep]) errors[ep] = [0, 0];
    errors[ep][1]++;
    if (val === 1) errors[ep][0]++;
  }
}

if (!durations.length) {
  console.error('No data found. Run k6 with: --out json=k6-results.json');
  process.exit(1);
}

function pct(arr, p) {
  const s = arr.slice().sort((a,b) => a-b);
  const idx = Math.min(Math.floor(s.length * p / 100), s.length - 1);
  return Math.round(s[idx] * 10) / 10;
}

function avg(arr) {
  return Math.round(arr.reduce((a,b) => a+b, 0) / arr.length * 10) / 10;
}

function stats(arr) {
  return {
    count: arr.length,
    min:   Math.round(Math.min(...arr)),
    avg:   avg(arr),
    p50:   pct(arr, 50),
    p90:   pct(arr, 90),
    p95:   pct(arr, 95),
    p99:   pct(arr, 99),
    max:   Math.round(Math.max(...arr)),
  };
}

let testDurationS = 1;
try {
  const t0 = new Date(startTs), t1 = new Date(endTs);
  testDurationS = Math.max((t1 - t0) / 1000, 1);
} catch(e) {}

const throughput = Math.round(totalRequests / testDurationS * 10) / 10;
const overall    = stats(durations);

let totalFail = 0, totalErrReqs = 0;
for (const k of Object.keys(errors)) {
  totalFail    += errors[k][0];
  totalErrReqs += errors[k][1];
}
const errorPct = totalErrReqs ? Math.round(totalFail / totalErrReqs * 1000) / 10 : 0;

const ENDPOINTS = ['login', 'medicines', 'stock', 'consumption'];

function col(val, low, high) {
  if (val <= low) return '#3fb950';
  if (val <= high) return '#d29922';
  return '#f85149';
}

let epRows = '';
let epCards = '';
for (const ep of ENDPOINTS) {
  if (!latency[ep]) continue;
  const s   = stats(latency[ep]);
  const err = errors[ep] || [0, 1];
  const errP = Math.round(err[0] / Math.max(err[1], 1) * 1000) / 10;
  const rps  = Math.round(s.count / testDurationS * 10) / 10;
  const sloOk = s.p95 < 500 && errP < 1;

  epRows += `<tr>
    <td style="padding:10px 14px;font-weight:600;color:#58a6ff;">${ep}</td>
    <td style="padding:10px 14px;text-align:right;">${s.count.toLocaleString()}</td>
    <td style="padding:10px 14px;text-align:right;">${rps}</td>
    <td style="padding:10px 14px;text-align:right;">${s.min}</td>
    <td style="padding:10px 14px;text-align:right;">${s.avg}</td>
    <td style="padding:10px 14px;text-align:right;">${s.p50}</td>
    <td style="padding:10px 14px;text-align:right;">${s.p90}</td>
    <td style="padding:10px 14px;text-align:right;color:${col(s.p95,300,500)};font-weight:700;">${s.p95}</td>
    <td style="padding:10px 14px;text-align:right;color:${col(s.p99,600,1000)};">${s.p99}</td>
    <td style="padding:10px 14px;text-align:right;">${s.max}</td>
    <td style="padding:10px 14px;text-align:right;color:${col(errP,0.5,1)};font-weight:700;">${errP}%</td>
    <td style="padding:10px 14px;text-align:center;">
      <span style="font-size:.7rem;padding:3px 10px;border-radius:12px;font-weight:700;background:${sloOk?'#1a3a2a':'#3a1a1a'};color:${sloOk?'#3fb950':'#f85149'};">${sloOk?'✓ PASS':'✗ FAIL'}</span>
    </td>
  </tr>`;
}

const now = new Date().toLocaleString('mn-MN');

const html = `<!DOCTYPE html>
<html lang="mn">
<head>
<meta charset="UTF-8">
<title>Pharmacy – Performance Report</title>
<style>
:root{--bg:#0d1117;--card:#161b22;--border:#30363d;--text:#e6edf3;--muted:#8b949e}
*{box-sizing:border-box;margin:0;padding:0}
body{background:var(--bg);color:var(--text);font-family:'Courier New',monospace;padding:32px;min-height:100vh}
h1{font-size:1.5rem;color:#58a6ff;margin-bottom:4px}
.sub{color:var(--muted);font-size:.82rem;margin-bottom:28px}
.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:14px;margin-bottom:28px}
.card{background:var(--card);border:1px solid var(--border);border-radius:8px;padding:16px 18px}
.card .lbl{font-size:.68rem;color:var(--muted);text-transform:uppercase;letter-spacing:.08em;margin-bottom:6px}
.card .val{font-size:1.8rem;font-weight:700;line-height:1}
.card .unit{font-size:.7rem;color:var(--muted);margin-top:4px}
h2{font-size:.75rem;color:var(--muted);text-transform:uppercase;letter-spacing:.1em;margin-bottom:10px}
.tbl-wrap{overflow-x:auto;background:var(--card);border:1px solid var(--border);border-radius:8px;margin-bottom:28px}
table{width:100%;border-collapse:collapse;font-size:.8rem}
th{background:#0d1117;padding:9px 14px;text-align:right;color:var(--muted);font-weight:600;white-space:nowrap;border-bottom:1px solid var(--border)}
th:first-child{text-align:left}
td{border-bottom:1px solid #21262d}
tr:last-child td{border-bottom:none}
.alert{background:#3a1a1a;border:1px solid #f85149;border-radius:8px;padding:14px 18px;margin-bottom:28px;color:#f85149;font-size:.85rem}
</style>
</head>
<body>
<h1>⚡ Pharmacy Service — Гүйцэтгэлийн Тайлан</h1>
<p class="sub">Үүсгэсэн: ${now} &nbsp;|&nbsp; Нийт хугацаа: ${Math.round(testDurationS)}s &nbsp;|&nbsp; Tool: k6</p>

${errorPct >= 1 ? `<div class="alert">⚠️ Анхааруулга: Нийт алдааны хувь ${errorPct}% — SLO хязгаар (1%)-аас давсан байна. Login endpoint-ийг шалгана уу.</div>` : ''}

<div class="cards">
  <div class="card"><div class="lbl">Нийт хүсэлт</div><div class="val" style="color:#58a6ff">${totalRequests.toLocaleString()}</div><div class="unit">requests</div></div>
  <div class="card"><div class="lbl">Throughput</div><div class="val" style="color:#3fb950">${throughput}</div><div class="unit">req/s</div></div>
  <div class="card"><div class="lbl">Avg latency</div><div class="val" style="color:${col(overall.avg,200,400)}">${overall.avg}</div><div class="unit">ms</div></div>
  <div class="card"><div class="lbl">p50 latency</div><div class="val" style="color:${col(overall.p50,150,300)}">${overall.p50}</div><div class="unit">ms (медиан)</div></div>
  <div class="card"><div class="lbl">p95 latency</div><div class="val" style="color:${col(overall.p95,300,500)}">${overall.p95}</div><div class="unit">ms (SLO &lt;500ms)</div></div>
  <div class="card"><div class="lbl">p99 latency</div><div class="val" style="color:${col(overall.p99,600,1000)}">${overall.p99}</div><div class="unit">ms</div></div>
  <div class="card"><div class="lbl">Max latency</div><div class="val" style="color:${col(overall.max,500,1000)}">${overall.max}</div><div class="unit">ms</div></div>
  <div class="card"><div class="lbl">Error rate</div><div class="val" style="color:${col(errorPct,0.5,1)}">${errorPct}%</div><div class="unit">SLO &lt;1%</div></div>
</div>

<h2>Endpoint-ийн дэлгэрэнгүй үзүүлэлт (ms)</h2>
<div class="tbl-wrap">
<table>
<thead><tr>
  <th>Endpoint</th><th>Requests</th><th>req/s</th>
  <th>Min</th><th>Avg</th><th>p50</th><th>p90</th>
  <th style="color:#d29922">p95 ⚑</th><th>p99</th><th>Max</th>
  <th>Errors</th><th>SLO</th>
</tr></thead>
<tbody>${epRows}</tbody>
</table>
</div>

<h2>Нийт latency хуваарилалт</h2>
<div class="tbl-wrap">
<table>
<thead><tr><th>Metric</th><th>Min</th><th>Avg</th><th>p50</th><th>p90</th><th style="color:#d29922">p95</th><th>p99</th><th>Max</th><th>Count</th></tr></thead>
<tbody><tr>
  <td style="padding:10px 14px;font-weight:600;color:#58a6ff;">http_req_duration</td>
  <td style="padding:10px 14px;text-align:right">${overall.min}</td>
  <td style="padding:10px 14px;text-align:right">${overall.avg}</td>
  <td style="padding:10px 14px;text-align:right">${overall.p50}</td>
  <td style="padding:10px 14px;text-align:right">${overall.p90}</td>
  <td style="padding:10px 14px;text-align:right;color:${col(overall.p95,300,500)};font-weight:700">${overall.p95}</td>
  <td style="padding:10px 14px;text-align:right;color:${col(overall.p99,600,1000)}">${overall.p99}</td>
  <td style="padding:10px 14px;text-align:right">${overall.max}</td>
  <td style="padding:10px 14px;text-align:right">${overall.count.toLocaleString()}</td>
</tr></tbody>
</table>
</div>
</body></html>`;

fs.writeFileSync(OUTPUT, html);
console.log('\n✅ Тайлан хадгалагдлаа → ' + OUTPUT);
console.log('\n─────────────────────────────────');
console.log('  Нийт хүсэлт : ' + totalRequests.toLocaleString());
console.log('  Throughput   : ' + throughput + ' req/s');
console.log('  Avg latency  : ' + overall.avg + ' ms');
console.log('  p95 latency  : ' + overall.p95 + ' ms');
console.log('  p99 latency  : ' + overall.p99 + ' ms');
console.log('  Error rate   : ' + errorPct + '%');
console.log('─────────────────────────────────\n');