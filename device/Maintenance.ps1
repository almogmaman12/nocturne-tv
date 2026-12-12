[CmdletBinding(SupportsShouldProcess)]
param(
    [Parameter(Mandatory)][ValidateSet(
        'Status','OpenProjectivy','SetHome','EmergencyGoogle','ApplyPackageTrial','ApplyBackgroundTrial',
        'SetAnimation','Undo','UndoAll','RemoveNocturne'
    )][string]$Action,
    [Parameter(Mandatory)][string]$Serial,
    [string]$Adb = 'adb',
    [string]$Journal,
    [ValidateSet('Nocturne','Projectivy')][string]$Launcher,
    [ValidateSet('com.google.android.feedback','com.google.android.syncadapters.calendar',
        'jp.snowlife01.android.appkiller2')][string]$Package,
    [ValidateSet('window_animation_scale','transition_animation_scale',
        'animator_duration_scale')][string]$Setting,
    [ValidateSet('0','0.25','0.5','0.75','1','1.5','2')][string]$Value,
    [ValidatePattern('^\d{8}T\d{9}Z-[a-f0-9]{8}$')][string]$ChangeId
)

$ErrorActionPreference = 'Stop'
$projectivy = 'com.spocky.projengmenu/.ui.home.MainActivity'
$nocturne = 'com.almog.nocturnetv/.MainActivity'
$google = 'com.google.android.tvlauncher'
$backgroundTrial = 'com.rma.speedtesttv'
$backgroundOp = 'RUN_ANY_IN_BACKGROUND'
$trialPackages = @('com.google.android.feedback','com.google.android.syncadapters.calendar',
    'jp.snowlife01.android.appkiller2')
$animationKeys = @('window_animation_scale','transition_animation_scale','animator_duration_scale')
$activityPattern = '^([A-Za-z0-9_.]+)/(\.?[A-Za-z0-9_.]+)$'
$androidHome = @('-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
$enabledCommands = @('default-state','enable','disable','disable-user','disable-until-used')

function Invoke-Adb {
    param([Parameter(Mandatory)][string[]]$Command)
    $result = & $Adb -s $Serial @Command
    if ($LASTEXITCODE -ne 0) {
        throw "ADB exited with $LASTEXITCODE while running $($Command -join ' ')."
    }
    $result
}

function Normalize-Component {
    param([string]$Component)
    if ($Component -cnotmatch $activityPattern) { throw "Unexpected HOME component: $Component" }
    $packageName = $Matches[1]
    $className = $Matches[2]
    if ($className.StartsWith('.')) { $className = "$packageName$className" }
    "$packageName/$className"
}

function Get-Home {
    $lines = Invoke-Adb (@('shell','cmd','package','resolve-activity','--brief','--user',$userId) + $androidHome)
    $result = @($lines | Where-Object { "$_".Trim() -cmatch $activityPattern })
    if ($result.Count -ne 1) { throw 'Android did not return one resolved HOME activity.' }
    Normalize-Component "$($result[0])".Trim()
}

function Get-PackageState {
    param([string]$Name)
    $dump = (Invoke-Adb @('shell','dumpsys','package',$Name)) -join "`n"
    $match = [regex]::Match($dump,"(?m)^\s*User ${userId}: [^`r`n]*\binstalled=true\b[^`r`n]*\benabled=([0-4])(?:\s|$)")
    if (-not $match.Success) { throw "Can't read exact enabled state for installed package $Name." }
    $match.Groups[1].Value
}

function Get-Animation {
    param([string]$Key)
    $current = ((Invoke-Adb @('shell','settings','--user',$userId,'get','global',$Key)) -join "`n").Trim()
    if ($current -notmatch '^(null|[0-9]+(\.[0-9]+)?)$') {
        throw "Cannot represent the current value of $Key safely."
    }
    if ($current -eq 'null') { return $null }
    $current
}

function Get-BackgroundOp {
    param([string]$Name)
    if ($Name -cne $backgroundTrial) { throw 'Invalid package for background-op trial.' }
    $dump = (Invoke-Adb @('shell','cmd','appops','get','--user',$userId,$Name,$backgroundOp)) -join "`n"
    if ($dump -match '(?m)^\s*Uid mode:') {
        throw 'A UID-level override is present. A package trial would be ambiguous.'
    }
    if ($dump -match "(?m)^\s*${backgroundOp}:\s*(allow|ignore|deny|default|foreground)\b") {
        return $Matches[1]
    }
    if ($dump -match '(?m)^\s*No operations\.' -and $dump -match 'Default mode: allow') {
        return 'default'
    }
    throw "Can't determine the current setting for $Name."
}

function Get-StateValue {
    param([string]$Kind, [string]$Target)
    switch ($Kind) {
        Home { Get-Home }
        Package { Get-PackageState $Target }
        Animation { Get-Animation $Target }
        BackgroundOp { Get-BackgroundOp $Target }
        default { throw 'Unrecognized journal entry.' }
    }
}

function Set-StateValue {
    param([string]$Kind, [string]$Target, [AllowNull()][object]$NewValue)
    switch ($Kind) {
        Home {
            if ($NewValue -cnotmatch $activityPattern) { throw 'Invalid HOME component in journal.' }
            $homePackage = ($NewValue -split '/')[0]
            if ($homePackage -notin @('com.almog.nocturnetv','com.spocky.projengmenu',$google)) {
                throw "HOME package $homePackage is outside the recovery scope."
            }
            Invoke-Adb @('shell','cmd','package','set-home-activity','--user',$userId,$NewValue) | Out-Null
        }
        Package {
            if ($Target -notin ($trialPackages + $google) -or "$NewValue" -notmatch '^[0-4]$') {
                throw 'Invalid package or enabled state in journal.'
            }
            Invoke-Adb @('shell','pm',$enabledCommands[[int]$NewValue],'--user',$userId,$Target) | Out-Null
        }
        Animation {
            if ($Target -notin $animationKeys) { throw 'Invalid animation setting in journal.' }
            if ($null -eq $NewValue) {
                Invoke-Adb @('shell','settings','--user',$userId,'delete','global',$Target) | Out-Null
            } else {
                if ($NewValue -notmatch '^[0-9]+(\.[0-9]+)?$') { throw 'Invalid animation value in journal.' }
                Invoke-Adb @('shell','settings','--user',$userId,'put','global',$Target,$NewValue) | Out-Null
            }
        }
        BackgroundOp {
            if ($Target -cne $backgroundTrial -or $NewValue -cnotin @(
                'allow','ignore','deny','default','foreground')) {
                throw 'Invalid AppOp target or mode in journal.'
            }
            Invoke-Adb @('shell','cmd','appops','set','--user',$userId,$Target,$backgroundOp,$NewValue) | Out-Null
        }
    }
}

function Assert-Entry {
    param([object]$Entry)
    if ("$($Entry.userId)" -ne $userId -or $Entry.deviceIdentity -ne $deviceIdentity -or
        ($identityUsesFingerprint -and $Entry.serial -ne $Serial)) {
        throw "Change $($Entry.id) belongs to a different device or Android user."
    }
    $validTarget = switch ($Entry.kind) {
        Home { $Entry.target -ceq 'HOME' }
        Package { $Entry.target -cin ($trialPackages + $google) }
        Animation { $Entry.target -cin $animationKeys }
        BackgroundOp { $Entry.target -ceq $backgroundTrial }
        default { $false }
    }
    if (-not $validTarget) { throw "Invalid target for change $($Entry.id)." }
}

function Restore-Entry {
    param([object]$Entry,[switch]$RecoveryFromWrite)
    Assert-Entry $Entry
    $now = Get-StateValue $Entry.kind $Entry.target
    if ($now -ceq $Entry.before) {
        Write-Output "$($Entry.id) already restored"
        return
    }
    if ($now -cne $Entry.after) {
        throw "Current state differs from both values recorded by $($Entry.id). No write was made."
    }
    if ($RecoveryFromWrite -or $PSCmdlet.ShouldProcess($Entry.target,"Restore $($Entry.id)")) {
        Set-StateValue $Entry.kind $Entry.target $Entry.before
        $restored = Get-StateValue $Entry.kind $Entry.target
        if ($restored -cne $Entry.before) {
            throw "Unable to verify restoration of $($Entry.id)."
        }
        Write-Output "$($Entry.id) restored"
    }
}

function Add-Change {
    param([string]$Kind,[string]$Target,[AllowNull()][object]$NewValue,[switch]$Approved)
    $previous = Get-StateValue $Kind $Target
    if ($previous -ceq $NewValue) {
        Write-Output "$Target already has its requested value"
        return
    }
    if ($Kind -eq 'Home' -and ($previous -split '/')[0] -notin @(
        'com.spocky.projengmenu','com.almog.nocturnetv',$google)) {
        throw 'The current HOME activity is outside the recovery scope.'
    }
    if (-not $Approved -and -not $PSCmdlet.ShouldProcess($Target,"Set $Kind to $NewValue")) { return }

    $null = New-Item -ItemType Directory -Force -Path $Journal
    $id = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssfffZ') + '-' +
        [guid]::NewGuid().ToString('N').Substring(0,8)
    $entry = [pscustomobject]@{
        schema = 1
        id = $id
        serial = $Serial
        deviceIdentity = $deviceIdentity
        userId = $userId
        kind = $Kind
        target = $Target
        before = $previous
        after = $NewValue
    }
    $path = Join-Path $Journal "$id.json"
    $temporaryPath = "$path.tmp"
    $entry | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $temporaryPath -Encoding UTF8
    Move-Item -LiteralPath $temporaryPath -Destination $path
    try {
        Set-StateValue $Kind $Target $NewValue
        $actual = Get-StateValue $Kind $Target
        if ($actual -cne $NewValue) { throw 'The requested value did not take effect.' }
    } catch {
        try { Restore-Entry $entry -RecoveryFromWrite } catch { Write-Warning "Check the recovery journal before retrying. $_" }
        throw
    }
    $entry
}

if ($Action -notin @('Status','OpenProjectivy') -and -not $Journal) {
    throw 'Pass -Journal with a local directory before changing or restoring state.'
}
$userId = ((Invoke-Adb @('shell','am','get-current-user')) -join '').Trim()
if ($userId -notmatch '^\d+$') { throw 'Unable to identify the current Android user.' }
$deviceIdentity = ((Invoke-Adb @('shell','getprop','ro.serialno')) -join '').Trim()
$identityUsesFingerprint = -not $deviceIdentity
if (-not $deviceIdentity) {
    $deviceIdentity = ((Invoke-Adb @('shell','getprop','ro.build.fingerprint')) -join '').Trim()
}
if (-not $deviceIdentity) { throw 'Unable to identify the device.' }

switch ($Action) {
    Status {
        Get-Home
        Invoke-Adb (@('shell','cmd','package','query-activities','--brief','--user',$userId) + $androidHome)
    }
    OpenProjectivy { Invoke-Adb @('shell','am','start','--user',$userId,'-n',$projectivy) }
    SetHome {
        if (-not $Launcher) { throw 'Pass -Launcher Nocturne or Projectivy.' }
        $component = if ($Launcher -eq 'Nocturne') { $nocturne } else { $projectivy }
        Add-Change Home 'HOME' (Normalize-Component $component)
    }
    EmergencyGoogle {
        # Discover the exact firmware activity after enabling its package.
        if (-not $PSCmdlet.ShouldProcess($google,'Enable and select the emergency Google HOME activity')) { break }
        $packageChange = Add-Change Package $google '1' -Approved
        try {
            $lines = Invoke-Adb (@('shell','cmd','package','query-activities','--brief','--user',$userId) +
                $androidHome + @('-p',$google))
            $components = @($lines | Where-Object {
                "$_".Trim() -cmatch $activityPattern -and $Matches[1] -ceq $google
            })
            if ($components.Count -ne 1) { throw 'The firmware did not expose a single Google HOME activity.' }
            Add-Change Home 'HOME' (Normalize-Component "$($components[0])".Trim()) -Approved
            $packageChange
        } catch {
            if ($packageChange -and $packageChange -isnot [string]) {
                try { Restore-Entry $packageChange -RecoveryFromWrite } catch { Write-Warning $_ }
            }
            throw
        }
    }
    ApplyPackageTrial {
        if (-not $Package) { throw 'Pass a reviewed -Package from the documented list.' }
        Add-Change Package $Package '3'
    }
    ApplyBackgroundTrial {
        Add-Change BackgroundOp $backgroundTrial 'ignore'
    }
    SetAnimation {
        if (-not $Setting -or '' -eq $Value) { throw 'Pass both -Setting and -Value.' }
        Add-Change Animation $Setting $Value
    }
    Undo {
        if (-not $ChangeId) { throw 'Pass -ChangeId from the journal.' }
        $entry = Get-Content -Raw -LiteralPath (Join-Path $Journal "$ChangeId.json") | ConvertFrom-Json
        Restore-Entry $entry
    }
    UndoAll {
        $files = Get-ChildItem -LiteralPath $Journal -File -Filter '*.json' | Sort-Object Name -Descending
        $groups = [ordered]@{}
        foreach ($file in $files) {
            $entry = Get-Content -Raw -LiteralPath $file.FullName | ConvertFrom-Json
            Assert-Entry $entry
            if (-not $groups.Contains($entry.target)) {
                $groups.Add($entry.target, [Collections.Generic.List[object]]::new())
            }
            $groups[$entry.target].Add($entry)
        }
        $pending = foreach ($entries in $groups.Values) {
            $original = $entries[$entries.Count - 1].PSObject.Copy()
            $now = Get-StateValue $original.kind $original.target
            if ($now -cne $original.before) {
                $observed = @($entries | Where-Object { $_.after -ceq $now })
                if (-not $observed.Count) {
                    throw "The current value of $($original.target) falls outside this journal."
                }
                $original.after = $now
                $original
            }
        }
        foreach ($entry in $pending) {
            Restore-Entry $entry
        }
    }
    RemoveNocturne {
        $nocturnePackage = ($nocturne -split '/')[0]
        $installed = @(Invoke-Adb @('shell','pm','list','packages','--user',$userId,$nocturnePackage))
        if ($installed -cnotcontains "package:$nocturnePackage") {
            Write-Output 'Nocturne is already absent for the active user.'
            break
        }
        if (-not $PSCmdlet.ShouldProcess($nocturnePackage,'Remove Nocturne for the active user and retain its data')) { break }
        if ((Get-Home) -ceq (Normalize-Component $nocturne)) {
            Add-Change Home 'HOME' (Normalize-Component $projectivy) -Approved
        }
        $result = Invoke-Adb @('shell','pm','uninstall','-k','--user',$userId,$nocturnePackage)
        if ($result -cnotcontains 'Success') { throw 'Android did not confirm Nocturne removal.' }
        Write-Output 'Nocturne was removed for the active user. Android was instructed to retain its data.'
    }
}
