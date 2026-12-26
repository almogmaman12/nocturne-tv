# Navigation measurements

Android TV · 2026-12-19 · same Hebrew Home and dock. tests/Measure-Lucent.ps1 with 3 starts, one 36-key run, one 108-key run and no warm repeat. Each launch was classified WARM. Values below come from process counters and post-extended memory samples. Raw captures stay under ignored reports/raw.

Build | Median ms | Short jank | Short p95 ms | Extended jank | Extended p95 ms | PSS KiB | Graphics KiB
---|---:|---:|---:|---:|---:|---:|---:
28 | 461 | 2/447 | 25 | 2/1344 | 25 | 101858 | 37760
29 | 468 | 1/452 | 26 | 3/1344 | 25 | 104795 | 37768
30 | 478 | 1/451 | 25 | 4/1345 | 25 | 105162 | 37728

Build 29 was 7 ms slower at the median with 2937 KiB more PSS in this sample. The extended p95 was unchanged. The first post-install launch took 791 ms and is excluded from the matched runs on both versions. These short runs cannot establish sustained frame rate, long-term memory stability or statistical significance. See reports/lucent-navigation.md and LUCENT-3-PROGRESS.md for older runs.

Build 30 had a 629 ms first post-install start outside the three measured launches. Versus 28 the matched median rose 17 ms, post-extended PSS rose 3304 KiB, graphics fell 32 KiB and extended jank rose from 0.15% to 0.30%. Both had 25 ms extended p95, mode 1 at 59.94 Hz and thermal status 0. Repeat interleaved trials before attributing the difference to Spaces. Inspect the extra preferences file opened during startup. The script restarts Nocturne only. No power or connectivity tests were used.

## Horizon preview through build 34

Single device PSS observations in KiB were 94,573 after build 31, 103,525 after build 33 and 111,409 after build 34. These came from different sessions and UI paths. No comparable benchmark or leak conclusion. Prioritize visible lag, sustained growth and crashes. Check repeated palette open and dismissal in the next soak test.

## Build 39

One observed warm Home return after installation took 572 ms on the GO710FR. This is a single observation. No comparative benchmark was run. Profile serialization and local file operations use the existing worker thread.
