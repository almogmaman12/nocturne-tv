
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

## Device testing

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
