
# Lucent 3.0 · implementation tracker

The preview keeps Lucent as the primary Home design. Cached glass and the existing Android Home role, calendar and Jellyfin connections, package, signing identity, and recovery flows are preserved.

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
