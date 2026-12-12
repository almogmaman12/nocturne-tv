# Nocturne TV 2.0 device build

## Interface changes

- Cinematic Home uses a full-screen dimmed backdrop. Focusing a media card schedules its preview after a short delay. The displayed image stays on screen until the next image is ready.
- Home opens on the first visible app or media card. Media focus uses Jellyfin item IDs. An in-place Home refresh restores focus and vertical scroll position where possible.
- Landscape app cards prefer native TV banners. Unavailable banners fall back to fitted app icons. Square cards, movie and series posters, and local overrides are optional.
- Layout previews cover Cinematic, Minimal, Classic, and Media. Select Apply to save a preview, or Back to discard it.
- Quick controls are a remote-friendly floating panel. Appearance includes motion profiles, switches, a dimming slider, and a visual preview.
- Dedicated search keeps recent queries and searches the configured Jellyfin library. Cached shelf matches are available when the server request cannot complete.
- Jellyfin item details show artwork, available ratings, season and episode information, and playback progress. Off-screen shelf artwork is loaded when it enters the viewport.

## Local art

The device supports JPEG files up to 16 MB in the launcher’s own transfer folder. Use `wallpaper.jpg` for the Home wallpaper and the exact Android package name followed by `.jpg` for a landscape app card. In Appearance select **Local image** for the wallpaper and **Refresh local artwork** after copying files. The local wallpaper is static. The TV’s existing Aerial Views, other launcher, and Android settings are independent of these preferences.

```powershell
$folder = '/sdcard/Android/data/com.almog.nocturnetv/files/Download'
adb -s $tv shell mkdir -p $folder
adb -s $tv push .\wallpaper.jpg "$folder/wallpaper.jpg"
```

## Device evidence

The comparison baseline is the prior installed 1.2.1 build. Fresh 1080p screenshots cover Home, search, quick controls, settings, appearance, layout, categories, backup, Jellyfin setup, launcher management, performance, updates, and troubleshooting. After installation, device captures cover Home, the floating panel, settings, search, and all four layout previews. Folder names starting with `baseline-` and `20-` distinguish the captures in the local screenshots folder. Captures with library artwork or account UI stay local.

The existing signing identity was reused and the APK installed in place while Nocturne remained Home. Android package data and the Jellyfin session carried across the upgrade. Host integration fixtures passed. Device settings and Projectivy were left untouched.

Exact title landing in the official Jellyfin client remains unverified. The on-TV handoff opened the official client's browsing activity. Playback was not confirmed. Android Settings still governs any device functions without a direct supported control. Separate third-party icon-pack imports and daily automatic wallpaper rotation are not in this build.

## Timing and memory

ADB sent 32 left/right pairs with 180 ms between directions, after an initial Down key. Each build received the same input sequence, so different starting focus or layouts can produce different work. The session used the connected Jellyfin account. PSS measurements are snapshots taken before and immediately after navigation.

| Build | Cold start samples | PSS before → after | Android janky frames | Frame time p95 |
| --- | --- | --- | --- | --- |
| 1.2.1 | No valid cold samples; Android reused Home | 67,051 → 86,031 KiB | 2 / 65 | 8 ms |
| 2.0 Balanced | 455, 425, 401 ms | 75,619 → 92,243 KiB | 8 / 71 | 57 ms |

The first refined 2.0 capture reached 86,615 KiB before navigation and 103,319 KiB afterward. A later pass shortened Balanced crossfades, released outgoing backdrop bitmaps, and reserved card elevation for Cinematic motion. The final Balanced run still missed the prior build on frame pacing and foreground memory. A short PSS increase does not establish a memory leak. The older 1.0.6 measurements came from a different test sequence.

Raw benchmark output stays in `work/2.0-performance`. The screenshots came from the actual TV.

On the same 2.0 build, Performance mode recorded cold starts of **490, 393 and 437 ms**, with **73,836 → 92,017 KiB** PSS. It recorded **1 janky frame out of 66**, with p95 at **9 ms**. This was a single navigation run. Balanced was restored after testing. Both profiles retained the existing default Home entry and used the signed package already installed.

The final TV pass opened the app context menu with a long press and returned a Jellyfin results section for a live library query. Android still resolved the Home role to Nocturne and reported Projectivy enabled. This build uses version code 11 and APK SHA-256 `ea605c11ba11d716b9dd45ba2c08ee853a464a389ae5ca3712418f5b471eeb02`.
