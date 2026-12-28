param(
    [Parameter(Mandatory)][string[]]$Arguments,
    [string]$Sdk = (Split-Path (Split-Path (Get-Command adb -CommandType Application).Source)),
    [string]$Java = 'C:\Program Files\Android\Android Studio\jbr',
    [string]$JsonJar,
    [string]$BuildDirectory = (Join-Path $PSScriptRoot '..\build\horizon-sdk')
)
$ErrorActionPreference = 'Stop'
if (!$JsonJar) {
    $JsonJar = Get-ChildItem (Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1\org.json\json') -Recurse -File |
        Where-Object { $_.Name -match '^json-[0-9]+\.jar$' } | Sort-Object Name -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}
if (!$JsonJar) { throw 'Specify a host org.json JAR using -JsonJar.' }
$platform = Join-Path $Sdk 'platforms\android-34\android.jar'
$source = Join-Path $PSScriptRoot '..\app\src\main\java\com\almog\nocturnetv'
$inputs = @('WallpaperCycle.java','ThemeColors.java','ThemePalette.java','PhotoLibrary.java','PhotoArchive.java','GalleryVault.java','VideoStorage.java','VideoLimits.java','ControlTiles.java','CommandSearch.java','ProfileArchive.java','ServerHealthEndpoint.java', 'RoutineEngine.java', 'AmbientPlan.java','PackDesign.java','PackScreenshot.java','ExtensionDocument.java','ExtensionRegistry.java', 'ExtensionExamples.java', 'RecoveryChange.java','RecoveryStore.java', 'PlaybackMath.java', 'LucentMotion.java', 'LocalSuggestions.java', 'PhoneDraft.java', 'LocalProfiles.java', 'LocalSpaces.java', 'SpaceTransfer.java', 'SpacePreset.java', 'HomeGrid.java', 'HomeLayouts.java', 'FolderTree.java', 'AppFolders.java','FolderRules.java', 'FolderArt.java', 'Profile.java', 'LucentThemes.java', 'LocalArtwork.java') |
    ForEach-Object { Join-Path $source $_ }
$inputs = @($inputs) + @(Join-Path $PSScriptRoot 'HorizonTool.java')
New-Item -ItemType Directory -Force -Path $BuildDirectory | Out-Null
& (Join-Path $Java 'bin\javac.exe') -encoding UTF-8 --release 8 -Xlint:-options -cp "$platform" -d $BuildDirectory @inputs
if ($LASTEXITCODE -ne 0) { throw 'SDK compilation failed.' }
& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.HorizonTool @Arguments
if ($LASTEXITCODE -ne 0) { throw 'Extension check failed.' }
