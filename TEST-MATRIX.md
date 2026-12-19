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
