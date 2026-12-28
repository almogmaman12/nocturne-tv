# Test matrix · evaluation builds

Area | Evidence | Remaining
---|---|---
Host Java | 50 folder/grid checks, 63 profile/Companion/motion/media checks, integration fixtures passed | Separate suites by domain
Host Node | 4 Companion localization checks and 3 frame analysis checks passed | Physical mobile browser, narrow widths, keyboard
Update 28 → 29 | APK v3 verified, identical certificate, installed hash matched, first-install timestamp unchanged, default Home and fallback present | Exhaustive per-profile persistence
Navigation | Compared Hebrew Home before and after, same dock, widgets, artwork and wallpaper. 144 directional events per build. No Nocturne hit in sampled crash buffer after 29 | English, all menus, long duration, physical remote
Notifications | Invalid filter rejected, profile isolation and phone exclusion checked | Multiple active sources, revoked access
Media | Replacement controllers, wraparound, invalid speed, clamping tested with fixtures | Two real sessions and track changes
Power and deliberate network loss | Excluded by owner instruction | Never schedule these tests

Use tests/Test-Folders.ps1, tests/Test-Integrations.ps1 and node --test tests/*.test.cjs. Build with ./Build.ps1 using the existing signing directory. Compare installed and candidate certificates before adb install -r. Never initialize a replacement key.

## Build 30

- Host rerun passed 50 folder, 63 profile/Companion/motion/media, 123 Space checks, integration fixtures and seven Node checks. Space fixtures cover preset geometry, stability of IDs, cross-profile isolation, copied photo independence, orphan skipping and corrupt index fallback.
- Installed in place from 29. Signing identity, installed APK hash, original install time, default Home and Projectivy checked. Hebrew Home, Control Center, Spaces selector, eight preset descriptions and Back to Home visually inspected. No matching Nocturne entries in sampled crash buffer. The measurement harness deliberately restarts Nocturne for each launch.
- No new Space or test profile created on the owner device. Editing, switching and recovery need disposable-device verification. Full translation, permissions, phone workflows and long-term stability remain open.

## Build 31

A clean git archive of 7db382e passed 50 folder, 86 Companion/profile/recovery, 165 Space, 52 extension and 75 routine checks plus integration fixtures and seven Node checks. Verified signature, in-place update, pulled APK hash, first install time, Home and Projectivy. Inspected Hebrew Home, Quick controls, routine creation and cancellation, extension browser and Daily Dashboard permission and geometry preview. No automatic actions enabled, packages installed, or owner layouts overwritten in this check. Physical file transfer and phone tests remain open.

## Build 32

Clean archive d48dcc0 passed 50 folder, 89 Companion/profile/recovery, 165 Space, 52 extension, 75 routine, 32 endpoint checks (463 combined), integration fixtures and 12 Node checks. Verified signature, installed hash, unchanged first install time, Home and fallback. Navigated Hebrew Quick controls → full-screen player, saw current Spotify artwork and track details, moved focus to forward seek without sending a playback action, returned by Back, opened the palette and Typography Studio and cancelled. No volume, user preference, playback or external service changes were needed.

## Build 33 · ec355b9

520 Java checks (50 folders, 89 Companion/profile, 165 Spaces, 83 extensions, 75 routines, 32 endpoints, 26 recovery), integrations and 12 Node tests passed. SDK 9165664 accepted six examples and a version increase. Rejected overwrite, duplicate IDs, downgrade and malformed UTF-8. The certificate matches build 28. Installed over 32 with unchanged first-install timestamp. Pulled APK hash matched. Default Home and fallback package verified. Hebrew Quick controls → Extensions → examples → controls review → Back. No package installed from the gallery. No Nocturne matches in the sampled crash buffer. Physical phone, capsule opt-in, restore and extension application remain open.

## Build 34 · 334b76a

526 counted Java checks, integration fixtures and 12 Node tests passed. Search cases cover Hebrew marks, hyphens, accent folding, category terms and negative matches. APK signature verified against installed 28. In-place update from 33 matched after pull. Home resolution, fallback package and first install preserved. The Hebrew palette returned distinct widget and setting groups for Google. D-pad selection opened the Google Calendar row directly. Back restored Home. No matching entries in the last 600 crash-buffer lines. No calendar access granted or edited.

## Build 35 · 79819c4

661 Java checks (50 folders, 95 Companion, 174 Spaces, 112 extensions, 103 routines, 32 endpoints, 67 recovery and 28 lyrics), integration fixtures and 12 Node tests passed. Installed over 34, matching signature and APK digest, first install unchanged, Home and fallback verified. Hebrew Quick controls focus verified. No matching crash-buffer lines sampled.

Build.ps1 -DeviceLab produces a separate test-only package without a Home filter. On the physical TV the English and Hebrew trials passed 29 assertions each, including isolated profile selection, preset creation and rename, archiving and restoring a widget stack, extension update and rollback, manual routine execution and recovery. These are instrumented production storage APIs with a test action callback. They do not prove every dialog. The first lab attempt expected an analog widget instead of the Minimal preset’s date widget. A later attempt exposed non-durable profile selection on process exit. Fixed the fixture and committed profile selection synchronously. Inspected both capsule layouts. Lab key input did not conclusively move focus.

## Build 36 · 2f85037

701 Java checks, integration fixtures and 14 Node tests passed. Lab instrumentation verified 31 checks per language including two-step execution via test callback and restored scene definitions. English and Hebrew gallery focus changed without selection. Adjusted panel opacity and RTL spacing after screenshots, then aligned the heading. Companion physical browser pending. Installed over 35, signer, pulled APK hash, Home resolution, fallback and first-install timestamp verified.

## Build 37 · e64c645

719 Java checks, integration fixtures and 14 Node tests passed from staged snapshot. Device Lab saved a JPEG, replaced it, restored and undid the restore, verifying the exact bytes. In-place installation over 36, signer and pulled APK hash verified. Interrupted image sidecars currently block replacement to preserve them. No full profile archive yet.

## Build 38 · 0230951

742 Java checks including 23 folder hierarchy assertions, integrations and 14 Node tests passed. English and Hebrew lab folders inspected, Hebrew slideshow changed photos at 15 seconds. Adjusted clipping and animated Back. Signed APK installed over 37, matching certificate and pulled digest, Home and fallback verified. Folder depth is intentionally limited. Verify ongoing focus across folder and editor transitions.

## Build 39 · 5496fba

826 Java checks, integration fixtures, 14 Node tests and offline SDK checks passed. Production APK matched the original signing certificate and the installed bytes, retained the original installation time and resolved as Home. The isolated lab initially raced app discovery. After waiting for a visible app, English and Hebrew trials passed template activation, review, D-pad save, disabled persistence, shortcut prioritization and removal. Hebrew sensor menu inspected. Actual confirmed external launch, live TLS sensor access and real phone testing remain open.

## Build 40 · 86a9cb4

948 Java checks, integration fixtures, offline SDK and 14 Node tests passed on the staged tree. Original signer, installed APK hash, version, first install time and Home resolution verified. English local copy list and Hebrew restore exercised in an earlier isolated lab build. The lab created a new profile, verified its language, disabled rules, Space and widget title, and checked the original selection and data. A repeat lab operation was declined by automatic review. After independent review, host tests covered filter retention, skipped orphan slots, failed commits, clock rollback, changed copies and wrong-type component fallback. External document picker, timeout behavior and post-review restore on TV remain unverified.

## Build 41 · f579429

1,206 Java checks, integration fixtures, 14 Node tests and offline SDK passed on the staged source. Inspected the Hebrew gallery and nine-tile layout, English filtered results and the Space picker opened via a focused widget D-pad event in the isolated lab. Preview settings and layout selection unchanged. Confirmed APK identity, installed bytes, first install time and default Home. Manual server results, integration packages, Companion interval round trips and all widget sizes still need broader physical verification.

## Build 42 · 0a3b292

1,258 Java checks, 19 Node tests, integrations and offline SDK passed. APK signature matched the existing app. The isolated TV lab verified real JPEG decoding, replacement, rejection of stale or invalid inputs and reload without changing foreground focus. Production installation deferred during active playback on Build 41. Physical Companion and Control Center review pending.

## Build 43 · c960a11

1,332 Java checks, 29 Node tests, integration and SDK fixtures passed. Both APKs verified. The original signer and installed SHA-256 matched after an in-place 41 to 43 update. First install time, Home and Projectivy were retained. On the Hebrew Home screen, Android reported NONE and the widget changed to לא פעיל without the old progress bar. Build 42 Control Center in Hebrew and tile picker in English also passed on the TV lab. The csr_builder and csr_reviewer covered routine drafts and app launch behavior. Physical pairing, live launch approval, real transport and a timed Spotv source remain unverified.

## Build 44 · 57dbe33

1,486 Java checks and 29 Node tests passed, along with integration, SDK, both signed builds and whitespace checks. The isolated TV lab passed temporary PIN creation, wrong and right PIN checks, phone exclusion and removal. Direct Activity dispatch failed to move focus. Sending a real arrow through the focused test window passed in the Hebrew guest grid and English private view, with profile and layout unchanged. The csr_builder and csr_reviewer covered the verifier and lifecycle. The in-place update retained Home, original install time and Projectivy. The installed binary matched the signed build. Full numeric keypad navigation remains unverified. No PIN was created on the owner profile.

## Build 45 · 7012dce

1,555 Java checks, 29 Node tests, integration and SDK fixtures, signed production and lab builds passed. The csr_builder covered smart membership and 65 new fixtures. Hebrew smart-folder options and English library sorting opened on the TV lab with settings and saved layout unchanged. Production 44 stays on the TV until the next combined update. Rule application and sorting are host tested.

## Build 46 · 090c162

1,722 Java checks, 29 Node tests, integration, SDK and both builds passed. The csr_builder tested the journal. The lab verified Remote Right from Home to Search, a Hebrew query returning Spaces, the permission-off Notification Center in English, and the Hebrew switcher with labels. The final alignment and permission copy adjustment was host built after the screenshots. In-place 44 to 46 verified installed bytes, signature, retained install time, default Home and Projectivy. Physical phone pairing, notification history with live traffic and actual snooze/dismissal have not been exercised. No owner notifications were changed.

## Build 47 · f71c6ee

1,769 Java checks, 29 Node tests, integration and offline SDK fixtures and both signed APKs passed. The csr_builder supplied the lifecycle view and limit tests. The isolated English TV lab validated, imported and played a generated silent four-second gradient. It verified reduced-motion fallback, first frame, hide, resume and a simulated low-memory callback, then removed its test clip. The clip was absent from the production APK. The Android document picker and live album mode require separate verification. Production remains at 46 pending the next combined update.

## Build 48 · 4c4fe66

2020 Java assertions including 209 library and 42 rotation checks, 29 Node tests, integration and offline SDK tests passed. Signed production and lab APKs verified. Isolated TV profiles created an album from two built-in test photos, saved a favorite, displayed the gallery in English and Hebrew, navigated by D-pad and previewed a photo on Hebrew Home with unchanged saved layout and settings. Installed production 46 to 48 in place, matched the certificate and installed APK hash, retained first-install time, default Home, visible layout and Projectivy. Android document picker round trips and timed transitions on a live clock remain unverified.

## Build 49 · 2171d1c

2,291 Java assertions including 197 palette and 74 theme cases, 29 Node tests, integration and offline SDK tests passed. Both signed APKs verified. TV lab passed the English editor, Hebrew swatch selection and cancel, plus Hebrew Home with wallpaper-derived color, glass tint, foreground and focus contrast checks. Persistent settings and layout were unchanged. Production remains on 48 pending a grouped update. Live playback, clock crossing, physical phone and document picker round trips remain open.

## Build 50 · d1ce87f

2,385 Java checks including 305 extension and 43 document checks, 29 Node tests, integration and offline SDK checks passed. Production and lab signatures verified. Isolated Hebrew TV dialogs installed Twilight disabled, enabled it, applied its version 2 update, rolled it back, disabled it and removed it. English repair dialog retained a valid enabled row and archived the exact damaged list. Both trials kept the original lab layout and settings. Android file selection, long-list margins and physical-phone tests remain to verify. Production remains on 48.

## Build 51 · 3704bad

2,431 Java checks including 310 extension and 41 visual pack assertions, 29 Node tests, integration fixtures and offline SDK commands passed. SDK emitted a validated 13,029-byte example with a preview. Original signatures verified. Hebrew TV lab displayed the artwork review and installed the disabled sample, showed all 11 catalog entries and passed the Twilight lifecycle again. English Home preview rendered app banners without changing stored settings or the layout. Production upgraded from 48 to 51. Pulled bytes matched the signed APK, and first-install time, default Home, Projectivy and the visible owner layout were preserved. Author screenshot display with a picked document remains unverified.

## Build 52 · 3ca3eb9

The staged tree passed 2,594 JVM assertions including 163 Ambient checks, integration, offline SDK, 29 Node tests and both signed builds. On TV, the test package passed Hebrew four-card grid, English column, Hebrew hidden playback, English Studio and Hebrew gallery tests. Gallery artwork changed after the 15-second interval. The remote exited each scene and saved layout and settings matched their original values. Reviewed five screenshots. The overnight transition, live playback art, memory pressure and long-duration shifting remain unobserved on hardware. Production remained on build 51.

## Build 53 · d8977ff

The staged tree passed 2,698 JVM assertions including 104 archive checks, integration, offline SDK, 29 Node tests and both signed builds. English and Hebrew TV trials saved a gallery, canceled review, confirmed restore into a separate empty Space, decoded the JPEG, compared album and favorites, checked that existing data blocks another restore and verified preview cleanup. A reviewer identified a partial-copy failure window. The revised flow publishes the checked images in one directory and tests simulated interruption, failed index publication, retry and later edits. Repeated both TV trials after that change. No process interruption was performed on the TV. External document provider behavior and extreme storage pressure remain unverified. Production stayed on build 51.

## Build 54 · d2fcca3

2,822 JVM assertions including 297 Space, 94 folder rule and 89 profile archive checks, integration, offline SDK, 29 Node tests and signed APKs passed. Trial failures covered gallery, banner, layout, theme, UI and index writes plus slot reuse. The TV lab verified English and Hebrew badge rendering, saved icon metadata, visible app fallback, favorite selection, hidden rows and the separate gallery restore flow. Inspected both directions. A legacy export without explicit dock IDs cannot supply the old favorites. A failed index rollback conservatively retains unpublished files. Phone hardware remains unverified. Build 51 remained installed in production.

## Build 55 · eb2c278

The staged tree passed 9,368 JVM assertions, including 6,546 crop geometry checks, integration, offline SDK, 29 Node tests and both signed builds. TV lab checked both languages, cancel, directional aspect selection, zoom, moving, Back, reaching Save by remote, distinct ID, album retention, exact original bytes and saved dimensions. Both screenshots reviewed. Production updated in place from 51 to 55. The original install timestamp, default Nocturne Home, fallback launcher package and signing certificate were retained. Android briefly exposed the pre-existing Settings activity under Home. Resolved Home again, pulled the installed APK and verified identical SHA-256. Home retained the same Hebrew layout, wallpaper and dock. The light navigation surface still needs more text contrast.

## Build 56 · b8d8a70

The staged production and test APKs passed signature checks, 9,514 JVM assertions including 68 layout and theme checks and 78 repair checks, integration, offline SDK and 29 Node tests. The TV lab canceled and confirmed English glass settings reset and Hebrew app-link repair, verified history and privacy preservation and restored the original checkpoint. Both dialogs kept Cancel focused first. Missing app fixtures used private test identifiers. No apps were removed. Production stayed on 55.

## Build 57 · a9ac53e

The staged source passed 9,586 JVM checks, integrations, the offline SDK, 29 Node tests and both signed builds. Two additional offline Robolectric widget tests exercised image replacement, wrap, click binding and visibility. The isolated TV lab exercised English and Hebrew grid navigation, short rows, five and six columns, folders and Search, real tile displacement, OK and Back, reduced motion, bottom navigation, a top dock and an interrupted move. The movie trial skipped a duplicate and paused on focus. Earlier trials caught a layout invalidation issue. Independent review identified order overflow, refresh interruption and bottom navigation reachability. Regression checks passed after the fixes. The production installation matched the signed APK. The previous Android Settings task surfaced during replacement, so Home was re-opened without touching settings. The first-install time, default Home and Projectivy were retained. The owner TV showed four distinct Jellyfin titles with corresponding artwork, Down entered the grid and Back restored the original tile. Other wallpaper types and every possible TV font scale were not sampled.
