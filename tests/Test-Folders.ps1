param(
    [string]$Sdk = (Split-Path (Split-Path (Get-Command adb -CommandType Application).Source)),
    [string]$Java = 'C:\Program Files\Android\Android Studio\jbr',
    [string]$JsonJar,
    [string]$BuildDirectory = (Join-Path $PSScriptRoot '..\build\folder-fixtures')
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
$inputs = @('NotificationJournal.java','ProfileAccess.java','PhoneRoutines.java','WallpaperCycle.java','ThemeColors.java','ThemePalette.java','GlassContrast.java','DrawerGrid.java','CropBounds.java','PhotoLibrary.java','PhotoArchive.java','GalleryVault.java','VideoStorage.java','VideoLimits.java','ControlTiles.java','WidgetCatalog.java','ProfileArchive.java','ProfileBackups.java','HomeAssistantEndpoint.java','ArtworkRecovery.java','TimedLyrics.java','CommandSearch.java','ServerHealthEndpoint.java', 'RoutineEngine.java', 'ExtensionOptions.java','AmbientPlan.java','PackDesign.java','PackScreenshot.java','ExtensionDocument.java','ExtensionRegistry.java', 'ExtensionExamples.java', 'RecoveryChange.java','RecoveryStore.java', 'PlaybackMath.java', 'LucentMotion.java', 'LocalSuggestions.java', 'PhoneDraft.java', 'LocalProfiles.java', 'LocalSpaces.java', 'SpaceTransfer.java', 'SpacePreset.java', 'HomeGrid.java', 'HomeLayouts.java', 'FolderTree.java', 'AppFolders.java','FolderRules.java', 'FolderArt.java', 'Profile.java', 'LucentThemes.java', 'LocalArtwork.java') |
    ForEach-Object { Join-Path $source $_ }
$inputs = @($inputs) + @(Join-Path $PSScriptRoot 'FolderFixtures.java')
$inputs += @('AmbientPlanFixtures.java','VisualPackFixtures.java','ExtensionDocumentFixtures.java','ThemeColorFixtures.java','ThemePaletteFixtures.java','GlassContrastFixtures.java','DrawerGridFixtures.java','WallpaperCycleFixtures.java','LayoutPersistenceFixtures.java','RecoveryChangeFixtures.java','CropBoundsFixtures.java','PhotoArchiveFixtures.java','PhotoLibraryFixtures.java','VideoLimitFixtures.java','VideoStorageFixtures.java','FolderRuleFixtures.java','NotificationJournalFixtures.java','ProfileAccessFixtures.java','ProfileVisibilityFixtures.java','PhoneRoutineFixtures.java','WidgetCatalogFixtures.java','ProfileArchiveFixtures.java','ProfileBackupFixtures.java','HomeAssistantFixtures.java','FolderTreeFixtures.java','LyricsFixtures.java','RecoveryFixtures.java','ServerHealthFixtures.java', 'RoutineFixtures.java', 'ExtensionFixtures.java', 'SpaceFixtures.java','CompanionFixtures.java','fixtures/android/content/Context.java','fixtures/android/content/SharedPreferences.java') | ForEach-Object { Join-Path $PSScriptRoot $_ }
New-Item -ItemType Directory -Force -Path $BuildDirectory | Out-Null
& (Join-Path $Java 'bin\javac.exe') -encoding UTF-8 --release 8 -cp "$platform" -d $BuildDirectory @inputs
if ($LASTEXITCODE -ne 0) { throw 'Could not compile folder fixtures.' }
& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.FolderFixtures
if ($LASTEXITCODE -ne 0) { throw 'Folder fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.CompanionFixtures
if ($LASTEXITCODE -ne 0) { throw 'Companion fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.SpaceFixtures
if ($LASTEXITCODE -ne 0) { throw 'Space fixtures failed.' }

Push-Location (Join-Path $PSScriptRoot '..')
try {
    & (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.ExtensionFixtures
    if ($LASTEXITCODE -ne 0) { throw 'Extension fixtures failed.' }
} finally { Pop-Location }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.RoutineFixtures
if ($LASTEXITCODE -ne 0) { throw 'Routine fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.ServerHealthFixtures
if ($LASTEXITCODE -ne 0) { throw 'Server endpoint fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.RecoveryFixtures
if ($LASTEXITCODE -ne 0) { throw 'Recovery fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.LyricsFixtures
if ($LASTEXITCODE -ne 0) { throw 'Lyrics fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.FolderTreeFixtures
if ($LASTEXITCODE -ne 0) { throw 'Folder tree fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.HomeAssistantFixtures
if ($LASTEXITCODE -ne 0) { throw 'Home Assistant fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.ProfileArchiveFixtures
if ($LASTEXITCODE -ne 0) { throw 'ProfileArchiveFixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.ProfileBackupFixtures
if ($LASTEXITCODE -ne 0) { throw 'ProfileBackupFixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.WidgetCatalogFixtures
if ($LASTEXITCODE -ne 0) { throw 'Widget catalog fixtures failed.' }

& (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" com.almog.nocturnetv.PhoneRoutineFixtures
if ($LASTEXITCODE -ne 0) { throw 'Companion routine fixtures failed.' }

foreach ($class in 'AmbientPlanFixtures','VisualPackFixtures','ExtensionDocumentFixtures','ThemeColorFixtures','ThemePaletteFixtures','GlassContrastFixtures','DrawerGridFixtures','WallpaperCycleFixtures','LayoutPersistenceFixtures','RecoveryChangeFixtures','CropBoundsFixtures','PhotoArchiveFixtures','PhotoLibraryFixtures','VideoLimitFixtures','VideoStorageFixtures','NotificationJournalFixtures','FolderRuleFixtures','ProfileAccessFixtures','ProfileVisibilityFixtures') {
    & (Join-Path $Java 'bin\java.exe') -cp "$BuildDirectory;$JsonJar;$platform" "com.almog.nocturnetv.$class"
    if ($LASTEXITCODE -ne 0) { throw "$class failed." }
}
