
# Lucent 3.0 · implementation tracker

The preview keeps Lucent as the primary Home design. Cached glass and the existing Android Home role, calendar and Jellyfin connections, package, signing identity, and recovery flows are preserved.

The opening table is a historical baseline. See the dated build entries below for subsequent changes.

| Phase | Implemented in the preview | Open work |
| --- | --- | --- |
| Home editor and saved layouts | Long-Select entry, live Home draft, dock app order and style, two widget lanes, compact and wide widgets, clock side, navigation edge, undo/redo, defaults, save, duplicate, activate and delete. Existing settings are separate from drafts. | Free positioning, alignment overlays, arbitrary dimensions, full launcher profiles, per-profile integration configuration. |
| Widgets | Clock/date, date, network, RAM, storage, recent apps, favorites, folders, Google Calendar, Now Playing, countdown, and text. Existing optional Jellyfin shelves still work. | Weather, recently added media widgets, customizable shortcuts on Home, detailed system sensors, refresh settings and full appearance controls per widget. |
| App organization | Existing manual folders, artwork expansion, folder widget, local metadata and package rules, preview and approval, limited undo for unchanged suggestions, app exclusions and opt-in grouping for recognized new apps. | Nested folders, custom folder art and colors, appearance presets, richer manual classification and removable dock folder tiles. |
| Personal appearance | Scheduled Obsidian and saved Home layouts from 22:00 to 07:00, Wallpaper Studio saturation/contrast/exposure preview saved per wallpaper, independent app image overrides, three ambient styles, selectable local themes, and appearance-only JSON export and import. | Rotation, video wallpapers, wallpaper variant libraries, crop tools and overlays, advanced ambient dashboards, typography controls and a complete routine editor. |
| Controls and discovery | Custom Control Center app shortcuts, recent/favorite artwork switcher, instant application, folder, settings and widget search, opt-in recency and time-of-day suggestions, resettable local history, and optional confirmation tones. | Arbitrary control layouts and tile sizes, custom hardware shortcuts, and a full sound editor. |
| Android integrations | Permission-gated Android media sessions and Notification Center. The launcher asks Android to open its notification access setting. No service bypass, credentials, or content logging. Notifications are hidden until an item is opened. | In-playback callback updates, seek, album playback data in additional surfaces, notification per-app filters, and verified provider-specific support. |
| Diagnostics and architecture | Bounded layout/theme schemas, isolated local suggestion storage, new artwork-cache size and safe clear action, glass-cache rebuild, existing system and thermal diagnostics. | Detailed benchmark history in the dashboard, a public extensions API, authenticated phone companion, and broader configuration export for the new independent composition store. |

No cloud recommendation provider, paid service, or third-party executable extension is used. Layout, theme and recommendation data are stored independently. Theme exchange has a fixed appearance-key allowlist and excludes integration and account data. Device media and notification data are obtained on demand using Android APIs and are not persisted by Nocturne. Existing wallpaper source files and bundled application banners remain available.

## Preview 3 · build 27 · installed preview

**Verified on the GO710FR.** The installed base was signed build 26. Preview 3 installs in place. The Android TV app remains native. A Chrome mobile viewport at 390 × 844 opened the TV’s real HTTPS page using a locally decoded TV QR. Matched the digits before approving on the TV. Tested screen width on all eight tabs, widget resizing and dragging, undo, redo, native TV preview, cancellation and disconnect. The TV returned 403 for missing authorization and a replayed invitation, 409 for an unknown command, and stopped listening on disconnect. Chrome used an isolated test context that accepted the self-signed certificate. No physical phone certificate flow is claimed.

**Verified media and editing.** Spotify’s paused session supplied metadata, artwork and duration in the expanded player. Seeking ahead 15 seconds and back read 123270 → 138270 → 123270 ms from Android. Playback remained paused. Inspected the real Hebrew Control Center, categorized gallery, analog preview with D-pad size selection, app artwork menu, Home-based theme and wallpaper adjustments, and cancel. Private screenshots, video, and diagnostic traces are outside Git.

**Host checks.** The folder and grid suite now has 50 checks. Another 28 cover in-memory profile isolation, draft boundaries, invalid values, membership, theme allowlisting and reload. Jellyfin/update fixtures and three Node tests also passed. These do not establish physical-device persistence for every write path.

**Implemented, still to verify.** The one-client companion includes manual folder membership, application ordering, appearance controls, layout saving, JPEG upload, named themes, control tile order and widths, app shortcuts, draft backup/import, launcher profile creation and switching, search and basic memory information. Android Keystore holds a dedicated local TLS key. The APK signer is unchanged. No Android permissions were added. Verify real-phone uploads and persistence, revocation by TV, timeout, cross-device behavior and full backup recovery before stable release. The on-TV layout browser previews selected layouts. Check rename, scheduled changes, profile-specific images and switching on the device. The host fixture uses fake preference storage only.

**Partial.** The phone diagram is schematic. The native renderer previews the layout and appearance. Uploaded photos and newly configured folders apply on save. The browser interface is English with bidirectional labels and a mirrored grid. One paired session is supported. No persistent trusted-device list, PWA install workflow, comprehensive device backup, video wallpaper, full photo collection manager, lyrics provider or full notification action/filter redesign. Theme and wallpaper previews use Home. Ambient adds music, weather, calendar and analog options. Further work remains on context-specific theme previews, animation and scheduling, intelligent suggestions, ambient albums and detailed sensor/diagnostic surfaces. Playback toggles, track changes and multiple usable providers remain unverified. No paid or unsupported provider is represented as working.

**Navigation on build 27.** A populated night Home with wallpaper depth produced 114 missed deadlines in 393 frames and 65 ms p95 in an uncached widget pass. UI p95 was 1.10 ms and render queue p95 was 26.61 ms. A bounded hardware layer for stationary widgets with depth enabled reduced two initial untraced passes to 25 ms p95. Graphics memory grew from about 31,212 to 44,084 KiB. Daytime and nighttime compositions differ, so the build 26 figures below are historical context only.

**Final replay.** Short navigation missed 1 of 437 frames (0.23%, 25 ms p95). Four extended runs missed 1/1320, 3/1316, 3/1328 and 3/1321 (0.19% combined). Their p95 values were 25, 25, 25 and 32 ms. Both warm repeats measured 25 ms. The last extended run exceeded the 28 ms reference and only the first matched the extended 0.08% jank reference. Sampled PSS moved from 112242 to 88905 KiB by the fourth extended run. Graphics fell from 40144 to 28912 KiB. This short sequence cannot establish all-day stability or matched parity with build 26.

**Reboot.** Confirmed a fresh system uptime, boot completion, build 27 in the foreground, unchanged first installation time and Nocturne resolving as Home. The first wireless debugging endpoint stayed offline. Reconnected manually using the TV's advertised ADB service. Projectivy's recovery activity resolved.

**Network recovery.** The TV reported Wi-Fi disabled with Nocturne still foreground. Sent left and right offline. Wi-Fi returned and the same Home activity was resumed over a working ADB connection. Online provider refresh remains unverified.

**Standby recovery.** The TV reported Dozing before disconnecting. After reconnection it reported Awake, validated connectivity and Nocturne in the foreground. Uptime was only 70 seconds, consistent with a restart. A seamless resume and automatic wake remain unverified. Power tests stopped at the owner’s request.

## December 14 · preview 2 (26) · not stable

**Verified on GO710FR.** Signed in-place updates succeeded. The package retained the original first-install timestamp. Nocturne still resolves as Home and the Projectivy activity still resolves. No role changes or permission grants. Inspected Hebrew Home, the existing saved composition, live Spotify artwork and metadata, the editor, gallery, D-pad grid movement and guides. Cancelled the draft. Removed the separate media and agenda shelves from the editor after an early screenshot showed clipping. A new capture confirmed both widget rows and dock were visible. Normal Home retains optional shelves above the scrollable widget area. Private captures stay outside the repository.

**Host verified.** 49 grid and folder checks including legacy layout migration, bounds, collisions, snapshot isolation, round trips, classification, manual preservation and undo. Integration fixtures and three frame-analysis tests passed.

**Implemented, verification incomplete.** A 20-column grid with six initial rows, legacy overflow, five size choices, independently pinned dock with four scales, app/folder reordering and paging, richer live widget views and gallery, manual city weather with local cache, optional Jellyfin cards, app shortcuts, folder artwork, custom classification and automatic grouping. Test saving and restoring resized layouts, edge navigation, folder edits and new installs, weather with real and unavailable networks, English and additional screen sizes. No bulk changes to existing folders were requested on the device.

**Performance still open.** Same 36 / 108 / 36 harness and saved layout, different boot sessions and live content. External checks showed 1080p at 59.94 Hz. The original script missed the firmware's display mode fields and now has a fallback. Instrumented Perfetto runs were separate. Historical double reads while animation continued explain the discrepant totals. No proven cause for the historical 44 ms p95 or evidence justifying replacing cached glass.

| Measurement | Build 25 | Build 26 |
| --- | ---: | ---: |
| Android WARM median, five attempts | 384 ms | 399 ms |
| Matched | 1/443, 29 ms p95 | 3/446, 28 ms p95 |
| Extended | 2/1348, 32 ms p95 | 1/1326, 28 ms p95 |
| Warm repeat | 1/440, 29 ms p95 | 1/442, 28 ms p95 |

PSS after each build 26 pass was 103601, 89910 and 88461 KiB. No COLD launches in these sets. Repeat and analyze traces before claiming an improvement. Long-duration memory, power recovery, reboot, offline operation, launcher restoration and playback transport tests remain open.

**Pending development.** Authenticated phone companion, independent profiles, full visual layout gallery and portable composition backup, full Theme and Wallpaper Studios, dynamic wallpaper engine, modular controls, notification filters, richer ambient modes and further search and routine work. No new unsupported-device conclusions. The historical summary below describes build 25.

### Initial investigation

- Captured all inherited preview sources and bundled resources on local main (73e9296). The installed package reports version code 25, with Nocturne resolved as Home. Existing pairing worked on a newly advertised TLS port.
- Inspected the cached surface implementation, saved layout schema, on-device layout, signing script, release checks, earlier measurements and raw gfxinfo. The current saved composition differs from the prior screenshot. Build 25 matched and warm repeats each produced 444 frames at 30 ms p95. An extended pass left the dock and recorded 139 frames including 81 deadline misses. Do not use it as a matched dock comparison. All five start attempts reported WARM.
- Initial scope — capture focus transitions, isolate the viewport from the dock, preserve legacy compositions, add direct manipulation and richer widget/folder support. Android media permissions, physical phone compatibility and power recovery require fresh verification.
- No public release, remote push, credential export or changes to the Projectivy fallback.

## Device testing (inherited preview)

The installed preview passed long-Select entry, live widget placement, undo and redo, cancelling a draft, saved-layout entry, and the universal-search screen. Android services remain permission-gated. The existing opt-in Jellyfin integration remains optional.

Local captures are kept in `outputs/Lucent/TV/personal3` outside the public source repository.


The signed 3.0 preview was installed in place and the resolved Android Home activity was identical before and after. The temporary Network widget composition was still active after ADB reconnected and was then deleted. Standby recovery remains unverified because the connection dropped during the recovery test. On the final build, Wallpaper Studio opened and the Now Playing setup still required Android notification access.

### TV performance

Five cold starts were 450, 416, 407, 461 and 426 ms. Matched and extended D-pad passes used 36 and 108 inputs respectively, with the same scripted pacing as the cached-rendering reference.

| Metric | 2.3.10 reference | 3.0 preview |
| --- | ---: | ---: |
| Median cold startup | 451 ms | 426 ms |
| Matched navigation jank | 0.50% | 0.97% |
| Matched frame-time p95 | 26 ms | 44 ms |
| Extended navigation jank | 0.15% | 0.15% |
| Extended frame-time p95 | 26 ms | 26 ms |

PSS was 89,281 KiB before and 75,263 KiB after the extended pass. These two samples do not establish extended memory stability. One matched pass showed a tail-latency regression. Standby, full offline operation, and independent performance costs for every new subsystem remain open.

A repeat matched pass rendered 422 frames with 2.13% jank and 44 ms frame-time p95. The first matched pass and reference both reported 19 ms GPU p95 and zero slow bitmap uploads. These counters narrow the investigation but do not isolate the cause of the longer frame times.

English Home was verified on the TV, then the original Hebrew RTL appearance was restored. The local walkthrough is 1280×720, approximately 12 seconds, with a variable frame rate averaging 11 fps. It is suitable for reviewing navigation and composition. The capture rate limits evaluation of motion smoothness.
