[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Serial,
    [Parameter(Mandatory)][string]$Destination,
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9_-]+$')][string]$Label,
    [Parameter(Mandatory)][ValidateSet('Projectivy','Nocturne')][string]$Launcher,
    [ValidatePattern('^[A-Za-z0-9_.]+/\.?[A-Za-z0-9_.]+$')][string]$ApplicationActivity,
    [ValidateRange(1,20)][int]$Samples = 5,
    [ValidateRange(1,60)][int]$IntervalSeconds = 10,
    [ValidateRange(0,30)][int]$NavigationRepeats = 10,
    [string]$Adb = 'adb'
)

$ErrorActionPreference = 'Stop'
$package = if ($Launcher -eq 'Projectivy') { 'com.spocky.projengmenu' } else { 'com.almog.nocturnetv' }
$activity = if ($Launcher -eq 'Projectivy') { "$package/.ui.home.MainActivity" } else { "$package/.MainActivity" }
$stamp = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssfffZ')
$folder = New-Item -ItemType Directory -Path (Join-Path $Destination "$stamp-$Label") -Force

function Record-Adb {
    param([string]$Name, [string[]]$Command)
    $lines = & $Adb -s $Serial @Command 2>&1
    $code = $LASTEXITCODE
    $log = $lines -join "`n"
    Set-Content -LiteralPath (Join-Path $folder.FullName "$Name.txt") -Value $log -Encoding UTF8
    if ($code -ne 0 -or $log -match '(?m)^(Error:|Exception occurred while executing)') {
        throw "ADB command failed. See $($folder.FullName)\$Name.txt."
    }
    $log
}

function Get-Number {
    param([string]$Log,[string]$Pattern)
    $match = [regex]::Match($Log,$Pattern)
    if ($match.Success) { [int64]($match.Groups[1].Value -replace ',','') }
}

function Start-ActivitySample {
    param([string]$Name,[string]$Component)
    $log = Record-Adb $Name @('shell','am','start','-W','--user',$userId,'-n',$Component)
    $kind = [regex]::Match($log,'(?m)^LaunchState:\s*(\w+)').Groups[1].Value
    if ($log -notmatch '(?m)^Status: ok\s*$') { $kind = 'unknown' }
    [pscustomobject]@{
        name = $Name
        launchState = $kind
        totalMs = Get-Number $log '(?m)^TotalTime:\s*(\d+)'
        adbWaitMs = Get-Number $log '(?m)^WaitTime:\s*(\d+)'
    }
}

$userId = (Record-Adb 'user' @('shell','am','get-current-user')).Trim()
if ($userId -notmatch '^\d+$') { throw 'Unable to identify the current Android user.' }
Record-Adb 'resolved-home' @('shell','cmd','package','resolve-activity','--brief',
    '--user',$userId,'-a','android.intent.action.MAIN','-c','android.intent.category.HOME') | Out-Null
Record-Adb 'thermal-initial' @('shell','dumpsys','thermalservice') | Out-Null
$launches = [Collections.Generic.List[object]]::new()
$launches.Add((Start-ActivitySample 'open-launcher' $activity))
Start-Sleep -Seconds $IntervalSeconds
$previousCpu = $null
$rows = for ($i = 1; $i -le $Samples; $i++) {
    if ($i -gt 1) { Start-Sleep -Seconds $IntervalSeconds }
    $cpu = Record-Adb "$i-procstat" @('shell','cat','/proc/stat')
    $cpuLine = ($cpu -split "`n")[0].Trim()
    $fields = @($cpuLine -split '\s+' | Select-Object -Skip 1)
    if ($fields.Count -lt 8 -or $fields[0] -notmatch '^\d+$') {
        throw 'Unexpected /proc/stat format.'
    }
    $sum = ($fields[0..7] | ForEach-Object { [int64]$_ } | Measure-Object -Sum).Sum
    $idle = [int64]$fields[3] + [int64]$fields[4]
    $busyPercent = if ($null -ne $previousCpu -and $sum -gt $previousCpu.sum) {
        [Math]::Round(100.0 * (1.0 - ($idle - $previousCpu.idle) / ($sum - $previousCpu.sum)),2)
    }
    $previousCpu = @{ sum = $sum; idle = $idle }
    $memory = Record-Adb "$i-meminfo" @('shell','cat','/proc/meminfo')
    $vm = Record-Adb "$i-vmstat" @('shell','cat','/proc/vmstat')
    $pss = Record-Adb "$i-launcher-pss" @('shell','dumpsys','meminfo',$package)
    $foreground = Record-Adb "$i-foreground" @('shell','dumpsys','activity','activities')
    if ($foreground -notmatch "(?m)^\s*topResumedActivity=.*\b$([regex]::Escape($package))/") {
        throw "The $Launcher activity wasn't in the foreground for sample $i."
    }
    $swapTotal = Get-Number $memory '(?m)^SwapTotal:\s*(\d+)'
    $swapFree = Get-Number $memory '(?m)^SwapFree:\s*(\d+)'
    [pscustomobject]@{
        sample = $i
        memAvailableKiB = Get-Number $memory '(?m)^MemAvailable:\s*(\d+)'
        swapUsedKiB = $swapTotal - $swapFree
        launcherPssKiB = Get-Number $pss 'TOTAL PSS:\s*([0-9,]+)'
        cpuBusyPercent = $busyPercent
        swapInPages = Get-Number $vm '(?m)^pswpin\s+(\d+)'
        swapOutPages = Get-Number $vm '(?m)^pswpout\s+(\d+)'
        majorFaults = Get-Number $vm '(?m)^pgmajfault\s+(\d+)'
    }
}
$rows | Export-Csv -LiteralPath (Join-Path $folder.FullName 'samples.csv') -Encoding UTF8 -NoTypeInformation
Record-Adb 'system-pss' @('shell','dumpsys','meminfo') | Out-Null
Record-Adb 'processes' @('shell','ps','-A','-o','PID,PPID,USER,RSS,NAME') | Out-Null
if ($ApplicationActivity) {
    for ($i = 1; $i -le $Samples; $i++) {
        $launches.Add((Start-ActivitySample "$i-open-application" $ApplicationActivity))
        Start-Sleep -Seconds 2
        $launches.Add((Start-ActivitySample "$i-return-launcher" $activity))
        Start-Sleep -Seconds 2
    }
}
$launches | Export-Csv -LiteralPath (Join-Path $folder.FullName 'launches.csv') -Encoding UTF8 -NoTypeInformation
if ($NavigationRepeats -gt 0) {
    Record-Adb 'gfx-before' @('shell','dumpsys','gfxinfo',$package,'reset') | Out-Null
    for ($i = 1; $i -le $NavigationRepeats; $i++) {
        Record-Adb "$i-dpad" @('shell','input','keyevent','KEYCODE_DPAD_RIGHT','KEYCODE_DPAD_LEFT') | Out-Null
        Start-Sleep -Milliseconds 300
    }
    Start-Sleep -Seconds 1
    Record-Adb 'gfx-after' @('shell','dumpsys','gfxinfo',$package,'framestats') | Out-Null
}
Record-Adb 'thermal-final' @('shell','dumpsys','thermalservice') | Out-Null
Write-Output $folder.FullName
