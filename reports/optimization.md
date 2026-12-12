# Speed Test TV background trial

A read-only scheduler audit found a network-constrained job owned by Speed Test TV (`com.rma.speedtesttv`). Its initial AppOp was implicit default, which the firmware resolves to allow. The trial set `RUN_ANY_IN_BACKGROUND` to `ignore` for that package and Android user 0, using Android's AppOps command. The scheduler subsequently identified the job as background-disallowed. An on-demand speed measurement was outside the trial. Foreground startup reached the app in every run.

| Measurement | Original | Restricted |
|---|---:|---:|
| Warm startup total, ms | 101, 78 | 124, 99, 83 |
| Cold startup total, ms | 809 | No matched cold run |
| MemAvailable median, KiB | 641,276 | 662,368 |
| Swap used median, KiB | 398,796 | 395,760 |
| CPU from `dumpsys cpuinfo` | The same 4.7% reading repeated | The same 4.7% reading repeated |

Runs were taken sequentially during one session after opening Speed Test TV three times per condition. Cache state and timing differed. The launch and memory samples do not establish a causal speed or memory improvement. The verified result is the scheduler background restriction and foreground startup.

Recovery with the journal is documented in [device tools](../device/README.md). The exact original package AppOp can also be restored on this TV:

```powershell
adb -s $tv shell cmd appops set --user 0 com.rma.speedtesttv RUN_ANY_IN_BACKGROUND default
adb -s $tv shell cmd appops get --user 0 com.rma.speedtesttv RUN_ANY_IN_BACKGROUND
```

## Other candidates

| Candidate | Device evidence and decision |
|---|---|
| `com.google.android.tvrecommendations` | System-bound notification listener, content providers and analytics/promo jobs. Left enabled to preserve TV integrations and the Google fallback. |
| `com.google.android.feedback` | No persistent workload in the measured samples. |
| `com.google.android.syncadapters.calendar` | A configured account had successful calendar syncs and a daily scheduled job. |
| `com.google.android.katniss` | Separate voice/search processes, consistent with the Google Android TV app. Voice remains available. [Google app documentation](https://play.google.com/store/apps/details?id=com.google.android.katniss) |
| `com.sdt.producttest` | OEM system package, UID 1000, with unclear dependencies. |
| `jp.snowlife01.android.appkiller2` | Installed application, with no demonstrated idle workload in the captured samples. |
| Streaming, Play Store and Cast | Preserved. Cached processes and swapping alone do not establish a removable cost. |
