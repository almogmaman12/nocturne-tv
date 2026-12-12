# GO710FR launcher performance comparison

All measurements come from the GO710FR over its paired ADB connection on December 12, 2026. The first two runs used Projectivy as Home. The third used Nocturne 1.0.2 as Home. These three runs were captured before the live Jellyfin account was connected. Projectivy was restored after the comparisons.

| Measured result | Original, Projectivy | Restricted, Projectivy | Restricted, Nocturne |
|---|---:|---:|---:|
| Available RAM median, KiB | 706,764 | 697,204 | 682,868 |
| Swap used median, KiB | 383,264 | 396,316 | 509,136 |
| Foreground launcher PSS median, KiB | 69,593 | 65,676 | 57,216 |
| System CPU busy median | 23.56% | 21.14% | 19.13% |
| Swap-in pages between first/last sample | 3,480 | 766 | 17,726 |
| Swap-out pages between first/last sample | 2,065 | 0 | 19,524 |
| Warm official Jellyfin startup median, ms | 187 (2 runs) | 257 (3 runs) | 186 (3 runs) |
| Hot return to launcher median, ms | 67 | 65 | 109 |
| Frames recorded during paired arrow inputs | 100 | 65 | 10 |
| Android janky frames | 1 / 100 | 1 / 65 | 2 / 10 |
| Frame time p95 | 38 ms | 44 ms | 25 ms |

Nocturne's foreground PSS was **8,460 KiB (8.3 MiB, 12.9%) lower** than Projectivy with the same background restriction. Its hot return took 44 ms longer in these runs. Available RAM, swap use and page movement varied with resident apps and cache state. The measured restriction applies to one Speed Test TV background policy. The comparison establishes neither a system-wide RAM gain nor a causal reduction in CPU use.

The fresh Nocturne 1.0.0 install reached Android's displayed-activity measurement in 766 ms. The 1.0.3 build's post-update cold process reached it in 468 ms. These launches had different cache and install states. The already-visible launcher samples returned zero milliseconds and were excluded as warm/cold results. The original Jellyfin cold app launch was 601 ms, with no matched cold sample in the other conditions. App start timing ends at Android's activity measurement and excludes account login, first video frame, and rebuffering.

## Method and limits

Each condition used three foreground memory samples spaced by six seconds, with CPU busy computed from the two consecutive kernel intervals. This measures foreground idle during the same diagnostic sequence, including ADB overhead. The Jellyfin activity was the same for every run. The rendering test reset only local render counters and sent the same eight left/right input pairs. The launchers react differently to fast paired inputs. The small Nocturne frame count makes the jank percentages unsuitable for an overall smoothness comparison.

The initial pre-change capture had median Projectivy PSS of 112,928 KiB and included a different wallpaper/content/cache state. The matched harness figures above are preferable for this comparison. Firmware denied direct pressure-stall and swap device files, so the audit used available RAM, swap totals, page counters, and Android exit history to characterize pressure.

The full local captures are in `work/comparison` at the workspace root. Each run contains raw samples, start timing, foreground checks, system PSS, process list, frame stats, and thermal data. [Original device baseline](../device/BASELINE.md) · [Reversible background restriction](optimization.md) · [Repeat the benchmark](../device/README.md)


## Delivered build with Jellyfin connected

A fourth capture used Nocturne **1.0.6** with the live Jellyfin library and loaded artwork. It used the same three-sample sequence, app activity and input pattern. Projectivy stayed installed.

| Metric | Authenticated Nocturne |
| --- | ---: |
| Foreground launcher PSS median | 59,914 KiB (58.5 MiB) |
| Available RAM median | 506,404 KiB |
| Swap used median | 473,632 KiB |
| CPU busy median | 22.20% |
| Warm Jellyfin start median | 111 ms (3 runs) |
| Hot Home return median | 128 ms (3 runs) |
| Frame test | 2 janky frames / 11 rendered, p95 28 ms |

The authenticated launcher used about 5.6 MiB less foreground PSS than Projectivy in the restricted configuration. This fourth run occurred later in the session with different resident apps and artwork activity. Its lower available RAM is a reason to treat the PSS measurement as a process result and avoid inferring a device-wide speedup. The final APK's first launch after its update was 484 ms, and a later force-stopped Home launch was 455 ms. In both cases Android classified the launch as cold.

The authenticated raw capture is in `work/comparison/20261212T151422546Z-authenticated-nocturne/`.
