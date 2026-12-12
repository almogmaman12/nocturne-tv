# Android TV audit and recovery

These PowerShell tools use your existing Android Platform Tools installation and the active Wireless debugging connection. Run them from the Nocturne TV repository. Set `$tv` to the current connection address reported on the TV, then check that ADB lists that device as connected.

```powershell
adb devices -l
adb connect $tv
$journal = '..\..\work\change-journal'
```

## Configuration backup and evidence

```powershell
.\device\Audit.ps1 -Serial $tv -Destination '..\..\work\baseline'
```

The audit stores timestamped text exports, stderr, exit codes and sample times. The [original baseline](BASELINE.md) explains the device's Android configuration, memory pressure evidence, package dependencies and measurement limits. Keep the raw capture and recovery journal locally. Android dumps can include account identifiers, Wi-Fi details, network addresses, application logs and private settings. ADB cannot read private data for most installed apps on this firmware.

## Home selection

```powershell
.\device\Maintenance.ps1 -Serial $tv -Action Status
.\device\Maintenance.ps1 -Serial $tv -Action OpenProjectivy
.\device\Maintenance.ps1 -Serial $tv -Journal $journal -Action SetHome -Launcher Nocturne
.\device\Maintenance.ps1 -Serial $tv -Journal $journal -Action SetHome -Launcher Projectivy
```

`OpenProjectivy` starts its activity. `SetHome` changes Android's resolved Home activity and reads it back. Use the remote Home key to test the result because a remote button remapping can intercept the button independently of Android's Home selection. On reconnect, use the current ADB address. The journal matches the device and Android user before restoration. If the firmware hides its hardware serial number, the journal also requires the original ADB address to avoid restoring to a different unit with the same firmware.

If Projectivy becomes unavailable and the installed Google TV launcher package is intact, `EmergencyGoogle` enables that package for the current user, asks Android for its exact Home activity, and sets it as Home. It uses the prior enabled-state code for rollback. If Android reports an ambiguous or missing Google Home activity, it aborts and attempts to restore the package state. The original configuration has the Google TV launcher disabled.

```powershell
.\device\Maintenance.ps1 -Serial $tv -Journal $journal -Action EmergencyGoogle
```

## Undo device changes

Each operation stores an entry before a device write. Keep this directory across sessions and use one maintenance command at a time. Use `-WhatIf` to preview a mutation. `Undo` restores one entry by its printed ID. `UndoAll` recovers the earliest recorded state for each changed item and can be repeated. It stops when a current value falls outside the recorded state history, which protects later edits made outside this tool.

```powershell
.\device\Maintenance.ps1 -Serial $tv -Journal $journal -Action Undo -ChangeId $id
.\device\Maintenance.ps1 -Serial $tv -Journal $journal -Action UndoAll
```

The journal stores the exact explicit package enabled-state code, the prior Home component, prior AppOp mode, and the original animation setting text or absence, according to what the project actually changes. The recovery script restores those entries. It does not replay every captured Android setting because that could overwrite later account, network, or app configuration unrelated to the project.

`RemoveNocturne` is a separate operation for returning to a device without Nocturne installed for the active user. If Nocturne is Home, the tool verifies Projectivy becomes Home before uninstalling Nocturne for that user. Android is instructed to retain Nocturne app data. Export Nocturne settings separately if you need an independent portable backup.

```powershell
.\device\Maintenance.ps1 -Serial $tv -Journal $journal -Action RemoveNocturne
```

## Repeat a performance comparison

Use the same screen, idle interval, target application, TV input, account state and navigation pattern across runs. Select the desired Android Home role separately, record the thermal condition, and avoid starting other tasks on the TV until the capture finishes. ADB measurements themselves can affect CPU scheduling. Use comparable runs and launch-state groups before attributing differences to an optimization.

```powershell
.\device\Benchmark.ps1 -Serial $tv -Destination '..\..\work\comparison' `
  -Label 'original-projectivy' -Launcher Projectivy -Samples 5
```

`Benchmark.ps1` opens the chosen launcher, verifies it stays foreground, captures consecutive `/proc/stat` intervals, and writes memory, swap and launcher PSS to `samples.csv`. An explicit `-ApplicationActivity package/.Activity` adds launch and return timing from Android's `am start -W`. Compare COLD, WARM and HOT timing separately. UNKNOWN with zero total time can mean Android reused the activity already on top. The optional D-pad test resets only the chosen launcher's render counters, then records repeated left/right motion. Set `-NavigationRepeats 0` to leave the rendering counters intact. Different home layouts may handle the same input differently, so corroborate frame results with focus and screenshot evidence.

Pass specific completed capture directories to summarize median metrics, launch-state groups and rendering data.

```powershell
.\device\Compare-Benchmarks.ps1 -Runs $originalRun,$trialRun,$nocturneRun |
  ConvertTo-Json -Depth 5
```

`ApplyBackgroundTrial` only changes the Speed Test TV package's `RUN_ANY_IN_BACKGROUND` AppOp. Capture the baseline first and verify that the Android job scheduler recognizes the restriction and that the app still opens and performs its intended foreground operation. Use the journal to restore the prior mode if either check regresses or if the trial yields no meaningful benefit. The optional package-state testing command has a limited allowlist and should only be used after confirming the relevant dependency trade-off and measuring a baseline for the specific package.
