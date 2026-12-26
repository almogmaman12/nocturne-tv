param(
    [string]$SdkRoot,
    [string]$JavaRoot = 'C:\Program Files\Android\Android Studio\jbr',
    [string]$SigningDirectory = (Join-Path $PSScriptRoot '..\..\work\nocturne-signing'),
    [int]$VersionCode = 0,
    [string]$VersionName = '',
    [switch]$DeviceLab,
    [switch]$InitializeSigning
)
$ErrorActionPreference = 'Stop'
if (!$SdkRoot) {
    $adbCommand = Get-Command adb -CommandType Application -ErrorAction SilentlyContinue
    if ($adbCommand -and (Split-Path (Split-Path $adbCommand.Source) -Leaf) -eq 'platform-tools') {
        $SdkRoot = Split-Path (Split-Path $adbCommand.Source)
    } else {
        $SdkRoot = "$env:LOCALAPPDATA\Android\Sdk"
    }
}
function Invoke-BuildTool {
    param([string]$Program, [string[]]$Arguments)
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed with exit code $LASTEXITCODE" }
}
$env:JAVA_HOME = $JavaRoot
$env:Path = "$(Join-Path $JavaRoot 'bin');$env:Path"
$tools = Join-Path $SdkRoot 'build-tools\36.0.0'
$platform = Join-Path $SdkRoot 'platforms\android-34\android.jar'
$zxing = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1\com.google.zxing\core\3.5.3\ca1349214a356cd7958651b2d5a0e1f3811a9c4b\core-3.5.3.jar'
if (!(Test-Path $zxing) -or (Get-FileHash $zxing).Hash -ne '8D8064C1636FDAEF7189DD9055C7D59950A8940A12F2293956446EC3C109FD82') {
    throw 'Verified ZXing core 3.5.3 required in Gradle cache. See README.'
}
$source = Join-Path $PSScriptRoot 'app\src\main'
$build = Join-Path $PSScriptRoot ('build\run-' + [Guid]::NewGuid().ToString('N'))
$classes = Join-Path $build 'classes'
$dex = Join-Path $build 'dex'
$dist = Join-Path $PSScriptRoot 'dist'
foreach ($path in @($classes, $dex, $dist)) { New-Item -ItemType Directory -Force -Path $path | Out-Null }
$key = Join-Path $SigningDirectory 'nocturne.p12'
$secret = Join-Path $SigningDirectory 'password.dpapi'
if (!(Test-Path -LiteralPath $key) -and !(Test-Path -LiteralPath $secret)) {
    if (!$InitializeSigning) { throw 'Signing identity unavailable. Use -InitializeSigning for a first build only.' }
    New-Item -ItemType Directory -Force -Path $SigningDirectory | Out-Null
    $password = [Guid]::NewGuid().ToString('N') + [Guid]::NewGuid().ToString('N')
    ConvertTo-SecureString $password -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -LiteralPath $secret
    $env:NOCTURNE_KEY_PASSWORD = $password
    try {
        Invoke-BuildTool 'keytool.exe' @('-genkeypair','-alias','nocturne','-keyalg','RSA','-keysize','3072','-validity','10000','-dname','CN=Nocturne TV','-storetype','PKCS12','-keystore',$key,'-storepass:env','NOCTURNE_KEY_PASSWORD')
    } finally { Remove-Item Env:NOCTURNE_KEY_PASSWORD }
}
if (!(Test-Path -LiteralPath $key) -or !(Test-Path -LiteralPath $secret)) { throw 'Incomplete signing identity. Restore both signing files from backup.' }
$flat = Join-Path $build 'resources.zip'
$raw = Join-Path $build 'raw.apk'
$aligned = Join-Path $build 'aligned.apk'
$aapt = Join-Path $tools 'aapt2.exe'
Invoke-BuildTool $aapt @('compile','--dir',(Join-Path $source 'res'),'-o',$flat)
$manifest = Join-Path $source 'AndroidManifest.xml'
if ($DeviceLab) { $manifest = Join-Path $PSScriptRoot 'tests/device/AndroidManifest.xml' }
$link = @('link','-I',$platform,'--manifest',$manifest,'--java',$build,'-o',$raw,$flat)
if ($DeviceLab) { $link += @('--rename-manifest-package','com.almog.nocturnetv.lab','-A',(Join-Path $PSScriptRoot 'tests/device/assets')) }
if ($VersionCode -gt 0) { $link += @('--version-code',[string]$VersionCode) }
if ($VersionName) { $link += @('--version-name',$VersionName) }
Invoke-BuildTool $aapt $link
$sources = @(Get-ChildItem -LiteralPath (Join-Path $source 'java'),(Join-Path $build 'com') -Filter '*.java' -Recurse | ForEach-Object FullName)
if ($DeviceLab) { $sources += Join-Path $PSScriptRoot 'tests/device/DeviceLab.java' }
Invoke-BuildTool 'javac.exe' (@('--release','8','-encoding','UTF-8','-classpath',"$platform;$zxing",'-d',$classes) + $sources)
$classesJar = Join-Path $build 'classes.jar'
Invoke-BuildTool 'jar.exe' @('cf',$classesJar,'-C',$classes,'.')
Invoke-BuildTool (Join-Path $tools 'd8.bat') @('--min-api','28','--lib',$platform,'--output',$dex,$classesJar,$zxing)
Add-Type -AssemblyName System.IO.Compression.FileSystem
$apkArchive = [IO.Compression.ZipFile]::Open($raw, [IO.Compression.ZipArchiveMode]::Update)
try {
    foreach ($dexFile in Get-ChildItem -LiteralPath $dex -Filter '*.dex') {
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($apkArchive, $dexFile.FullName, $dexFile.Name) | Out-Null
    }
} finally { $apkArchive.Dispose() }
Invoke-BuildTool (Join-Path $tools 'zipalign.exe') @('-f','4',$raw,$aligned)
$secure = (Get-Content -Raw -LiteralPath $secret).Trim() | ConvertTo-SecureString
$handle = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
$signed = Join-Path $build 'signed.apk'
try {
    $env:NOCTURNE_KEY_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($handle)
    Invoke-BuildTool (Join-Path $tools 'apksigner.bat') @('sign','--ks',$key,'--ks-key-alias','nocturne','--ks-pass','env:NOCTURNE_KEY_PASSWORD','--out',$signed,$aligned)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($handle)
    Remove-Item Env:NOCTURNE_KEY_PASSWORD
}
Invoke-BuildTool (Join-Path $tools 'apksigner.bat') @('verify','--verbose','--print-certs',$signed)
$published = Join-Path $dist 'NocturneTV.apk'
if ($DeviceLab) { $published = Join-Path $dist 'NocturneLab.apk' }
Copy-Item -LiteralPath $signed -Destination $published -Force
Get-FileHash -LiteralPath $published -Algorithm SHA256



