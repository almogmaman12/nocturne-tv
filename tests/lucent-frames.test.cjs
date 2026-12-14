'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { analyze } = require('./lucent-frames.cjs');

const fixture = rows => [
  'Uptime: 12345 Realtime: 12345',
  '** Graphics info for pid 4242 [com.almog.nocturnetv] **',
  'Stats since: 1000000000ns',
  'Total frames rendered: 400',
  'Janky frames: 2 (0.50%)',
  'Janky frames (legacy): 92 (23.00%)',
  '95th percentile: 44ms',
  'HISTOGRAM: 26ms=330 42ms=40 44ms=21 46ms=7 48ms=2',
  '95th gpu percentile: 19ms',
  'Window: com.almog.nocturnetv/com.almog.nocturnetv.MainActivity',
  'Total frames rendered: 200',
  '95th percentile: 15ms',
  '---PROFILEDATA---',
  'Flags,IntendedVsync,FrameCompleted,DisplayPresentTime,FrameDeadline,',
  ...rows,
  '---PROFILEDATA---',
].join('\r\n');

test('process metrics stay independent of the latest MainActivity history', () => {
  const { counter, history } = analyze(fixture([
    '0,900000000,920000000,948000000,935000000,',
    '0,1000000000,1026000000,1048000000,1035000000,',
    '1,1016000000,1042000000,1064000000,1051000000,',
    '0,1032000000,1058000000,9223372036854775807,1067000000,',
    '0,1048000000,9223372036854775807,0,1083000000,',
  ]));
  assert.equal(counter.rendered, 400);
  assert.equal(counter.jankPercent, .5);
  assert.equal(counter.p95ms, 44);
  assert.equal(counter.gpuP95ms, 19);
  assert.equal(counter.bins42through48ms, 70);
  assert.equal(history.valid, 2);
  assert.equal(history.presentation.count, 1);
  assert.equal(history.presentation.p95ms, 48);
  assert.equal(history.completion.p95ms, 26);
  assert.equal(history.gpuFence.p95ms, null);
});

test('a sustained one-frame-per-key interval warns without editing jank counts', () => {
  const { counter, history, warnings } = analyze(fixture(Array.from({ length: 10 }, (_, i) => {
    const ts = 1000000000 + i * 200000000;
    return [0, ts, ts + 22000000, 0, ts + 18680000, ''].join(',');
  })));
  assert.equal(history.cadence.p50ms, 200);
  assert.equal(history.overDeadline, 10);
  assert.equal(counter.janky, 2);
  assert.match(warnings[0], /Sparse/);
});

test('unusable or ambiguous captures fail explicitly', () => {
  assert.throws(() => analyze(''), /Nocturne/);
  assert.throws(() => analyze(fixture(['invalid'])), /Malformed/);
  assert.throws(() => analyze(fixture([]).replace('.MainActivity', '.Other')), /MainActivity/);
});
