[CmdletBinding()]
param(
    [Parameter(Mandatory,Position=0)][ValidateCount(1,20)][string[]]$Runs
)

$ErrorActionPreference = 'Stop'

function Get-Median {
    param([object[]]$Numbers)
    $values = @($Numbers | Where-Object { $_ -ne '' -and $null -ne $_ } |
        ForEach-Object { [double]$_ } | Sort-Object)
    if (-not $values.Count) { return }
    $index = [Math]::Floor($values.Count / 2)
    if ($values.Count % 2) { return $values[$index] }
    ($values[$index - 1] + $values[$index]) / 2
}

function Get-LaunchGroups {
    param([object[]]$Launches,[string]$NamePattern)
    foreach ($state in @('COLD','WARM','HOT')) {
        $records = @($Launches | Where-Object { $_.name -like $NamePattern -and $_.launchState -ceq $state })
        if ($records.Count) {
            $name = $state.ToLowerInvariant()
            [pscustomobject]@{ state = $name; count = $records.Count; medianTotalMs = Get-Median $records.totalMs }
        }
    }
}

foreach ($run in $Runs) {
    $samples = @(Import-Csv -LiteralPath (Join-Path $run 'samples.csv'))
    if (-not $samples.Count) { throw "No complete sample rows in $run." }
    $launches = @(Import-Csv -LiteralPath (Join-Path $run 'launches.csv'))
    $homeFile = Join-Path $run 'resolved-home.txt'
    $resolvedHome = if (Test-Path -LiteralPath $homeFile) {
        Get-Content -LiteralPath $homeFile |
            Where-Object { $_.Trim() -cmatch '^[A-Za-z0-9_.]+/[A-Za-z0-9_.]+$' } |
            Select-Object -Last 1
    }
    $gfxPath = Join-Path $run 'gfx-after.txt'
    $frames = if (Test-Path -LiteralPath $gfxPath) {
        $log = Get-Content -LiteralPath $gfxPath -Raw
        $frameCount = [regex]::Match($log,'(?m)^Total frames rendered:\s*(\d+)').Groups[1].Value
        $jankPercent = [regex]::Match($log,'(?m)^Janky frames:\s*\d+\s*\(([0-9.]+)%\)').Groups[1].Value
        $p95 = [regex]::Match($log,'(?m)^95th percentile:\s*(\d+)ms').Groups[1].Value
        if ($frameCount) {
            [pscustomobject]@{
                rendered = [int]$frameCount
                jankPercent = if ($jankPercent) { [double]$jankPercent }
                p95ms = if ($p95) { [int]$p95 }
            }
        }
    }
    [pscustomobject]@{
        run = Split-Path -Leaf $run
        sampleCount = $samples.Count
        resolvedHome = $resolvedHome
        medianMemAvailableKiB = Get-Median $samples.memAvailableKiB
        medianSwapUsedKiB = Get-Median $samples.swapUsedKiB
        medianLauncherPssKiB = Get-Median $samples.launcherPssKiB
        medianCpuBusyPercent = Get-Median $samples.cpuBusyPercent
        swapInPages = [int64]$samples[-1].swapInPages - [int64]$samples[0].swapInPages
        swapOutPages = [int64]$samples[-1].swapOutPages - [int64]$samples[0].swapOutPages
        launchApplications = @(Get-LaunchGroups $launches '*-open-application')
        returnToLauncher = @(Get-LaunchGroups $launches '*-return-launcher')
        frameStats = $frames
    }
}
