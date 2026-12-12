# GO710FR before project changes

The complete baseline capture ran on December 12, 2026, at 16:41–16:42 Israel time with Projectivy in the foreground. The raw capture and its command manifest are in the local workspace at `work/baseline/20261212T144158044Z/`. Candidate-specific package metadata is in `work/candidate-dependencies/`. These files include device and network details and are stored outside the source repository.

## Device and configuration

| Item | Observed value |
| --- | --- |
| Device | SkyworthDigital GOTV GO710FR, HP4B00-GOTV, HP4BA |
| Firmware | Android 14, API 34, Android security patch August 5, 2025, Linux 5.15.170 |
| CPU | Four ARMv8 Cortex-A55 cores, CPU part 0xd05, 1.0–1.704 GHz configured scaling range, 1.512 GHz at the snapshot |
| Android application ABI | 32-bit ARM, `armeabi-v7a` and `armeabi` |
| GPU | Mali-G31, OpenGL ES 3.2 as reported by SurfaceFlinger |
| Display | 1920 × 1080, Android density 320, active 59.94 Hz |
| Storage capacity | 24 GB `/data`, 3.9 GB used, roughly 20 GB available |
| Thermal | 42.1 °C SoC at the HAL snapshot, thermal status 0 |
| Network | Wi-Fi was the active default network |
| Home | Both HOME resolution and the HOME role pointed to Projectivy for Android user 0 |
| Package inventory | 141 installed packages. `com.google.android.tvlauncher` and `com.google.android.backdrop` were disabled |
| Global animations | Window, transition, and animator duration each 0.5 |
| Accessibility | Button Mapper service `flar2.homebutton/a.i` was enabled |
| Screensaver | Aerial Views was installed. The secure settings still named the disabled Backdrop package as selected and default screensaver. No dream was active at capture time |
| Power | Device awake. One active bright screen wake lock attributed to the foreground display with Projectivy as its work source |

## Memory and idle CPU

All three samples show the same resumed Projectivy activity. CPU figures from `/proc/stat` are differences between the adjacent samples, excluding idle and I/O wait from busy time. The shell also collected `dumpsys cpuinfo`, which uses its own rolling windows and includes diagnostic activity. KiB values come from `/proc/meminfo` or the PSS section of `dumpsys meminfo`.

| Metric | Sample 1 | Sample 2 | Sample 3 |
| --- | ---: | ---: | ---: |
| Total RAM, KiB | 1,963,728 | 1,963,728 | 1,963,728 |
| Available RAM, KiB | 697,144 | 711,904 | 710,480 |
| Swap in use, KiB | 383,252 | 383,252 | 382,996 |
| Projectivy PSS, KiB | 112,934 | 112,928 | 112,926 |
| Projectivy RSS, KiB | 162,372 | 162,372 | 162,372 |
| Idle CPU interval busy | — | 13.2% | 14.7% |
| Cumulative swap-ins, pages | 98,310 | 98,399 | 98,447 |
| Cumulative swap-outs, pages | 218,190 | 218,190 | 218,190 |
| Cumulative kernel OOM kills | 0 | 0 | 0 |

The sample showed 137 pages swapped in across the two intervals. Android's available exit history contained 197 entries marked `LOW_MEMORY`, including Jellyfin and the Projectivy wallpaper plug-in. The exit history spans earlier activity, and the kernel OOM counter records a different mechanism. The shell could read swap totals, zram use and page counters. Firmware permissions blocked direct reads of `/proc/pressure/memory`, `/proc/swaps` and `/proc/diskstats`.

Representative first-sample PSS included Netflix at 101,896 KiB, Spotify at 54,979 KiB, Google Play Store at 70,957 KiB with a separate background process at 36,531 KiB, Google TV Recommendations at 27,872 KiB and Google Cast's `mediashell` at 18,963 KiB. These apps provide account, update, streaming, and casting functionality tested separately.

## Rendering, storage and device access

Projectivy's existing `gfxinfo` counters showed 7,548 frames and 80 janky frames (1.06%) in the first reported summary, with reported frame-time percentiles of 22 ms (p50), 28 ms (p95) and 40 ms (p99). These counters predate the capture and cover unknown user activity. They are historical context. A controlled comparison needs counter resets and matched input sequences.

The backup includes installed version codes, per-user package state and permission dumps, AppOps, the global/secure/system settings tables, default HOME, accessibility, dream manager, jobs, alarms, power and input information, running processes and services, storage stats, display and surface data, current thermal and networking data, and bounded system logs. Android package sandboxes prevented access to private application configuration. The baseline measured storage capacity and captured system storage statistics. It did not benchmark storage throughput or introduce write workloads before backup.

## Candidate evidence

| Package | Findings at baseline |
| --- | --- |
| `com.google.android.tvrecommendations` | Resident at 27,872 KiB PSS. Updated system app with a notification listener and registered content providers. Requires an integration test before any restriction |
| `com.google.android.feedback` | Advertises a bug-report service. No matching resident process in the baseline PSS capture |
| `com.google.android.syncadapters.calendar` | Resident at 18,974 KiB PSS. Provides a calendar synchronization service, registers boot receivers, and uses a shared calendar UID |
| `com.google.android.katniss` | Assistant interactor and search processes measured 35,449 and 25,056 KiB PSS. Registers speech recognition, Voice Interaction and a keyboard service |
| `com.sdt.producttest` | Resident at 4,510 KiB PSS and shares Android's system UID 1000. Its manufacturer dependencies are insufficiently established for a change |
| `com.rma.speedtesttv` | No resident process in the three PSS captures. WorkManager job 283 was registered and reported runnable with background execution allowed. This supports a targeted background policy trial and foreground usability check |
| `jp.snowlife01.android.appkiller2` | Installed, with no matching resident process in the samples. Button Mapper was the only enabled accessibility service captured |

Account playback, DRM, full voice and CEC remote paths, casting, physical standby and wake, and real screensaver activation require separate runtime checks. Neither package registration nor a system dump proves those paths work.
