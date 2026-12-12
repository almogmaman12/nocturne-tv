param(
    [string]$Sdk,
    [string]$Java = 'C:\Program Files\Android\Android Studio\jbr',
    [string]$JsonJar,
    [string]$BuildDirectory = (Join-Path $PSScriptRoot '..\build\integration-fixtures')
)

$ErrorActionPreference = 'Stop'
if (!$Sdk) {
    $adbCommand = Get-Command adb -CommandType Application -ErrorAction SilentlyContinue
    if ($adbCommand -and (Split-Path (Split-Path $adbCommand.Source) -Leaf) -eq 'platform-tools') {
        $Sdk = Split-Path (Split-Path $adbCommand.Source)
    } else {
        $Sdk = "$env:LOCALAPPDATA\Android\Sdk"
    }
}
if (!$JsonJar) {
    $jsonRoot = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1\org.json\json'
    $JsonJar = Get-ChildItem -LiteralPath $jsonRoot -Filter 'json-*.jar' -File -Recurse -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '^json-[0-9]+\.jar$' } | Sort-Object Name -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}
if (!$JsonJar -or !(Test-Path -LiteralPath $JsonJar -PathType Leaf)) {
    throw 'Provide -JsonJar with a local org.json JAR for the host test. The APK build does not use it.'
}
$platform = Join-Path $Sdk 'platforms\android-34\android.jar'
if (!(Test-Path -LiteralPath $platform -PathType Leaf)) { throw 'Could not find android-34 in the specified Android SDK.' }
$sources = Join-Path $PSScriptRoot '..\app\src\main\java\com\almog\nocturnetv'
$inputs = @('IntegrationSupport.java', 'Jellyfin.java', 'Updates.java', 'UpdateFileProvider.java') |
    ForEach-Object { Join-Path $sources $_ }
$inputs = @($inputs) + @(Join-Path $PSScriptRoot 'IntegrationFixtures.java')
New-Item -ItemType Directory -Force -Path $BuildDirectory | Out-Null
& (Join-Path $Java 'bin\javac.exe') -encoding UTF-8 --release 11 -cp "$JsonJar;$platform" -d $BuildDirectory @inputs
if ($LASTEXITCODE -ne 0) { throw "Fixture compilation failed with exit code $LASTEXITCODE" }
& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.IntegrationFixtures
if ($LASTEXITCODE -ne 0) { throw "Integration fixtures failed with exit code $LASTEXITCODE" }
