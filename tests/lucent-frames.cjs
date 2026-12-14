'use strict';

// Offline only. Keep process counters separate from the bounded MainActivity frame history.
const fs = require('node:fs');
const path = require('node:path');

function summarize(ns) {
  const sorted = ns.filter(n => Number.isSafeInteger(n) && n >= 0).sort((a, b) => a - b);
  const percentile = p => sorted.length
    ? Number((sorted[Math.ceil(p * sorted.length) - 1] / 1e6).toFixed(2)) : null;
  return { count: sorted.length, p50ms: percentile(.50), p95ms: percentile(.95), maxMs: percentile(1) };
}

function analyze(source) {
  const text = source.replace(/^\uFEFF/, '').replace(/\r/g, '');
  const processes = text.split(/^\*\* Graphics info for pid /m)
    .filter(section => /^\d+ \[com\.almog\.nocturnetv\] \*\*/.test(section));
  if (processes.length !== 1) throw Error('Expected one Nocturne graphics dump');
  const [processStats, ...windows] = processes[0].split(/^Window: /m);
  const number = re => {
    const match = processStats.match(re);
    return match ? Number(match[1]) : null;
  };
  const counter = {
    rendered: number(/^Total frames rendered:\s*(\d+)/m),
    janky: number(/^Janky frames:\s*(\d+)/m),
    p95ms: number(/^95th percentile:\s*(\d+)ms/m),
    gpuP95ms: number(/^95th gpu percentile:\s*(\d+)ms/m),
    missedVsync: number(/^Number Missed Vsync:\s*(\d+)/m),
    slowUI: number(/^Number Slow UI thread:\s*(\d+)/m),
    slowUploads: number(/^Number Slow bitmap uploads:\s*(\d+)/m),
    slowDraw: number(/^Number Slow issue draw commands:\s*(\d+)/m),
    missedDeadline: number(/^Number Frame deadline missed:\s*(\d+)/m),
    legacyJanky: number(/^Janky frames \(legacy\):\s*(\d+)/m),
  };
  if (!counter.rendered || counter.janky == null || counter.janky > counter.rendered || counter.p95ms == null) {
    throw Error('No valid full-pass counters');
  }
  counter.jankPercent = Number((100 * counter.janky / counter.rendered).toFixed(2));
  const histogram = processStats.match(/^HISTOGRAM: (.*)$/m);
  if (histogram) {
    const bins = [...histogram[1].matchAll(/(\d+)ms=(\d+)/g)].map(m => [+m[1], +m[2]]);
    const sum = (min, max) => bins.reduce((s, [ms, n]) => s + (ms >= min && ms <= max ? n : 0), 0);
    counter.histogramTotal = sum(0, Infinity);
    counter.bins42through48ms = sum(42, 48);
  }
  const uptime = text.match(/^Uptime: (\d+)/m);
  const since = number(/^Stats since:\s*(\d+)ns/m);
  const app = windows.filter(s => /^com\.almog\.nocturnetv\/(?:com\.almog\.nocturnetv)?\.MainActivity\s/.test(s));
  if (app.length !== 1) throw Error('Expected one MainActivity window');
  const csv = app[0].split('---PROFILEDATA---')[1]?.trim().split('\n');
  if (!csv?.[0].startsWith('Flags,')) throw Error('Missing framestats CSV');
  const headers = csv.shift().replace(/,$/, '').split(',');
  const rows = [];
  for (const line of csv) {
    const values = line.replace(/,$/, '').split(',');
    if (values.length !== headers.length || !values.every(x => /^-?\d+$/.test(x))) {
      throw Error('Malformed framestats row');
    }
    const row = Object.fromEntries(headers.map((key, i) => [key, Number(values[i])]));
    // 0 and INT64_MAX are common incomplete/sentinel timestamps.
    if (row.Flags === 0 && row.IntendedVsync > 0 && row.IntendedVsync >= (since ?? 0)
        && Number.isSafeInteger(row.FrameCompleted) && row.FrameCompleted > row.IntendedVsync) rows.push(row);
  }
  const delta = (end, start) => rows.filter(r =>
    r[start] > 0 && Number.isSafeInteger(r[start]) && Number.isSafeInteger(r[end]) && r[end] >= r[start]
  ).map(r => r[end] - r[start]);
  const metrics = {
    cadence: rows.slice(1).map((r, i) => r.IntendedVsync - rows[i].IntendedVsync),
    completion: delta('FrameCompleted', 'IntendedVsync'),
    deadline: delta('FrameDeadline', 'IntendedVsync'),
    startDelay: delta('HandleInputStart', 'IntendedVsync'),
    ui: delta('SyncQueued', 'HandleInputStart'),
    traversal: delta('DrawStart', 'PerformTraversalsStart'),
    record: delta('SyncQueued', 'DrawStart'),
    renderQueue: delta('SyncStart', 'SyncQueued'),
    renderToSwap: delta('SwapBuffersCompleted', 'SyncStart'),
    drawCommands: delta('SwapBuffers', 'IssueDrawCommandsStart'),
    dequeue: rows.map(r => r.DequeueBufferDuration),
    queue: rows.map(r => r.QueueBufferDuration),
    gpuFence: delta('GpuCompleted', 'CommandSubmissionCompleted'),
    presentation: delta('DisplayPresentTime', 'IntendedVsync'),
  };
  // A focus change onto a non-animated element can turn a long pass into one draw per key.
  // Flag the change in workload without throwing away frames or reclassifying Android jank.
  let longest = 0, consecutive = 0;
  for (const interval of metrics.cadence) {
    consecutive = interval >= 85e6 ? consecutive + 1 : 0;
    longest = Math.max(longest, consecutive);
  }
  const history = {
    rows: csv.length, valid: rows.length,
    longestSparseRun: longest,
    overDeadline: rows.filter(r => r.FrameDeadline > r.IntendedVsync && r.FrameCompleted > r.FrameDeadline).length,
    atLeast32ms: metrics.completion.filter(ns => ns >= 32000000).length,
    firstOffsetMs: since && rows.length ? Number(((rows[0].IntendedVsync - since) / 1e6).toFixed(2)) : null,
  };
  for (const [name, samples] of Object.entries(metrics)) history[name] = summarize(samples);
  const warnings = [];
  if (longest >= 6) warnings.push('Sparse frame sequence. Verify focus, animations and input timing before comparing.');
  if (!rows.length) warnings.push('No complete unflagged MainActivity timing rows.');
  if (histogram && counter.histogramTotal !== counter.rendered) warnings.push('Histogram and frame count differ.');
  return { uptimeMs: uptime ? Number(uptime[1]) : null, counter, history, warnings };
}

module.exports = { analyze };
if (require.main === module) {
  const files = process.argv.slice(2);
  if (!files.length) throw Error('Pass one or more Nocturne gfxinfo framestats files');
  console.log(JSON.stringify(files.map(file => {
    const bytes = fs.readFileSync(file);
    const encoding = bytes[0] === 255 && bytes[1] === 254 ? 'utf16le' : 'utf8';
    return { file: path.basename(file), ...analyze(bytes.toString(encoding)) };
  }), null, 2));
}
