# Lucent navigation investigation · 14 December 2026

## What the archived TV captures establish

Both historical scripts sent Left ×3 and Right ×3 six times for the short pass, then 18 times for the extended pass. Each key used a separate ADB command followed by an 85 ms host sleep. Each script read the process summary first, then issued a second `dumpsys gfxinfo … framestats` while the last animation could still run. The extended script also collected memory between reads. This accounts for different measurement times. The additional four or five frames did not change the jank numerator or integer p95.

| Build and pass | Earlier summary | Later raw capture | Raw jank | Full p95 | GPU p95 | 42–48 ms bins |
|---|---:|---:|---:|---:|---:|---:|
| 2.3.10 · 36 | 2/400 | 2/405 | 0.49% | 26 ms | 19 ms | 0 |
| 3.0 preview · 36 | 4/414 | 4/419 | 0.95% | 44 ms | 19 ms | 70 |
| 2.3.10 · 108 | 2/1,305 | 2/1,309 | 0.15% | 26 ms | 19 ms | 0 |
| 3.0 preview · 108 | 2/1,300 | 2/1,304 | 0.15% | 26 ms | 19 ms | 0 |

The separate 3.0 repeat recorded 9/422 (2.13%) and 44 ms. Only a summary survives. Earlier cold-start medians were 451 ms and 426 ms, respectively. Reset-to-dump durations for the two short captures were about 7.46 s and 7.76 s. TV uptime differed considerably at 5,527 s and 227 s. Boot activity, network round trips and cache state were uncontrolled.

### Where the 44 ms tail occurs

The retained 120 MainActivity frames begin **5.42 s** and **5.72 s** after the counters reset. Neither window contains a completion at or above 32 ms. The 70 slow histogram entries therefore lie outside the 3.0 window. The full-run 44 ms result remains valid. A trace covering the first several seconds is needed to attribute those entries.

| Indicator, p95 in ms | 2.3.10 short | 3.0 short | 2.3.10 extended | 3.0 extended |
|---|---:|---:|---:|---:|
| Intended vsync → completion | 26.35 | 26.29 | 26.13 | 26.26 |
| Input handling → sync queued | 0.61 | 0.75 | 0.79 | 0.57 |
| Traversal → draw start | 0.07 | 0.07 | 0.09 | 0.07 |
| RenderThread queue | 0.13 | 0.14 | 0.12 | 0.13 |
| Sync start → swap complete | 11.47 | 10.74 | 10.38 | 10.27 |
| GPU completion after command submission | 18.54 | 18.53 | 18.49 | 18.50 |
| Intended vsync → presentation (114 valid per pass) | 48.05 | 48.05 | 48.05 | 48.05 |

The 3.0 short pass logged one slow UI frame, four slow draw-command frames, zero slow uploads, four deadline misses and 92 legacy janky frames. Legacy jank and current Android deadline counts are separate counters. The GPU histogram includes overflow entries. These measurements do not isolate shader cost, physical key-to-display latency or the source of the early delay. Keep the cached glass. Use [FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline) to distinguish app deadlines from compositor, queue and display delays.

## New version 25 baseline on the GO710FR

The current TV has a materially different Home layout, including widgets and media. Compare subsequent builds against this configuration. The first local harness sent 36, 36, 8 and 108 keys. The two 36-key runs recorded 2/444 and 1/444 at 30 ms p95. The 108-key pass then recorded **81/139 at 28 ms**. That anomalous workload is retained.

The final 105 frames from 0.732 s onward in the anomalous pass each carried an input event. Cadence dropped to about one frame every 200 ms. The frame budget simultaneously changed from 35.37 ms to 18.68 ms, with 80 of the 105 completions past that tighter deadline. The process and MainActivity stayed the same. The eight-key probe ends two Left presses away from the starting position and may have moved the following pass out of the animated dock. The frame data cannot identify the selected element.

Running the probe last restored the animated workload. Five launches in this repeat were all Android **WARM**, median 372 ms. The repeat recorded 1/447 at 29 ms, then 8/456 at 32 ms, then 2/1,342 at 29 ms. PSS was 100,855 KiB after matched, 82,819 KiB after warm and 82,010 KiB after extended. This does not establish memory stability. The earlier 44 ms did not recur here. A configuration change prevents attributing the difference to a code fix.

## Repeatable measurements

Use the same TV, display mode, settings, glass, wallpaper, widget and media state, layout, focus, language and key order. Save drafts first. Confirm the focused item on the TV before and after testing. Close transient prompts. Use the same host and network. Run from this repository using PowerShell, ADB and Node.js 18 or newer.

```powershell
.\tests\Measure-Lucent.ps1 -Serial $tv -Label before -Trace
.\tests\Measure-Lucent.ps1 -Serial $tv -Label after -Trace
.\tests\Measure-Lucent.ps1 -Serial $tv -Label endurance -ExtendedPasses 10
node --test tests/lucent-frames.test.cjs
node tests/lucent-frames.cjs ..\Lucent\TV\personal3\final-matched-frames.txt
```

The new collector opens Android Settings and restarts Nocturne only. It records five Android launch states and separates positive timings by state. It resets only graphics counters, then captures 36 matched inputs, 108 extended and 36 warm. Each pass uses one raw snapshot. Host send times and command durations are in `inputs.csv`. Memory samples are taken between passes. Compare only equivalent pass orders and verify actual launch states. Any eight-key prefix probe belongs in a separate run. Analyze per-pass variation across repeat runs before making a release decision.

The parser takes the first process counters and computes nearest-rank timing percentiles separately for complete, unflagged MainActivity rows since reset. Missing and sentinel timestamps are excluded per metric. Counts are included. Six consecutive intervals of at least 85 ms trigger a warning. No slow frames are removed from the process metrics.

The optional [Perfetto capture](https://perfetto.dev/docs/reference/perfetto-cli) runs a separate 16-second diagnostic replay with a 16 MiB ring buffer, FrameTimeline, scheduler, CPU frequency, input, view, graphics and ART events. Keep all raw data in the ignored `reports/raw` directory or an external private working directory. Check for dropped data and verify trace coverage before interpreting it. Compare early and late groups of app and SurfaceFlinger frames, main and RenderThread runnable time, GC and buffer waits. Instrumented passes must remain separate from the benchmark results.
