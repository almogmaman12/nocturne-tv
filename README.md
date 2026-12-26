# Nocturne TV

**Current evaluation build 40 · Horizon developer preview 8.** Read [the guide](USER-GUIDE.md), [recovery](BACKUP-RECOVERY.md), [extension SDK](EXTENSIONS.md), [test matrix](TEST-MATRIX.md) and [open work](NEXT-STEPS.md) for the current scope. Earlier version sections describe the original milestones.

Nocturne TV is a native Android TV launcher for the SkyworthDigital GO710FR. It uses the Android framework and Java, with no native ABI-specific code. Preview 3 adds the Apache-2.0 licensed ZXing Core library for QR encoding.

## Lucent 3.0 RC 1 · build 28

Open **Control Center → Phone companion** or **Settings → Home → Phone companion**. Use the same trusted Wi-Fi or Ethernet LAN. The TV starts a local HTTPS listener only while you use this feature. No PC or cloud account is needed.

1. Scan the TV QR within two minutes. The TV generates its own local HTTPS certificate, so a browser may show a trust warning. Verify the address and SHA-256 certificate fingerprint against the TV before proceeding. If the browser cannot verify the fingerprint, cancel and use a compatible browser. Do not install a system trust certificate.
2. Check that the phone and TV display the same six digits. Approve only your own request. The phone gets access to launcher settings, installed app labels, layout names, widget notes and folders. A paired browser can navigate Nocturne, send searches and operate supported media controls. The Home preview image can include calendar titles, media artwork and any other information visible on Home. Only pair on a trusted LAN with a browser you control.
3. Drag a widget on the scaled grid, choose its size and change dock, folder, wallpaper, tile or theme options. Use **TV preview** to inspect the draft in the native renderer. The phone diagram uses labels and bundled backgrounds. New photo uploads, changed folder membership and control order take effect on save. Switch between the horizontally scrolling tabs to find Layouts and TV.
4. **Save** applies the settings and stores the named layout. Use a fresh name to preserve another layout. **Cancel** resets the draft. Draft JSON files contain configuration and may contain personal notes and a selected image. Keep them private. Restoring a draft still requires review and Save. It is a subset of settings, not a device backup.
5. **TV → Disconnect this phone** or **Control Center → Phone companion → Revoke** ends access. Only one client can pair per invitation. The session expires in 15 minutes or on leaving Nocturne. A reload in the same tab can resume the session. Unsaved drafts are lost on reload.

**Remember 7 days** authorizes a browser public key for the selected profile. The browser keeps its non-exportable private key in IndexedDB. A new remembered key replaces the previous one. Choose **End session** to keep the pairing. On TV open **Phone companion → Connect**, then open the same address on the phone. The signed challenge requires the saved browser and the same HTTPS origin. A changed TV address, cleared site data or expired pairing requires a fresh QR. Choose **Forget** on TV to revoke saved access. The listener uses TCP 42837 and advertises _lucent._tcp via DNS-SD while open. A local certificate can limit web app installation. Use a bookmark if installation is unavailable.

**Remote** applies to the launcher window. System dialogs and other apps still use the TV remote. Text entry sends a launcher search. Use **Apps** to edit names and favorites. **Layouts → Preview language** previews English or Hebrew without changing the saved language. **Settings → Search settings** finds conditional settings when they are available. Four optional layout periods start at 07:00, noon, 18:00 and 22:00. The existing overnight selection carries over.

Local launcher profiles have independent Home preferences, layouts, themes and imported images. Apps and Android accounts stay installed for everyone. Profiles are not authentication boundaries. The first profile, Home, keeps the original preference and wallpaper paths. Switching profiles restarts the activity and ends the current phone session.

Use **Appearance → Wallpaper Studio** or **Theme Studio → Design on Home** for a native preview. Select the middle value to pick an adjustment, then use Up/Down or the minus/plus buttons. Zoom before panning. **Before** temporarily restores the original look. **Variant** saves a theme from the draft for supported built-in wallpapers. **Save** applies the changes and **Back** discards them. Overnight Obsidian takes priority over rotation, which takes priority over the manually selected wallpaper.

**Build dependency.** In addition to the Android tools below, Build.ps1 checks the Gradle cache for Maven coordinate `com.google.zxing:core:3.5.3` (SHA-256 `8d8064c1636fdaef7189dd9055c7d59950a8940a12f2293956446ec3c109fd82`). Resolve this artifact with Gradle before building on another machine. Its license ships in `res/raw/zxing_license.txt`. Keep the existing signing files and never initialize a new identity for an upgrade. For TV installation use the in-place instructions below. [Testing and known limitations](LUCENT-3-PROGRESS.md).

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
