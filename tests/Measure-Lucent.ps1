# Measures only Nocturne. Run while the target TV is idle, with any editor changes saved.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9.:_-]+$')][string]$Serial,
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Label,
    [string]$Destination = (Join-Path $PSScriptRoot '..\reports\raw'),
    [ValidateRange(1,20)][int]$Starts = 5,
    [ValidateRange(0,20)][int]$WarmPasses = 1,
    [ValidateRange(0,60)][int]$ExtendedPasses = 1,
    [switch]$Trace,
    [string]$Adb = 'adb'
)

$ErrorActionPreference = 'Stop'
$package = 'com.almog.nocturnetv'
$adbPath = (Get-Command $Adb -CommandType Application | Select-Object -First 1).Source
$nodePath = (Get-Command node -CommandType Application | Select-Object -First 1).Source
$analyzer = Join-Path $PSScriptRoot 'lucent-frames.cjs'
$frames = [Collections.Generic.List[string]]::new()
$inputs = [Collections.Generic.List[object]]::new()
$memory = [Collections.Generic.List[object]]::new()

function Invoke-TvShell {
    param([string[]]$Command)
    $reply = & $adbPath -s $Serial shell @Command
    if ($LASTEXITCODE -ne 0 -or $reply -match '^(Error:|Exception occurred while executing|Security exception:)') {
        throw "TV command failed at $($Command[0])"
    }
    ($reply -join "`n").Trim()
}

function Assert-NocturneForeground {
    $activities = Invoke-TvShell @('dumpsys','activity','activities')
    if ($activities -notmatch '(?m)^\s*(topResumedActivity|mResumedActivity)[:=].*\bcom\.almog\.nocturnetv/(?:com\.almog\.nocturnetv)?\.MainActivity\b') {
        throw 'Nocturne MainActivity is not foreground. Stopping input.'
    }
}

function Start-TestHome {
    Invoke-TvShell @('am','start','-W','-a','android.settings.SETTINGS') | Out-Null
    $reply = Invoke-TvShell @('am','start','-S','-W','-n',"$package/.MainActivity")
    if ($reply -notmatch '(?m)^Status: ok\s*$' -or $reply -notmatch '(?m)^LaunchState:\s+(COLD|WARM|HOT)\s*$') {
        throw 'Missing launch state. Check Android activity status.'
    }
    $state = $Matches[1]
    if ($reply -notmatch '(?m)^TotalTime:\s+(\d+)\s*$') { throw 'Missing Android TotalTime.' }
    $totalMs = [int]$Matches[1]
    # Include the foreground check inside the historical 750 ms wait.
    $stopwatch = [Diagnostics.Stopwatch]::StartNew()
    Assert-NocturneForeground
    $remaining = 750 - $stopwatch.ElapsedMilliseconds
    if ($remaining -gt 0) { Start-Sleep -Milliseconds $remaining }
    [pscustomobject]@{ launchState = $state; totalMs = $totalMs; waitMs = $stopwatch.ElapsedMilliseconds }
}

function Measure-Focus {
    param([string]$Name, [int]$Count)
    Invoke-TvShell @('dumpsys','gfxinfo',$package,'reset') | Out-Null
    $timer = [Diagnostics.Stopwatch]::StartNew()
    for ($i = 0; $i -lt $Count; $i++) {
        $key = if (($i % 6) -lt 3) { '21' } else { '22' }
        $start = $timer.ElapsedMilliseconds
        Invoke-TvShell @('input','keyevent',$key) | Out-Null
        $inputs.Add([pscustomobject]@{
            pass = $Name; input = $i + 1; key = $key; sentMs = $start
            roundTripMs = $timer.ElapsedMilliseconds - $start
        })
        Start-Sleep -Milliseconds 85
    }
    # A single request captures the counters and the frame history at the same instant.
    $dump = Invoke-TvShell @('dumpsys','gfxinfo',$package,'framestats')
    $file = Join-Path $folder "$Name-frames.txt"
    Set-Content -LiteralPath $file -Encoding UTF8 -Value $dump
    $frames.Add($file)
    Assert-NocturneForeground
}

function Add-MemorySample {
    param([string]$Name)
    $dump = Invoke-TvShell @('dumpsys','meminfo',$package)
    if ($dump -notmatch 'TOTAL PSS:\s*([0-9,]+)') { throw 'Missing Nocturne PSS' }
    $pss = [long]($Matches[1] -replace ',','')
    $graphics = if ($dump -match '(?m)^\s*Graphics:\s*([0-9,]+)') { [long]($Matches[1] -replace ',','') }
    $memory.Add([pscustomobject]@{ sample = $Name; pssKiB = $pss; graphicsKiB = $graphics })
}

function Get-TestConditions {
    $display = Invoke-TvShell @('dumpsys','display')
    $thermal = Invoke-TvShell @('dumpsys','thermalservice')
    $uptime = Invoke-TvShell @('cat','/proc/uptime')
    $version = Invoke-TvShell @('dumpsys','package',$package)
    # Only persist numeric fields. Whole device dumps can identify the household.
    [pscustomobject]@{
        versionCode = if ($version -match '\bversionCode=(\d+)') { [int]$Matches[1] }
        uptimeSeconds = if ($uptime -match '^(\d+)') { [long]$Matches[1] }
        thermalStatus = if ($thermal -match '(?im)Thermal Status:\s*(\d+)') { [int]$Matches[1] }
        displayMode = if ($display -match '(?m)^\s*mActiveModeId=(\d+)') { [int]$Matches[1] }
            elseif ($display -match '(?m)mDisplayInfo=.*?mode (\d+)') { [int]$Matches[1] }
        refreshHz = if ($display -match '(?m)mDisplayInfo=.*?renderFrameRate[= ]+([\d.]+)') { $Matches[1] }
            elseif ($display -match '(?m)mBaseDisplayInfo=.*?mode \d+?((?:24|25|29|30|50|59|60|120)(?:\.\d+)?), defaultMode') { $Matches[1] }
        size = Invoke-TvShell @('wm','size')
    }
}

function Measure-TracedFocus {
    # adb shell -T gives binary stdout and a separate stderr. Never write a trace to TV storage.
    $config = @'
buffers: { size_kb: 16384 fill_policy: RING_BUFFER }
duration_ms: 16000
data_sources: { config { name: "android.surfaceflinger.frametimeline" } }
data_sources: { config { name: "linux.process_stats" process_stats_config { scan_all_processes_on_start: true } } }
data_sources: { config {
  name: "linux.ftrace"
  ftrace_config {
    ftrace_events: "sched/sched_switch"
    ftrace_events: "sched/sched_waking"
    ftrace_events: "power/cpu_frequency"
    atrace_categories: "view"
    atrace_categories: "gfx"
    atrace_categories: "input"
    atrace_categories: "dalvik"
    atrace_apps: "com.almog.nocturnetv"
  }
} }
'@
    $trace = [Diagnostics.Process]::new()
    $trace.StartInfo.FileName = $adbPath
    $trace.StartInfo.Arguments = "-s $Serial shell -T perfetto --txt -c - -o -"
    $trace.StartInfo.UseShellExecute = $false
    $trace.StartInfo.CreateNoWindow = $true
    $trace.StartInfo.RedirectStandardInput = $true
    $trace.StartInfo.RedirectStandardOutput = $true
    $trace.StartInfo.RedirectStandardError = $true
    $output = [IO.File]::Create((Join-Path $folder 'diagnostic.pftrace'))
    $started = $false
    try {
        $started = $trace.Start()
        if (!$started) { throw 'Unable to start the Perfetto capture.' }
        $errors = $trace.StandardError.ReadToEndAsync()
        $copy = $trace.StandardOutput.BaseStream.CopyToAsync($output)
        $trace.StandardInput.WriteLine($config)
        $trace.StandardInput.Close()
        Start-Sleep -Milliseconds 750
        if (!$trace.HasExited) {
            Start-TestHome | Out-Null
            Measure-Focus 'diagnostic-traced' 36
            if ($trace.HasExited) { Write-Warning 'Perfetto ended before the last sample. Check trace coverage.' }
        }
        if (!$trace.WaitForExit(21000)) { throw 'Trace transport timed out.' }
        $copy.GetAwaiter().GetResult() | Out-Null
        Set-Content -LiteralPath (Join-Path $folder 'trace-stderr.txt') -Encoding UTF8 -Value $errors.Result
        if ($trace.ExitCode -ne 0 -or $output.Length -eq 0) { throw 'Trace capture failed. See trace-stderr.txt.' }
    } finally {
        if ($started -and !$trace.HasExited) { $trace.Kill() }
        $output.Dispose()
        $trace.Dispose()
    }
}

$model = Invoke-TvShell @('getprop','ro.product.model')
if ($model -ne 'GO710FR') { throw 'Expected the paired GO710FR. No test input sent.' }
$before = Get-TestConditions
if (!$before.versionCode) { throw 'Nocturne package missing' }
$stamp = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssfffZ')
$folder = (New-Item -ItemType Directory -Path (Join-Path $Destination "$stamp-$Label") -Force).FullName
Write-Host "Local capture $folder"
$launches = @(for ($i = 0; $i -lt $Starts; $i++) { Start-TestHome })
Measure-Focus 'matched' 36
Add-MemorySample 'post-matched'
for ($i = 1; $i -le $ExtendedPasses; $i++) {
    Measure-Focus "extended-$i" 108
    Add-MemorySample "post-extended-$i"
}
for ($i = 1; $i -le $WarmPasses; $i++) {
    Measure-Focus "warm-$i" 36
    Add-MemorySample "post-warm-$i"
}
$after = Get-TestConditions
if ($Trace) {
    try { Measure-TracedFocus }
    catch { Write-Warning "Diagnostic capture incomplete. $($_.Exception.Message)"; $traceFailed = $true }
}
$inputs | Export-Csv -Encoding UTF8 -LiteralPath (Join-Path $folder 'inputs.csv')
$memory | Export-Csv -Encoding UTF8 -LiteralPath (Join-Path $folder 'memory.csv')
$medians = [ordered]@{}
foreach ($state in 'COLD','WARM','HOT') {
    $timings = @($launches | Where-Object { $_.launchState -eq $state -and $_.totalMs -gt 0 } |
        Select-Object -ExpandProperty totalMs | Sort-Object)
    if ($timings.Length) {
        $median = ($timings[[int][Math]::Floor(($timings.Length - 1) / 2)] + $timings[[int][Math]::Floor($timings.Length / 2)]) / 2
        $medians[$state] = $median
        Write-Host "$state median $median ms ($($timings.Length) positive samples)"
    }
}
$files = $frames.ToArray()
$json = & $nodePath $analyzer @files
if ($LASTEXITCODE -ne 0) { throw 'Frame analysis failed. Check raw captures.' }
$analysis = @(($json -join "`n") | ConvertFrom-Json)
$summary = [ordered]@{
    label = $Label; initial = $before; final = $after; launches = $launches; medianMs = $medians
    memory = $memory.ToArray(); passes = $analysis
}
$summary | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $folder 'summary.json') -Encoding UTF8
foreach ($pass in $analysis) {
    $c = $pass.counter
    Write-Host "$($pass.file)   $($c.janky)/$($c.rendered)   $($c.jankPercent)% jank   p95 $($c.p95ms) ms"
    foreach ($issue in $pass.warnings) { Write-Warning "$($pass.file)  $issue" }
}
if ($before.versionCode -ne $after.versionCode -or $before.displayMode -ne $after.displayMode -or
        $before.refreshHz -ne $after.refreshHz -or $before.size -ne $after.size) {
    throw 'Version or display changed. Do not compare this capture.'
}
if ($traceFailed) { throw 'Untraced measurements saved. Diagnostic trace unavailable.' }
Write-Output $folder
