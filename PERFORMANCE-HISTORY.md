# Navigation measurements

Android TV · 2026-12-19 · same Hebrew Home and dock. tests/Measure-Lucent.ps1 with 3 starts, one 36-key run, one 108-key run and no warm repeat. Each launch was classified WARM. Values below come from process counters and post-extended memory samples. Raw captures stay under ignored reports/raw.

Build | Median ms | Short jank | Short p95 ms | Extended jank | Extended p95 ms | PSS KiB | Graphics KiB
---|---:|---:|---:|---:|---:|---:|---:
28 | 461 | 2/447 | 25 | 2/1344 | 25 | 101858 | 37760
29 | 468 | 1/452 | 26 | 3/1344 | 25 | 104795 | 37768

Build 29 was 7 ms slower at the median with 2937 KiB more PSS in this sample. The extended p95 was unchanged. The first post-install launch took 791 ms and is excluded from the matched runs on both versions. These short runs cannot establish sustained frame rate, long-term memory stability or statistical significance. See reports/lucent-navigation.md and LUCENT-3-PROGRESS.md for older runs.
