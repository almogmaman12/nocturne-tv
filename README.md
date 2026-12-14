# Nocturne TV

Nocturne TV is a native Android TV launcher for the SkyworthDigital GO710FR. It uses the Android framework and Java, with zero third-party runtime dependencies and no native ABI-specific code.

## Lucent 3.0 preview 2 · build 26

Long-press Select on a dock app and choose **Edit Home visually**. Open Widgets to browse the preview gallery. Select an installed card for size and configuration or hold Select to move. Use arrows to place, OK to accept and Back to cancel a move. The dock has independent width, style and edge controls. Move its apps and folders horizontally. Save under a new name to preserve the previous layout. Back outside a move discards the draft. Separate media and agenda shelves return after editing. Open a saved weather card to search for a city through Open-Meteo.

The [implementation tracker](LUCENT-3-PROGRESS.md) distinguishes tested paths from unfinished features. The [performance notes](reports/lucent-navigation.md) cover the updated test harness. Run `./tests/Test-Folders.ps1`, `./tests/Test-Integrations.ps1` and `node --test tests/lucent-frames.test.cjs` before packaging. The separate Home layout store is not included in legacy profile exports.

## Build on Windows

Use Android SDK Platform 34, Build Tools 36.0.0, Platform Tools, and a JDK 17 or later. The build defaults to the Android Studio bundled JDK and the SDK beside ADB when it is on PATH, or in the local app data directory. Override them using `-JavaRoot` and `-SdkRoot`.

```powershell
.\Build.ps1
Get-FileHash .\dist\NocturneTV.apk -Algorithm SHA256
```

The delivered APK already has a signing identity on this PC. Use `-InitializeSigning` only when deliberately establishing a new identity. The signer writes a local PKCS#12 file and a Windows DPAPI-encrypted password to the signing directory outside this repository. Keep both files backed up under your control. The DPAPI password file requires the original Windows account and machine context. For a portable, encrypted backup, use your own secure key management procedure before migrating machines. Losing the key prevents an in-place update with a new key.

For a later release, increment the manifest version code and change its version name. For a local test build, the script can override both with `-VersionCode` and `-VersionName`. Android uses the version code and signing certificate to decide whether it can install an update.

## Install alongside Projectivy

Connect to the paired TV using the current Wireless debugging connection address shown on the TV. Put that address into `$tv`. Build or use the signed APK in `dist`.

```powershell
adb devices -l
adb connect $tv
adb -s $tv install -r .\dist\NocturneTV.apk
adb -s $tv shell am start -n com.almog.nocturnetv/.MainActivity
```

First use Nocturne as an app. To change the active Home app, use the Launcher settings page or the verified PC-side command in [device tools](device/README.md). Opening Projectivy from the launcher merely brings it to the foreground. Verify the active Home app with the following command.

```powershell
adb -s $tv shell cmd package resolve-activity --brief --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME
```

## Updates

The launcher runs independently of the PC. Its update checker accepts an explicitly configured GitHub repository and checks release metadata. Release APKs must have a higher version code and be signed with the same key. Use the signing pipeline above, attach the APK as `nocturne-tv-<versionCode>.apk`, and provide release notes. The checker uses the GitHub asset SHA-256 digest. A private repository can use a read-only repository token configured directly on the TV. Users can verify the certificate and SHA-256 digest with the build tools and PowerShell commands above. The built-in release repository is `almogmaman12/nocturne-tv`.

Keep a local copy of the previous APK and export launcher settings before a major update. Android generally rejects signed downgrades. Restoring an older version may require reinstalling and importing settings, so preserve access to both the configuration export and the prior APK.

## Export and restore launcher settings

**Settings → Backup and restore** offers an in-app backup and portable profile files. If the TV has no document picker, select **Export to PC transfer folder**, then copy the file using the paired PC. To restore, push the file back and select **Import from PC transfer folder**. The profile contains layout and appearance preferences. Integration tokens and server settings remain in the app's private storage.

```powershell
$profileOnTv = '/sdcard/Android/data/com.almog.nocturnetv/files/Download/nocturne-settings.json'
adb -s $tv pull $profileOnTv .\nocturne-settings.json
adb -s $tv push .\nocturne-settings.json $profileOnTv
```

## Device evidence

The audit and recovery tools are in [device](device/README.md). Sanitized reports are under `reports`. Raw diagnostics stay in the workspace `work` directory because Android dumps can contain account identifiers, network details, and application logs.




## Nocturne 2.0

The [2.0 device-build report](reports/nocturne-2.0.md) covers layout previews, local artwork, TV verification, and rendering measurements.
