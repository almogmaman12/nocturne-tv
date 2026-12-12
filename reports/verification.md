# Real-device verification

Test device: SkyworthDigital GOTV GO710FR, Android TV 14. Final tested APK: Nocturne TV 1.0.6, version code 7. The PC stayed paired over Wireless debugging. Projectivy was the final active Home choice.

| Area | Observed on the TV |
| --- | --- |
| Install and update | A fresh APK launched as a normal app while Projectivy remained default. Android accepted later same-signed APKs in place. Profile changes and the Jellyfin session survived. |
| Home switching | Android HOME resolution and the HOME role changed through ADB for both launchers over repeated runs. With Nocturne selected, Home from Android Settings and from Jellyfin returned to Nocturne. In one early transition, an immediate injected Home key did not show the newly selected launcher. Explicit HOME-intent and subsequent from-app key tests passed. |
| D-pad and focus | D-pad reached favorites, app rows, media rows and settings. Long-press Select opened a context menu. Selecting the Jellyfin favorite launched the official app, and Home returned focus to the same card with Nocturne as default. |
| Search | A search for Jellyfin showed only the matching app. The TV keyboard and submission dialog were exercised. The successful full query used ADB text input and a tapped dialog confirmation. |
| Settings | All nine categories opened. English and Hebrew layouts rendered on the Hebrew device. The manual English setting survived a signed update, and the launcher was then returned to device language. |
| Backup and safe mode | Local backup produced a restore confirmation. A settings file exported to the PC transfer folder contained no connection fields. A version-1 layout pushed over ADB imported and re-exported as version 2 with migrated application order. The pre-test profile was restored. Safe mode survived a launcher process restart and was exited through Troubleshooting. |
| Jellyfin 12.1.0 | Quick Connect established the account session. Continue Watching, Next Up, recently added movies and recently added shows loaded. Real artwork and a progress bar were inspected on the TV. A title handoff opened the official 0.20.2 client. The selected title screen and playback were not confirmed. |
| Streaming apps | Netflix, Partner TV, official Jellyfin, Spotify and SpotTV reached their own foreground activities. DRM video playback, account flows and audio output require a playback check. |
| Offline recovery | While Wi-Fi was verified off, a cold Nocturne launch showed cached Jellyfin artwork, progress, Next Up and recently added movies. Wi-Fi was restored and the live account remained usable. |
| Standby and reboot | ADB Sleep changed Android wakefulness to Asleep, and Wake returned it to Awake. A changed kernel boot ID confirmed a full reboot. Projectivy, 0.5 animations, Button Mapper, the original screensaver settings, disabled Google packages and the Speed Test AppOp persisted. The previous wireless port stopped accepting connections. The TV reconnected via its existing advertised LAN ADB endpoint. |
| System settings | Device dumps captured accessibility, Wi-Fi, network, audio-related system services, HDMI-CEC and Aerial Views registration. The project did not change their package state or settings. The original secure screensaver selection points to disabled Google Backdrop. The Aerial Views public activity opened from ADB. Nocturne offers that public entry point and its own ambient display. |
| Storage | A buffered read of a 36.6 MB system framework file measured 47 MB/s at one point. The shell rejected the direct-I/O probe. This sample is not a raw flash benchmark. |
| Stability and rendering | Crash buffer checks found no Nocturne entries in the retained window. ADB benchmark and focus runs collected PSS, CPU, swap, frame counters and cold/hot startup. There was no multi-day memory-leak or playback soak test. |

Host fixtures passed for Jellyfin feed parsing, route compatibility, progress, artwork URL construction and cached records. The APK built and its signature was verified independently of installation. GitHub release metadata and download policy fixtures passed. An actual GitHub install awaits an approved release source.

Physical checks still outstanding include the paired remote's actual buttons and remaps, voice, audio and Dolby output, Bluetooth accessories, casting from a sender, HDMI-CEC behavior and input switching, and Aerial Views activation through the configured system path. These require the associated peripherals, a paired sender, or observation of the TV/audio output.

Raw evidence stays in the workspace `work` directory, including the original timestamped audit, change journal, repeated benchmark runs and TV UI captures. 1080p screenshots are in `screenshots`. [Performance comparison](performance.md) · [Original baseline](../device/BASELINE.md) · [Recovery commands](../device/README.md)

