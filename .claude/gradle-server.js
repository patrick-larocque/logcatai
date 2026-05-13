#!/usr/bin/env node
'use strict';

const http = require('http');
const { spawn } = require('child_process');
const path = require('path');

// ── CLI args ──────────────────────────────────────────────────────────────────
const args = process.argv.slice(2);
let task = null;
let port = 3000;
const extraArgs = [];

for (let i = 0; i < args.length; i++) {
  if (args[i] === '--task' && args[i + 1]) { task = args[++i]; }
  else if (args[i] === '--port' && args[i + 1]) { port = parseInt(args[++i], 10); }
  else { extraArgs.push(args[i]); }
}

if (!task) { console.error('Usage: node gradle-server.js --task <task> [--port <n>]'); process.exit(1); }

const projectRoot = path.resolve(__dirname, '..');
const MAX_LINES = 2000; // enough for a full cold assembleDebug

// ── State ─────────────────────────────────────────────────────────────────────
const state = {
  running: false,
  exitCode: null,
  startedAt: null,
  finishedAt: null,
  lines: [],
  clients: new Set(),
};
let activeChild = null;

// ── Helpers ───────────────────────────────────────────────────────────────────
function broadcast(event, data) {
  const msg = event ? `event: ${event}\ndata: ${data}\n\n` : `data: ${data}\n\n`;
  for (const res of state.clients) {
    try { res.write(msg); } catch (_) { state.clients.delete(res); }
  }
}

function pushLine(line) {
  state.lines.push(line);
  // splice(0,1) removes the oldest line; faster than shift() for large arrays
  if (state.lines.length > MAX_LINES) state.lines.splice(0, 1);
  broadcast(null, line);
}

function statusJson() {
  return JSON.stringify({
    task,
    running: state.running,
    exitCode: state.exitCode,
    startedAt: state.startedAt,
    finishedAt: state.finishedAt,
    lineCount: state.lines.length,
  });
}

// Returns a per-stream data handler with its own partial-line buffer.
// stdout and stderr must NOT share a buffer — interleaved chunks from both
// streams would stitch together into garbled lines.
function makeLineHandler() {
  let partial = '';
  return {
    onData(chunk) {
      const text = partial + chunk.toString();
      const lines = text.split('\n');
      partial = lines.pop();
      for (const line of lines) pushLine(line);
    },
    flush() {
      if (partial) { pushLine(partial); partial = ''; }
    },
  };
}

function finishBuild(exitCode) {
  activeChild = null;
  state.running = false;
  state.exitCode = exitCode;
  state.finishedAt = new Date().toISOString();
  broadcast('status', statusJson());
  broadcast('done', String(state.exitCode));
}

function runBuild(res) {
  if (state.running) {
    res.writeHead(409, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ ok: false, error: 'already running' }));
    return;
  }

  state.running = true;
  state.exitCode = null;
  state.startedAt = new Date().toISOString();
  state.finishedAt = null;
  state.lines = [];
  broadcast('status', statusJson());

  res.writeHead(200, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify({ ok: true }));

  // --console=plain: suppress ANSI/rich console so output is plain line-by-line text
  const child = spawn('./gradlew', [task, '--console=plain', ...extraArgs], {
    cwd: projectRoot,
    stdio: 'pipe',
    env: { ...process.env },
  });
  activeChild = child;

  const stdout = makeLineHandler();
  const stderr = makeLineHandler();
  child.stdout.on('data', (c) => stdout.onData(c));
  child.stderr.on('data', (c) => stderr.onData(c));

  // If gradlew is missing / not executable, spawn emits 'error' — without this
  // handler Node would crash the server and leave state.running stuck at true.
  child.on('error', (err) => {
    stdout.flush();
    stderr.flush();
    pushLine(`[server] spawn failed: ${err.message}`);
    finishBuild(-1);
  });

  child.on('close', (code) => {
    stdout.flush();
    stderr.flush();
    finishBuild(code ?? -1);
  });
}

// ── HTML dashboard ────────────────────────────────────────────────────────────
function dashboardHtml() {
  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>gradle: ${task}</title>
<style>
  *, *::before, *::after { box-sizing: border-box; margin: 0; padding: 0; }
  body { font-family: ui-monospace, monospace; background: #0d1117; color: #e6edf3;
         display: flex; flex-direction: column; height: 100dvh; padding: 12px; gap: 10px; }
  header { display: flex; align-items: center; gap: 12px; flex-shrink: 0; }
  h1 { font-size: 14px; font-weight: 600; }
  #badge { font-size: 11px; font-weight: 700; padding: 2px 8px; border-radius: 20px;
           background: #30363d; color: #8b949e; letter-spacing: .04em; }
  #badge.running { background: #9e6a03; color: #e3b341; }
  #badge.passed  { background: #0f5132; color: #3fb950; }
  #badge.failed  { background: #67060c; color: #f85149; }
  button { margin-left: auto; padding: 5px 14px; font-size: 12px; font-weight: 600;
           border: none; border-radius: 6px; background: #238636; color: #fff;
           cursor: pointer; transition: opacity .15s; }
  button:disabled { opacity: .45; cursor: default; }
  #log { flex: 1; overflow-y: auto; background: #161b22; border: 1px solid #30363d;
         border-radius: 6px; padding: 10px; font-size: 12px; line-height: 1.6;
         white-space: pre-wrap; word-break: break-all; }
</style>
</head>
<body>
<header>
  <h1>./gradlew ${task}</h1>
  <span id="badge">idle</span>
  <button id="btn" onclick="run()">&#9654; Run</button>
</header>
<div id="log"></div>
<script>
  const log = document.getElementById('log');
  const badge = document.getElementById('badge');
  const btn = document.getElementById('btn');
  let autoScroll = true;

  log.addEventListener('scroll', () => {
    autoScroll = log.scrollHeight - log.scrollTop - log.clientHeight < 40;
  });

  // Use DOM append instead of textContent+= to avoid O(n²) string growth on large builds
  function append(line) {
    log.appendChild(document.createTextNode(line + '\\n'));
    if (autoScroll) log.scrollTop = log.scrollHeight;
  }

  function setStatus(s) {
    badge.textContent = s.running ? 'running'
      : s.exitCode === null ? 'idle'
      : s.exitCode === 0    ? 'passed (' + s.exitCode + ')'
      :                       'failed (' + s.exitCode + ')';
    badge.className = s.running ? 'running'
      : s.exitCode === null ? ''
      : s.exitCode === 0    ? 'passed' : 'failed';
    btn.disabled = s.running;
  }

  function run() {
    btn.disabled = true;
    log.textContent = '';
    autoScroll = true;
    fetch('/run', { method: 'POST' }).catch(() => { btn.disabled = false; });
  }

  const es = new EventSource('/stream');
  es.addEventListener('status', e => setStatus(JSON.parse(e.data)));
  es.addEventListener('done',   e => setStatus({ running: false, exitCode: parseInt(e.data, 10) }));
  es.onmessage = e => append(e.data);
</script>
</body>
</html>`;
}

// ── HTTP server ───────────────────────────────────────────────────────────────
const server = http.createServer((req, res) => {
  const method = req.method;
  const url = req.url.split('?')[0];

  if (method === 'GET' && url === '/') {
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    res.end(dashboardHtml());

  } else if (method === 'POST' && url === '/run') {
    // Drain any request body so Node doesn't hold the socket open
    req.resume();
    req.on('end', () => runBuild(res));

  } else if (method === 'GET' && url === '/stream') {
    res.writeHead(200, {
      'Content-Type': 'text/event-stream',
      'Cache-Control': 'no-cache',
      'Connection': 'keep-alive',
      'X-Accel-Buffering': 'no',
    });
    req.socket.setTimeout(0); // disable idle timeout for this long-lived connection
    res.write(':\n\n');       // initial comment flushes headers immediately

    // Replay full history so late-joiners see what already ran.
    // Snapshot status before the loop so the client sees a consistent view
    // even if the build finishes mid-replay and broadcasts a done event.
    const snapshotStatus = statusJson();
    for (const line of state.lines) res.write(`data: ${line}\n\n`);
    res.write(`event: status\ndata: ${snapshotStatus}\n\n`);

    state.clients.add(res);
    const remove = () => state.clients.delete(res);
    req.on('close', remove);
    req.on('error', remove); // also clean up on socket error, not just normal close

  } else if (method === 'GET' && url === '/status') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(statusJson());

  } else {
    res.writeHead(404);
    res.end('not found');
  }
});

// Keep SSE sockets alive past Node's default 5 s keepAlive timeout
server.keepAliveTimeout = 65_000;

// Surface port-conflict errors instead of crashing silently with EADDRINUSE
server.on('error', (err) => {
  if (err.code === 'EADDRINUSE') {
    console.error(`[server] port ${port} is already in use — is another gradle-server running?`);
  } else {
    console.error(`[server] error: ${err.message}`);
  }
  process.exit(1);
});

server.listen(port, () => {
  console.log(`gradle-server: task=${task} port=${port}`);
  console.log(`  dashboard → http://localhost:${port}`);
  console.log(`  trigger   → POST http://localhost:${port}/run`);
  console.log(`  stream    → GET  http://localhost:${port}/stream`);
});

// ── Graceful shutdown ─────────────────────────────────────────────────────────
function cleanup() {
  if (activeChild) activeChild.kill();
  state.clients.forEach(res => res.end());
  server.close(() => process.exit(0));
}
process.on('SIGTERM', cleanup);
process.on('SIGINT', cleanup);
