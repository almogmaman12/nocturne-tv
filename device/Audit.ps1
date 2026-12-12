[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Serial,
    [Parameter(Mandatory)][string]$Destination,
    [string]$Adb = 'adb',
    [ValidateRange(1,20)][int]$Samples = 3,
    [ValidateRange(0,300)][int]$SampleIntervalSeconds = 10
)

$ErrorActionPreference = 'Stop'
$state = & $Adb -s $Serial get-state
if ($LASTEXITCODE -ne 0 -or ($state -join '').Trim() -ne 'device') {
    throw 'The specified ADB device is unavailable.'
}

$timestamp = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssfffZ')
$folder = New-Item -ItemType Directory -Path (Join-Path $Destination $timestamp) -Force
$inventory = [Collections.Generic.List[object]]::new()

function Save-Diagnostic {
    param([string]$Name, [string[]]$Command)
    $path = Join-Path $folder.FullName "$Name.txt"
    $started = (Get-Date).ToUniversalTime().ToString('o')
    # Preserve stdout exactly enough for package/setting recovery. Keep errors separate.
    $stdout = & $Adb -s $Serial @Command 2> (Join-Path $folder.FullName "$Name.stderr")
    $exitCode = $LASTEXITCODE
    @($stdout) | Set-Content -LiteralPath $path -Encoding UTF8
    if (-not (Test-Path -LiteralPath $path)) {
        New-Item -ItemType File -Path $path | Out-Null
    }
    $inventory.Add([pscustomobject]@{
        name = $Name
        command = $Command
        startedUtc = $started
        exitCode = $exitCode
    })
}

Save-Diagnostic 'android-user' @('shell','am','get-current-user')
$userId = (Get-Content -LiteralPath (Join-Path $folder.FullName 'android-user.txt') -Raw).Trim()
if ($userId -notmatch '^\d+$') { throw 'Unable to determine the current Android user.' }

$checks = [ordered]@{
    properties = @('shell','getprop')
    uname = @('shell','uname','-a')
    cpuinfo = @('shell','cat','/proc/cpuinfo')
    'cpu-frequency' = @('shell','for f in /sys/devices/system/cpu/cpufreq/policy*/*freq; do echo "$f"; cat "$f"; done')
    'package-inventory' = @('shell','pm','list','packages','--user',$userId,'-f','-i','-U','--show-versioncode')
    'packages-enabled' = @('shell','pm','list','packages','--user',$userId,'-e')
    'packages-disabled' = @('shell','pm','list','packages','--user',$userId,'-d')
    'package-state-and-permissions' = @('shell','dumpsys','package')
    'app-ops' = @('shell','dumpsys','appops')
    'global-settings' = @('shell','settings','--user',$userId,'list','global')
    'secure-settings' = @('shell','settings','--user',$userId,'list','secure')
    'system-settings' = @('shell','settings','--user',$userId,'list','system')
    'resolved-home' = @('shell','cmd','package','resolve-activity','--brief','--user',$userId,'-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
    'home-role' = @('shell','cmd','role','get-role-holders','--user',$userId,'android.app.role.HOME')
    'home-candidates' = @('shell','cmd','package','query-activities','--brief','--user',$userId,'-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
    accessibility = @('shell','dumpsys','accessibility')
    screensaver = @('shell','dumpsys','dreams')
    input = @('shell','dumpsys','input')
    'input-method' = @('shell','dumpsys','input_method')
    display = @('shell','dumpsys','display')
    surfaceflinger = @('shell','dumpsys','SurfaceFlinger')
    'display-size' = @('shell','wm','size')
    'display-density' = @('shell','wm','density')
    'storage-usage' = @('shell','df','-h')
    'storage-statistics' = @('shell','dumpsys','storaged')
    'disk-statistics' = @('shell','cat','/proc/diskstats')
    thermal = @('shell','dumpsys','thermalservice')
    connectivity = @('shell','dumpsys','connectivity')
    'network-routes' = @('shell','ip','route')
    'network-counters' = @('shell','cat','/proc/net/dev')
    wifi = @('shell','dumpsys','wifi')
    bluetooth = @('shell','dumpsys','bluetooth_manager')
    hdmi = @('shell','dumpsys','hdmi_control')
    audio = @('shell','dumpsys','audio')
    power = @('shell','dumpsys','power')
    jobs = @('shell','dumpsys','jobscheduler')
    alarms = @('shell','dumpsys','alarm')
    services = @('shell','dumpsys','activity','services')
    processes = @('shell','dumpsys','activity','processes')
    'process-table' = @('shell','ps','-A','-o','PID,PPID,USER,%CPU,RSS,NAME')
    exits = @('shell','dumpsys','activity','exit-info')
    'projectivy-rendering' = @('shell','dumpsys','gfxinfo','com.spocky.projengmenu','framestats')
    'android-log' = @('logcat','-d','-b','main','-b','system','-b','events','-b','crash','-v','threadtime','-t','2500')
}
foreach ($name in $checks.Keys) { Save-Diagnostic $name $checks[$name] }

for ($sample = 1; $sample -le $Samples; $sample++) {
    if ($sample -gt 1 -and $SampleIntervalSeconds -gt 0) {
        Start-Sleep -Seconds $SampleIntervalSeconds
    }
    Save-Diagnostic "$sample-meminfo" @('shell','cat','/proc/meminfo')
    Save-Diagnostic "$sample-pss" @('shell','dumpsys','meminfo')
    Save-Diagnostic "$sample-memory-pressure" @('shell','cat','/proc/pressure/memory')
    Save-Diagnostic "$sample-swap" @('shell','cat','/proc/swaps')
    Save-Diagnostic "$sample-vmstat" @('shell','cat','/proc/vmstat')
    Save-Diagnostic "$sample-cpu" @('shell','dumpsys','cpuinfo')
    Save-Diagnostic "$sample-proc-stat" @('shell','cat','/proc/stat')
    Save-Diagnostic "$sample-foreground" @('shell','dumpsys','activity','activities')
}

[pscustomobject]@{
    schema = 1
    serial = $Serial
    userId = $userId
    createdUtc = $timestamp
    commands = $inventory.ToArray()
} | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $folder.FullName 'manifest.json') -Encoding UTF8

$failed = @($inventory | Where-Object exitCode -ne 0)
if ($failed.Count) { Write-Warning "Unavailable diagnostics: $($failed.name -join ', ')" }
Write-Output $folder.FullName
