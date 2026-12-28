# Horizon 4.0 master tracker

Original requirements grouped by source section. Private device and account identifiers omitted. Section headings supply target, dependencies, priority and owner for every row. Unless overridden in the evidence table, each row has host and device status **Not started** for this cycle, no related change yet, and remaining work to audit, implement gaps and verify. Investigating includes inherited functionality at a7be726. See LUCENT-3-PROGRESS.md for earlier evidence. Exclusions apply to power and deliberate connectivity disruption tests throughout.

## 1. Project information

All versions · P0 · Coordinator · Depends on baseline audit

ID | Requirement | Implementation
---|---|---
H1-001 | Current known version: | Investigating
H1-002 | Nocturne Lucent 3.0 RC 1, Build 28. | Device verified
H1-003 | Last known commit: | Investigating
H1-004 | `a7be7266e2d912d06e93ab87bfc64a69c90294b0` | Investigating
H1-005 | The repository may have newer commits. Always inspect the actual latest state before making changes. | Device verified
H1-006 | Android 14, SDK 34. | Investigating
H1-007 | Android Studio and development tools are available on my Windows PC. | Investigating
H1-008 | Nocturne is my current default launcher. | Device verified
H1-009 | Projectivy is installed as a recovery fallback. | Device verified
H1-010 | Start by locating the existing local repository, checking Git status, inspecting the latest remote commits, and connecting to the TV. | Investigating
H1-011 | If the connection fails, investigate the existing ADB configuration and wireless debugging discovery without rebooting or powering off the television. | Investigating

## 2. Mandatory rules

All versions · P0 · Coordinator · Depends on baseline audit

ID | Requirement | Implementation
---|---|---
H2-001 | These rules apply throughout the entire project: | Investigating
H2-002 | Work exclusively on `main`. | Investigating
H2-003 | Do not create additional Git branches. | Investigating
H2-004 | Preserve all existing user settings, profiles, layouts, wallpapers, favorites, folders, integrations, and application data. | Investigating
H2-005 | Preserve the existing Android package name and APK signing identity. | Investigating
H2-006 | Never uninstall Nocturne to install an update. | Investigating
H2-007 | Never remove, disable, modify, or replace Projectivy. | Investigating
H2-008 | Preserve Nocturne's existing default Home assignment. | Investigating
H2-009 | Do not use paid services, paid APIs, external AI APIs, or subscriptions. | Investigating
H2-010 | Do not require my PC to remain running for normal launcher functionality. | Investigating
H2-011 | Keep Jellyfin optional. Nocturne must remain a general-purpose launcher. | Investigating
H2-012 | Maintain complete Hebrew and English support, including correct RTL and LTR behavior. | Investigating
H2-013 | Never commit credentials, tokens, signing keys, private screenshots, or personal device information. | Investigating
H2-014 | Do not force-stop unrelated applications. | Investigating
H2-015 | Do not factory reset or clear application data. | Investigating
H2-016 | Do not introduce root requirements. | Investigating
H2-017 | Do not fabricate features, performance measurements, test results, or device capabilities. | Investigating
H2-018 | Critical television restriction | Investigating
H2-019 | DO NOT TURN OFF MY TV. | Investigating
H2-020 | Do not: | Investigating
H2-021 | Reboot the television. | Excluded by owner instruction
H2-022 | Shut it down. | Excluded by owner instruction
H2-023 | Put it into standby or sleep. | Excluded by owner instruction
H2-024 | Send power-button commands. | Excluded by owner instruction
H2-025 | Execute `adb reboot`. | Excluded by owner instruction
H2-026 | Simulate power loss. | Excluded by owner instruction
H2-027 | Force network disconnections. | Excluded by owner instruction
H2-028 | Perform tests that could intentionally turn off the display. | Excluded by owner instruction
H2-029 | Change system power settings. | Excluded by owner instruction
H2-030 | This restriction applies to you and every subagent. | Investigating
H2-031 | Normal application navigation, signed in-place updates, screenshots, diagnostics, and non-disruptive application testing are allowed. | Investigating
H2-032 | If a test requires violating these restrictions, mark it as excluded by owner instruction and continue with other tests. | Investigating

## 3. Mandatory subagent orchestration

All versions · P0 · Coordinator · Depends on baseline audit

ID | Requirement | Implementation
---|---|---
H3-001 | Use native Codex subagents extensively throughout development. | Investigating
H3-002 | Do not attempt to implement this entire project as one sequential agent. | Investigating
H3-003 | Act as the primary coordinator and delegate specialized work to independent agents. | Investigating
H3-004 | Use the maximum practical number of supported concurrent subagents without compromising quality or exhausting available resources unnecessarily. | Investigating
H3-005 | Suggested roles: | Investigating
H3-006 | Architecture and codebase audit agent. | Investigating
H3-007 | UI/UX and visual design agent. | Investigating
H3-008 | Android TV focus and D-pad navigation agent. | Investigating
H3-009 | Performance and rendering agent. | Investigating
H3-010 | Home editor and Spaces agent. | Investigating
H3-011 | Widgets and application organization agent. | Investigating
H3-012 | Phone Companion agent. | Investigating
H3-013 | Music, Spotify, and Spotv integration agent. | Investigating
H3-014 | Wallpaper, theme, and ambient engine agent. | Investigating
H3-015 | Intelligence and automation agent. | Investigating
H3-016 | Extensions architecture agent. | Investigating
H3-017 | Security and privacy agent. | Investigating
H3-018 | Hebrew, English, and accessibility agent. | Investigating
H3-019 | Testing and regression agent. | Investigating
H3-020 | Release and documentation agent. | Investigating
H3-021 | Use actual supported subagent tools and models. Do not invent unavailable agent capabilities. | Investigating
H3-022 | Delegate independent research, implementation, testing, and review tasks in parallel where appropriate. | Investigating
H3-023 | Avoid concurrent edits to the same files. Assign explicit file ownership and integration boundaries. | Investigating
H3-024 | Only the coordinator should control the final integration, shared Git operations, and physical TV testing schedule. | Investigating
H3-025 | Every significant implementation must receive independent review from another agent. | Investigating
H3-026 | If an agent discovers an issue, add it to the central tracker and ensure it is addressed. | Investigating
H3-027 | Use the strongest available reasoning model for architectural decisions, difficult debugging, security, and final reviews. Use efficient supported models for exploration, repetitive implementation, and routine testing. | Investigating

## 4. Initial comprehensive audit

All versions · P0 · Coordinator · Depends on baseline audit

ID | Requirement | Implementation
---|---|---
H4-001 | Before implementing new features, inspect the entire existing project. | Investigating
H4-002 | Read: | Investigating
H4-003 | `README.md` | Investigating
H4-004 | `PROGRESS.md` | Investigating
H4-005 | `LUCENT-3-PROGRESS.md` | Investigating
H4-006 | `INTEGRATIONS.md` | Investigating
H4-007 | All files under `reports/` | Investigating
H4-008 | All device scripts. | Investigating
H4-009 | All test scripts. | Investigating
H4-010 | AndroidManifest.xml. | Investigating
H4-011 | Build and signing configuration. | Investigating
H4-012 | Existing Java classes. | Investigating
H4-013 | Phone Companion HTML, JavaScript, and server implementation. | Investigating
H4-014 | Existing Git history and releases. | Investigating
H4-015 | Identify: | Investigating
H4-016 | Completed features. | Investigating
H4-017 | Partially implemented features. | Investigating
H4-018 | Unfinished features. | Investigating
H4-019 | Bugs. | Investigating
H4-020 | Security weaknesses. | Investigating
H4-021 | Architectural problems. | Investigating
H4-022 | Performance bottlenecks. | Investigating
H4-023 | Unused code and resources. | Investigating
H4-024 | Broken or misleading settings. | Investigating
H4-025 | Missing translations. | Investigating
H4-026 | Missing device verification. | Investigating
H4-027 | Features that exist but are difficult to discover. | Investigating
H4-028 | Differences between documentation and actual behavior. | Investigating
H4-029 | Do not blindly reimplement features that already exist. | Investigating
H4-030 | Verify them, improve them, and integrate them into the final product. | Investigating

## 5. Central development tracker

All versions · P0 · Coordinator · Depends on baseline audit

ID | Requirement | Implementation
---|---|---
H5-001 | Create and continuously maintain: | Investigating
H5-002 | `HORIZON-4.0-MASTER-TRACKER.md` | Investigating
H5-003 | The tracker must contain every requirement from this prompt and every additional issue discovered during development. | Investigating
H5-004 | For every item, record: | Investigating
H5-005 | Unique identifier. | Investigating
H5-006 | Feature or issue. | Investigating
H5-007 | Target version. | Investigating
H5-008 | Priority. | Investigating
H5-009 | Dependencies. | Investigating
H5-010 | Responsible agent. | Investigating
H5-011 | Implementation status. | Investigating
H5-012 | Test status. | Investigating
H5-013 | Physical device verification status. | Investigating
H5-014 | Related commits. | Investigating
H5-015 | Known limitations. | Investigating
H5-016 | Remaining work. | Investigating
H5-017 | Use these statuses: | Investigating
H5-018 | Not started. | Investigating
H5-019 | Investigating. | Investigating
H5-020 | In development. | Investigating
H5-021 | Implemented. | Investigating
H5-022 | Host tested. | Investigating
H5-023 | Device verified. | Investigating
H5-024 | Blocked. | Investigating
H5-025 | Excluded by owner instruction. | Investigating
H5-026 | A feature is not complete simply because its code compiles. | Investigating
H5-027 | Do not lose requirements between context compactions, model changes, or subagent sessions. | Investigating
H5-028 | Update the tracker after every major implementation milestone. | Investigating
H5-029 | Also maintain: | Investigating
H5-030 | `ARCHITECTURE.md` | Investigating
H5-031 | `TEST-MATRIX.md` | Investigating
H5-032 | `PERFORMANCE-HISTORY.md` | Investigating
H5-033 | `SECURITY-REVIEW.md` | Investigating
H5-034 | `CHANGELOG.md` | Investigating
H5-035 | `NEXT-STEPS.md` | Investigating
H5-036 | These documents must make it possible for a completely new Codex session to resume development without losing context. | Investigating
H5-037 | Implement every milestone below, in order where dependencies require it. | Investigating
H5-038 | Do not stop after finishing a single version. | Investigating

## 6. Nocturne 3.0 Final — Lucent

3.0 · P0 · Coordinator · Depends on baseline audit

ID | Requirement | Implementation
---|---|---
H6-001 | Complete and stabilize the existing Lucent experience. | Investigating
H6-002 | Finish and improve: | Investigating
H6-003 | Interactive Home editor. | Investigating
H6-004 | Grid positioning. | Investigating
H6-005 | Widget resizing. | Investigating
H6-006 | Alignment guides. | Investigating
H6-007 | Collision detection. | Investigating
H6-008 | Independent dock positioning. | Investigating
H6-009 | Dock resizing and customization. | Investigating
H6-010 | Saved layouts. | Investigating
H6-011 | Layout previews. | Investigating
H6-012 | Undo and redo. | Investigating
H6-013 | Layout duplication. | Investigating
H6-014 | Profile-specific layouts. | Investigating
H6-015 | Application folders. | Investigating
H6-016 | Automatic folder organization. | Investigating
H6-017 | Custom application artwork. | Investigating
H6-018 | Custom folder artwork. | Investigating
H6-019 | Widget gallery. | Investigating
H6-020 | Control Center customization. | Investigating
H6-021 | Local search. | Investigating
H6-022 | Notification Center. | Investigating
H6-023 | System-wide Now Playing. | Investigating
H6-024 | Wallpaper Studio. | Investigating
H6-025 | Theme Studio. | Investigating
H6-026 | Ambient mode. | Investigating
H6-027 | Local profiles. | Investigating
H6-028 | Phone Companion. | Investigating
H6-029 | Scheduled layouts and themes. | Investigating
H6-030 | Backup and recovery. | Investigating
H6-031 | Improve the existing interface without removing its recognizable Lucent visual identity. | Investigating
H6-032 | Resolve clipping, inconsistent spacing, incorrect focus, missing states, inaccessible buttons, confusing menus, and translation problems. | In development
H6-033 | Finish all practical release gates documented in the current repository. | Investigating
H6-034 | Do not claim that excluded power-related tests have passed. | Investigating

## 7. Nocturne 3.1 — Motion

3.1 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H7-001 | Build a unified Lucent Motion Engine. | In development
H7-002 | Implement: | Not started
H7-003 | Smooth focus transitions. | Device verified
H7-004 | Natural application selection animations. | Device verified
H7-005 | Fluid folder opening and closing. | Not started
H7-006 | Animated widget resizing. | Not started
H7-007 | Smooth Home layout changes. | In development
H7-008 | Page transitions. | Not started
H7-009 | Shared-element transitions where appropriate. | In development
H7-010 | Wallpaper crossfades. | Not started
H7-011 | Subtle parallax and depth. | Not started
H7-012 | Animated Control Center. | Not started
H7-013 | Smooth dialog transitions. | Not started
H7-014 | Staggered content entrances. | Device verified
H7-015 | Animated theme changes. | Not started
H7-016 | Consistent easing curves. | Not started
H7-017 | Adjustable animation speed. | Host tested
H7-018 | Reduced-motion accessibility mode. | Device verified
H7-019 | Low-performance animation mode. | Implemented
H7-020 | Improve Lucent Glass: | Not started
H7-021 | Adaptive glass opacity. | Host tested
H7-022 | Background-aware contrast. | Host tested
H7-023 | Dynamic tinting. | Not started
H7-024 | Better optical depth. | Implemented
H7-025 | Consistent corner radii. | Not started
H7-026 | More natural highlights. | Implemented
H7-027 | Improved text readability. | Implemented
H7-028 | Efficient cached blur. | Not started
H7-029 | Configurable glass intensity. | Not started
H7-030 | Do not replace efficient cached rendering with expensive effects without benchmarking. | Not started
H7-031 | Animations must stop when they are not visible or necessary. | In development
H7-032 | Avoid excessive GPU usage, constant redraws, unnecessary allocations, and continuous background animations. | Not started
H7-033 | The result should feel premium, intentional, and comparable in polish to modern high-end television interfaces while retaining its own identity. | Not started

## 8. Nocturne 3.2 — Intelligence

3.2 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H8-001 | Create Lucent Intelligence, a fully local personalization and automation engine. | In development
H8-002 | No paid AI services or cloud inference. | Implemented
H8-003 | Implement: | Not started
H8-004 | Time-of-day application suggestions. | Implemented
H8-005 | Local usage-pattern analysis. | Implemented
H8-006 | Frequently used application recommendations. | Implemented
H8-007 | Intelligent folder suggestions. | Implemented
H8-008 | Automatic application categorization. | Implemented
H8-009 | Smart folders. | Host tested
H8-010 | Widget recommendations. | Not started
H8-011 | Contextual Control Center shortcuts. | Not started
H8-012 | Personalized Home greetings. | Implemented
H8-013 | Suggested layout improvements. | Not started
H8-014 | Recently used application intelligence. | Implemented
H8-015 | User-controlled recommendation history. | Host tested
H8-016 | Explainable recommendations. | Host tested
H8-017 | Ability to disable every intelligent feature. | In development
H8-018 | Build a complete Routine Engine. | In development
H8-019 | Supported conditions should include, where technically available: | Not started
H8-020 | Time of day. | Host tested
H8-021 | Day of week. | Host tested
H8-022 | Active profile. | Not started
H8-023 | Current Space. | Host tested
H8-024 | Music playback state. | Host tested
H8-025 | Network availability. | Host tested
H8-026 | User-triggered actions. | Host tested
H8-027 | Application usage events. | In development
H8-028 | Supported actions: | Not started
H8-029 | Change layout. | Implemented
H8-030 | Change theme. | Implemented
H8-031 | Change wallpaper. | Implemented
H8-032 | Activate a Space. | Implemented
H8-033 | Change visible widgets. | Not started
H8-034 | Change Ambient configuration. | Implemented
H8-035 | Change Control Center shortcuts. | Device verified
H8-036 | Open an application when explicitly configured and supported. | Host tested
H8-037 | Provide a visual routine editor, condition builder, schedule preview, enable/disable controls, and local execution history. | Host tested
H8-038 | Do not allow routines to power off, reboot, or put the television into standby. | Host tested

## 9. Nocturne 3.3 — Spaces

3.3 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H9-001 | Build Lucent Spaces. | Implemented
H9-002 | Spaces are independent customizable Home experiences, not merely wallpaper presets. | Implemented
H9-003 | Include default examples: | Not started
H9-004 | Personal. | Host tested
H9-005 | Cinema. | Host tested
H9-006 | Music. | Host tested
H9-007 | Gaming. | Host tested
H9-008 | Minimal. | Host tested
H9-009 | Smart Home. | Host tested
H9-010 | Productivity. | Host tested
H9-011 | Night. | Host tested
H9-012 | Each Space should support its own: | Not started
H9-013 | Wallpaper. | Device verified
H9-014 | Theme. | Host tested
H9-015 | Accent colors. | Host tested
H9-016 | Dock. | Device verified
H9-017 | Application shortcuts. | Host tested
H9-018 | Folders. | Host tested
H9-019 | Widget configuration. | Device verified
H9-020 | Layout. | Device verified
H9-021 | Control Center configuration. | Host tested
H9-022 | Ambient configuration. | Host tested
H9-023 | Implement: | Not started
H9-024 | Space creation. | Device verified
H9-025 | Rename. | Device verified
H9-026 | Duplicate. | Host tested
H9-027 | Delete. | In development
H9-028 | Reordering. | Host tested
H9-029 | Visual previews. | Device verified
H9-030 | Fast switching. | Device verified
H9-031 | Animated transitions. | Not started
H9-032 | Remote-friendly Space selector. | Device verified
H9-033 | Phone Companion editing. | Host tested
H9-034 | Scheduled activation. | Implemented
H9-035 | Optional intelligent suggestions. | Not started
H9-036 | Per-profile Space management. | Device verified
H9-037 | Import and export. | Host tested
H9-038 | Safe migration from existing layouts. | Host tested
H9-039 | Keep the existing Home layout intact during migration. | Host tested
H9-040 | Make Spaces optional so users who prefer a single Home screen can continue using it normally. | Host tested

## 10. Advanced widget system

3.3 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H10-001 | Build a complete modular widget architecture. | In development
H10-002 | Improve the existing widgets and add: | Not started
H10-003 | Digital clock. | Implemented
H10-004 | Analog clock. | Implemented
H10-005 | Date. | Implemented
H10-006 | Calendar agenda. | Implemented
H10-007 | Weather. | Implemented
H10-008 | Weather forecast. | Implemented
H10-009 | Now Playing. | Implemented
H10-010 | Album artwork. | Implemented
H10-011 | Music controls. | Implemented
H10-012 | Recently used applications. | Implemented
H10-013 | Favorite applications. | Implemented
H10-014 | Application folders. | Implemented
H10-015 | Application shortcuts. | Implemented
H10-016 | Continue Watching. | Implemented
H10-017 | Recently added Jellyfin content. | Device verified
H10-018 | Network status. | Implemented
H10-019 | IP address. | Host tested
H10-020 | Storage usage. | Implemented
H10-021 | RAM usage. | Implemented
H10-022 | CPU information where available. | Host tested
H10-023 | Temperature where available. | Not started
H10-024 | Server status. | Host tested
H10-025 | Countdown. | Implemented
H10-026 | Custom text. | Implemented
H10-027 | Photo slideshow. | Host tested
H10-028 | Smart Home shortcuts. | Host tested
H10-029 | Space switcher. | Device verified
H10-030 | Routine shortcuts. | Host tested
H10-031 | Quick settings. | Host tested
H10-032 | Implement: | Not started
H10-033 | Multiple widget sizes. | Implemented
H10-034 | Individual appearance settings. | Host tested
H10-035 | Custom colors. | Host tested
H10-036 | Refresh intervals. | Host tested
H10-037 | Interactive widgets. | Device verified
H10-038 | Widget stacks. | Device verified
H10-039 | Stack switching. | Implemented
H10-040 | Preview thumbnails. | Implemented
H10-041 | Categorized widget gallery. | Device verified
H10-042 | Searchable widget gallery. | Host tested
H10-043 | Per-widget transparency. | Host tested
H10-044 | Configurable titles. | Device verified
H10-045 | Profile and Space compatibility. | Implemented
H10-046 | Graceful unavailable-data states. | Implemented
H10-047 | Do not fabricate hardware sensor values or unsupported system information. | Implemented

## 11. Advanced application organization

3.3 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H11-001 | Implement: | Not started
H11-002 | Nested folders. | Device verified
H11-003 | Smart folders. | Host tested
H11-004 | Custom folder icons. | Device verified
H11-005 | Folder cover images. | Implemented
H11-006 | Folder colors. | Implemented
H11-007 | Folder appearance presets. | Host tested
H11-008 | Application aliases. | Implemented
H11-009 | Custom banners. | Implemented
H11-010 | Application hiding. | Implemented
H11-011 | Application sorting. | Host tested
H11-012 | Recently installed applications. | Host tested
H11-013 | Frequently used applications. | Implemented
H11-014 | Folder pinning. | Host tested
H11-015 | Dock folder customization. | Implemented
H11-016 | Application usage statistics where permitted. | Implemented
H11-017 | Improved automatic grouping. | Implemented
H11-018 | Preview and approval of bulk organization changes. | Implemented
H11-019 | Reliable undo. | Host tested
H11-020 | Automatic organization must never silently destroy manual organization. | Host tested

## 12. Complete Wallpaper Studio

3.3 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H12-001 | Implement: | Not started
H12-002 | Local wallpaper library. | Device verified
H12-003 | Wallpaper collections. | Device verified
H12-004 | Personal photo collections. | Device verified
H12-005 | Wallpaper rotation. | Host tested
H12-006 | Scheduled wallpapers. | Host tested
H12-007 | Image cropping. | Device verified
H12-008 | Position and scaling. | Implemented
H12-009 | Saturation. | Implemented
H12-010 | Contrast. | Implemented
H12-011 | Exposure. | Implemented
H12-012 | Blur. | Implemented
H12-013 | Dimming. | Implemented
H12-014 | Color temperature. | Implemented
H12-015 | Gradient overlays. | Implemented
H12-016 | Vignette. | Implemented
H12-017 | Live previews. | Implemented
H12-018 | Wallpaper favorites. | Device verified
H12-019 | Import and export. | Implemented
H12-020 | Per-profile wallpapers. | Implemented
H12-021 | Per-Space wallpapers. | Implemented
H12-022 | Album-art wallpapers. | Implemented
H12-023 | Photo slideshow. | Implemented
H12-024 | Animated wallpapers. | Implemented
H12-025 | Video wallpapers using efficient native playback. | Device verified
H12-026 | Video and animated wallpapers must include: | Not started
H12-027 | Performance limits. | Host tested
H12-028 | Resolution limits where necessary. | Host tested
H12-029 | Pause when not visible. | Device verified
H12-030 | No unnecessary background decoding. | Implemented
H12-031 | Static fallback. | Device verified
H12-032 | Low-memory handling. | Device verified
H12-033 | Optional disable controls. | Device verified
H12-034 | Provide a curated selection of original or appropriately licensed visual presets. | Implemented

## 13. Complete Theme Studio

3.3 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H13-001 | Implement: | Not started
H13-002 | Theme creation. | Implemented
H13-003 | Theme editing. | Implemented
H13-004 | Theme duplication. | Implemented
H13-005 | Theme previews. | Implemented
H13-006 | Theme gallery. | Implemented
H13-007 | Theme import and export. | Implemented
H13-008 | Custom accent colors. | Device verified
H13-009 | Dynamic wallpaper-derived colors. | Device verified
H13-010 | Album-art-derived colors. | Implemented
H13-011 | Background colors. | Implemented
H13-012 | Surface colors. | Device verified
H13-013 | Text colors. | Device verified
H13-014 | Glass opacity. | Implemented
H13-015 | Corner radius. | Implemented
H13-016 | Focus indicators. | Device verified
H13-017 | Typography. | Implemented
H13-018 | Font size. | Implemented
H13-019 | Widget styling. | Implemented
H13-020 | Dock styling. | Implemented
H13-021 | Navigation styling. | Implemented
H13-022 | Light, dark, and adaptive appearance. | Implemented
H13-023 | Scheduled themes. | Host tested
H13-024 | Per-Space themes. | Implemented
H13-025 | Per-profile themes. | Implemented
H13-026 | Add several distinctive premium presets while preserving the original Lucent themes. | Implemented
H13-027 | Add Typography Studio and Sound Studio. | Implemented
H13-028 | Sound Studio should include optional navigation sounds, confirmation sounds, volume controls, sound presets, and the ability to disable all interface sounds. | Implemented

## 14. Advanced Ambient Experience

3.3 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H14-001 | Build a complete personalized Ambient system. | Implemented
H14-002 | Include: | Not started
H14-003 | Minimal clock. | Implemented
H14-004 | Analog clock. | Implemented
H14-005 | Weather dashboard. | Implemented
H14-006 | Music artwork. | Implemented
H14-007 | Music visual experience. | Implemented
H14-008 | Photo slideshow. | Device verified
H14-009 | Wallpaper gallery. | Device verified
H14-010 | Calendar dashboard. | Implemented
H14-011 | Personal information dashboard. | Device verified
H14-012 | Night appearance. | Implemented
H14-013 | Custom Ambient layouts. | Device verified
H14-014 | Per-Space Ambient settings. | Implemented
H14-015 | Scheduled appearance. | Host tested
H14-016 | Configurable transitions. | Implemented
H14-017 | Configurable information density. | Host tested
H14-018 | Burn-in mitigation. | Implemented
H14-019 | Low-resource rendering. | Implemented
H14-020 | Ambient mode must not turn off the television or change system power behavior. | Implemented

## 15. Nocturne 3.4 — Connected

3.4 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H15-001 | Complete the Phone Companion and connected ecosystem. | In development
H15-002 | The companion must communicate directly with the TV over the local network without requiring a continuously running PC or paid cloud service. | Implemented
H15-003 | Improve the existing companion rather than starting over unnecessarily. | Implemented
H15-004 | Implement: | Not started
H15-005 | Secure QR pairing. | Implemented
H15-006 | Explicit TV approval. | Implemented
H15-007 | Remembered devices. | Implemented
H15-008 | Trusted-device management. | Implemented
H15-009 | Device revocation. | Implemented
H15-010 | Reconnection. | Implemented
H15-011 | Local network discovery. | In development
H15-012 | Address-change handling. | Not started
H15-013 | Clear connection states. | Implemented
H15-014 | Session expiration. | Implemented
H15-015 | Connection recovery. | In development
H15-016 | Responsive mobile interface. | Implemented
H15-017 | Hebrew and English. | Host tested
H15-018 | Correct RTL support. | Host tested
H15-019 | Installable web application where browser security requirements permit it. | In development
H15-020 | Safe handling of local HTTPS certificates. | Implemented
H15-021 | Native Android companion option if necessary and practical. | Not started
H15-022 | Companion features: | Not started
H15-023 | Remote navigation. | Implemented
H15-024 | D-pad controls. | Device verified
H15-025 | Gestures. | Implemented
H15-026 | Launcher search. | Implemented
H15-027 | Application launching. | Host tested
H15-028 | Home editing. | Implemented
H15-029 | Widget dragging. | Implemented
H15-030 | Widget resizing. | Implemented
H15-031 | Dock editing. | Implemented
H15-032 | Folder editing. | Implemented
H15-033 | Application renaming. | Implemented
H15-034 | Application artwork uploads. | Host tested
H15-035 | Wallpaper uploads. | Implemented
H15-036 | Theme editing. | Implemented
H15-037 | Space management. | Implemented
H15-038 | Profile management. | Implemented
H15-039 | Routine management. | Host tested
H15-040 | Control Center editing. | Implemented
H15-041 | Music controls. | Implemented
H15-042 | Backup and restore. | In development
H15-043 | Live launcher preview. | Implemented
H15-044 | Device diagnostics. | In development
H15-045 | Do not bypass Android security restrictions to control other applications. | Host tested
H15-046 | Clearly distinguish launcher-only remote control from system-wide capabilities. | Implemented
H15-047 | Do not weaken authentication or TLS security simply to make pairing easier. | Implemented
H15-048 | If physical phone interaction is required, complete everything else first and provide a concise verification checklist. | Not started
H15-049 | Home server integrations | Not started
H15-050 | Add optional integrations for: | Not started
H15-051 | Jellyfin. | Implemented
H15-052 | Home Assistant. | Host tested
H15-053 | Local server status. | Implemented
H15-054 | Configurable HTTP/HTTPS health endpoints. | Implemented
H15-055 | Local network services. | Not started
H15-056 | Provide secure credential handling and avoid unnecessary network scanning. | Not started
H15-057 | All integrations must remain optional. | Implemented

## 16. Advanced Control Center

3.4 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H16-001 | Build a modular Control Center. | In development
H16-002 | Implement: | Not started
H16-003 | Custom tile positioning. | Host tested
H16-004 | Tile resizing. | Host tested
H16-005 | Tile reordering. | Host tested
H16-006 | Multiple tile styles. | Host tested
H16-007 | Application shortcuts. | Implemented
H16-008 | Media controls. | Implemented
H16-009 | Network information. | Implemented
H16-010 | System information. | Implemented
H16-011 | Theme switching. | Implemented
H16-012 | Space switching. | Implemented
H16-013 | Profile switching. | Implemented
H16-014 | Ambient shortcuts. | Implemented
H16-015 | Routine shortcuts. | Implemented
H16-016 | Phone Companion access. | Implemented
H16-017 | Home Assistant shortcuts. | Host tested
H16-018 | Server status. | Host tested
H16-019 | Privacy mode. | Host tested
H16-020 | Guest mode. | Host tested
H16-021 | Configurable appearance. | Host tested
H16-022 | Only expose real system controls supported by Android and the device. | Implemented
H16-023 | Unsupported controls should be clearly explained or omitted. | Implemented

## 17. Notification and discovery experience

3.4 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H17-001 | Implement: | Not started
H17-002 | Notification Center improvements. | Implemented
H17-003 | Per-application notification filters. | Host tested
H17-004 | Notification grouping. | Host tested
H17-005 | Optional local notification history. | Host tested
H17-006 | Privacy-sensitive previews. | Implemented
H17-007 | Supported notification actions. | Implemented
H17-008 | Clear history. | Host tested
H17-009 | Notification indicators. | Device verified
H17-010 | Dynamic Island-style launcher overlay. | Implemented
H17-011 | Media and notification status indicators. | Implemented
H17-012 | Universal local search. | Device verified
H17-013 | Command Palette. | Implemented
H17-014 | Searchable settings. | Implemented
H17-015 | Searchable widgets. | Implemented
H17-016 | Searchable Spaces. | Implemented
H17-017 | Searchable routines. | Implemented
H17-018 | Recent search history. | Implemented
H17-019 | Application aliases. | Implemented
H17-020 | Improved App Switcher. | Device verified
H17-021 | Do not persist sensitive notification content by default. | Host tested
H17-022 | Respect Android permissions and user privacy. | Implemented

## 18. Nocturne 3.5 — Resonance

3.5 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H18-001 | Build an exceptional music experience. | In development
H18-002 | My related projects: | Not started
H18-003 | Inspect these repositories to understand their playback, lyrics, synchronization, animation, and visual capabilities. | Investigating
H18-004 | Implement: | Not started
H18-005 | Expanded system-wide Now Playing. | Implemented
H18-006 | Full-screen music player. | Implemented
H18-007 | Compact music player. | Implemented
H18-008 | Home music widget. | Implemented
H18-009 | Album artwork. | Implemented
H18-010 | Dynamic album-derived colors. | Implemented
H18-011 | Album-art backgrounds. | Implemented
H18-012 | Smooth artwork transitions. | Implemented
H18-013 | Playback progress interpolation. | Host tested
H18-014 | Play and pause. | Implemented
H18-015 | Previous and next. | Implemented
H18-016 | Seeking. | Implemented
H18-017 | Media session switching. | Host tested
H18-018 | Source application identification. | Implemented
H18-019 | Music-focused Ambient mode. | Implemented
H18-020 | Music Space. | Implemented
H18-021 | Phone Companion playback controls. | Implemented
H18-022 | Dynamic music indicators. | Implemented
H18-023 | Graceful handling of missing metadata. | Host tested
H18-024 | Correct behavior during track changes. | Implemented
H18-025 | Spotv integration | Blocked
H18-026 | Investigate and design a real optional integration with Spotv. | Investigating
H18-027 | Do not assume that its existing launcher activity provides a lyrics API. | Not started
H18-028 | If an integration interface is required, design a documented, versioned, permission-aware contract for: | Investigating
H18-029 | Current track identity. | Host tested
H18-030 | Playback position. | Host tested
H18-031 | Playback state. | Host tested
H18-032 | Lyrics availability. | Host tested
H18-033 | Line timing. | Host tested
H18-034 | Word timing. | Host tested
H18-035 | Letter timing where genuine data exists. | Host tested
H18-036 | Reuse existing lyrics logic where technically appropriate and permitted. | Not started
H18-037 | Do not fabricate synchronization timestamps. | Host tested
H18-038 | Do not modify my other repositories without separate permission. If changes are necessary there, prepare the required interface specification and integration instructions while implementing the Nocturne side. | Implemented
H18-039 | Add an optional beautiful full-screen lyrics experience inspired by the quality of my existing music projects. | Implemented
H18-040 | Ensure that all media features respect Android media-session capabilities. | Implemented
H18-041 | Do not represent unsupported Spotify operations as functional. | Implemented

## 19. Profiles, privacy, and accessibility

3.5 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H19-001 | Complete the profile system. | In development
H19-002 | Implement: | Not started
H19-003 | Independent profile preferences. | Device verified
H19-004 | Independent Spaces. | Device verified
H19-005 | Independent layouts. | Device verified
H19-006 | Independent themes. | Host tested
H19-007 | Independent application organization. | Host tested
H19-008 | Profile-specific integrations where practical. | In development
H19-009 | Profile switching. | Device verified
H19-010 | Guest mode. | Device verified
H19-011 | Privacy mode. | Device verified
H19-012 | Optional local profile PIN protection. | Implemented
H19-013 | Profile export and import. | Host tested
H19-014 | Safe profile deletion. | Host tested
H19-015 | A launcher-level PIN must not be described as system-level Android security. | Implemented
H19-016 | Accessibility: | Not started
H19-017 | Large text. | Implemented
H19-018 | High contrast. | Implemented
H19-019 | Reduced motion. | Host tested
H19-020 | Clear focus indicators. | Device verified
H19-021 | Remote-only navigation. | Implemented
H19-022 | Consistent Back behavior. | Not started
H19-023 | Accessible labels. | Implemented
H19-024 | Hebrew and English. | In development
H19-025 | Complete RTL and LTR verification. | In development
H19-026 | Readability from normal television viewing distance. | Not started

## 20. Backup and Recovery Center

3.5 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H20-001 | Build a complete local backup and recovery system. | In development
H20-002 | Include: | Not started
H20-003 | Full launcher configuration backup. | In development
H20-004 | Layout backup. | Implemented
H20-005 | Theme backup. | Implemented
H20-006 | Space backup. | Host tested
H20-007 | Widget backup. | Implemented
H20-008 | Folder backup. | Implemented
H20-009 | Routine backup. | Device verified
H20-010 | Profile backup. | Host tested
H20-011 | Optional artwork and wallpaper backup. | Device verified
H20-012 | Automatic local backups. | Host tested
H20-013 | Backup history. | Host tested
H20-014 | Restore previews. | Device verified
H20-015 | Selective restore. | Device verified
H20-016 | Schema migration. | Host tested
H20-017 | Integrity validation. | Host tested
H20-018 | Corrupt backup handling. | Host tested
H20-019 | Previous-known-good configuration. | Implemented
H20-020 | Safe mode. | Implemented
H20-021 | Recovery Center. | Device verified
H20-022 | Reset individual modules. | Device verified
H20-023 | Recovery from missing applications. | Device verified
H20-024 | Recovery from invalid layouts. | Host tested
H20-025 | Never include credentials or private authentication material in ordinary unencrypted exports. | In development
H20-026 | Test recovery using disposable fixtures and profiles rather than destroying my actual configuration. | Device verified

## 21. Nocturne 4.0 — Horizon

4.0 · P1 · Coordinator · Depends on verified Lucent baseline and relevant earlier modules

ID | Requirement | Implementation
---|---|---
H21-001 | Build a complete modular extension ecosystem. | In development
H21-002 | The goal is to make Nocturne extensible without modifying its core for every new feature. | In development
H21-003 | Start with a safe declarative extension architecture. | Host tested
H21-004 | Implement: | Not started
H21-005 | Versioned extension manifest. | Host tested
H21-006 | Extension registry. | Host tested
H21-007 | Compatibility requirements. | Host tested
H21-008 | Capability declarations. | Host tested
H21-009 | Permission model. | Host tested
H21-010 | Extension validation. | Host tested
H21-011 | Extension installation. | Device verified
H21-012 | Enable and disable. | Device verified
H21-013 | Uninstallation. | Device verified
H21-014 | Local extension management. | Host tested
H21-015 | Extension settings. | Host tested
H21-016 | Extension error isolation. | Device verified
H21-017 | Extension recovery. | Device verified
H21-018 | Developer diagnostics. | Host tested
H21-019 | Extension documentation. | Host tested
H21-020 | Example extensions. | Host tested
H21-021 | Local package import. | Host tested
H21-022 | Optional catalog support. | Host tested
H21-023 | Manual update checking. | Host tested
H21-024 | Supported extension types should include: | Not started
H21-025 | Widgets. | Host tested
H21-026 | Themes. | Host tested
H21-027 | Wallpaper collections. | Host tested
H21-028 | Icon and banner packs. | Device verified
H21-029 | Control Center tiles. | Host tested
H21-030 | Search providers. | Host tested
H21-031 | Space presets. | Host tested
H21-032 | Ambient presets. | Host tested
H21-033 | Routine actions. | In development
H21-034 | Routine conditions. | Host tested
H21-035 | Supported integration adapters. | Host tested
H21-036 | Do not introduce arbitrary downloaded executable code, unrestricted filesystem access, unsafe scripting, or uncontrolled Android permissions. | Host tested
H21-037 | Prefer declarative schemas and narrowly scoped, built-in capability adapters. | Host tested
H21-038 | If advanced executable extensions are considered, perform a separate security and Android compatibility assessment before implementing them. | Not started
H21-039 | Create a polished Extension Manager with: | Device verified
H21-040 | Installed extensions. | Device verified
H21-041 | Browse. | Device verified
H21-042 | Categories. | Implemented
H21-043 | Search. | Implemented
H21-044 | Extension details. | Device verified
H21-045 | Screenshots. | Host tested
H21-046 | Compatibility indicators. | Implemented
H21-047 | Permissions. | Implemented
H21-048 | Version information. | Implemented
H21-049 | Enable/disable controls. | Device verified
H21-050 | Manual updates. | Device verified
H21-051 | Error messages. | Implemented
H21-052 | Provide a complete developer guide and working sample extensions. | Host tested

## 22. Architecture and maintainability

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H22-001 | The previous audit found approximately 6,590 lines in `MainActivity.java`. | Not started
H22-002 | Inspect the actual current size and responsibilities. | Not started
H22-003 | Gradually separate major systems into maintainable components, potentially including: | Not started
H22-004 | HomeController. | Not started
H22-005 | FocusEngine. | Not started
H22-006 | AnimationEngine. | Not started
H22-007 | SettingsController. | Not started
H22-008 | CompanionController. | Not started
H22-009 | MediaController. | Not started
H22-010 | WallpaperEngine. | Not started
H22-011 | ThemeEngine. | Not started
H22-012 | RoutineEngine. | Not started
H22-013 | SpaceManager. | Not started
H22-014 | WidgetRegistry. | Not started
H22-015 | ExtensionManager. | Not started
H22-016 | BackupManager. | Not started
H22-017 | ProfileManager. | Not started
H22-018 | DiagnosticsManager. | Not started
H22-019 | These names are suggestions, not mandatory architecture. | Not started
H22-020 | Choose the structure that best fits the existing code. | Not started
H22-021 | Avoid unnecessary full rewrites. | Not started
H22-022 | Preserve behavior and performance during refactoring. | Not started
H22-023 | Keep UI, persistence, network operations, rendering, and business logic appropriately separated. | Not started
H22-024 | Add versioned schemas, validation, bounded caches, lifecycle-aware components, and reliable resource cleanup. | Not started
H22-025 | Review the existing global `usesCleartextTraffic="true"` setting. Reduce unnecessary cleartext exposure while preserving legitimate local Jellyfin and other explicitly configured integrations. | Not started

## 23. Performance engineering

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H23-001 | Performance is a core requirement, not an optional final task. | Not started
H23-002 | The previous Build 28 measurements reported: | Not started
H23-003 | Short navigation p95: 25 ms. | Not started
H23-004 | Short navigation jank: approximately 0.24%. | Not started
H23-005 | Extended navigation p95: 25 ms. | Not started
H23-006 | Extended navigation jank: approximately 0.08%. | Not started
H23-007 | Median warm startup: 429 ms. | Not started
H23-008 | PSS: approximately 100257 KiB in the recorded sample. | Not started
H23-009 | These are historical reference measurements, not guaranteed current results. | Not started
H23-010 | Establish a fresh baseline using matched device conditions. | Not started
H23-011 | Target: | Not started
H23-012 | Smooth 60 FPS presentation wherever hardware permits. | Not started
H23-013 | Minimal missed frame deadlines. | Not started
H23-014 | No significant regression from the existing launcher. | Not started
H23-015 | Fast application launching. | Not started
H23-016 | Fast Home restoration. | Not started
H23-017 | Low input latency. | Not started
H23-018 | Controlled RAM usage. | Not started
H23-019 | Controlled graphics memory. | Not started
H23-020 | Minimal idle CPU usage. | Not started
H23-021 | No unnecessary network requests. | Not started
H23-022 | No unnecessary background work. | Not started
H23-023 | Investigate: | Not started
H23-024 | Main-thread blocking. | Not started
H23-025 | Layout passes. | Not started
H23-026 | View reconstruction. | Not started
H23-027 | Focus transitions. | Not started
H23-028 | Bitmap allocations. | Not started
H23-029 | Image decoding. | Not started
H23-030 | Hardware layers. | Not started
H23-031 | Blur rendering. | Not started
H23-032 | Animation invalidation. | Not started
H23-033 | Memory leaks. | Not started
H23-034 | Network timeouts. | Not started
H23-035 | Cache behavior. | Not started
H23-036 | Lifecycle cleanup. | Not started
H23-037 | Widget refresh frequency. | Not started
H23-038 | Use actual Android diagnostics, existing benchmark scripts, frame statistics, and Perfetto where practical. | Not started
H23-039 | Do not claim 60 FPS based on visual appearance alone. | Not started
H23-040 | Benchmark comparable configurations before and after major changes. | Not started
H23-041 | If a feature causes a regression, optimize it or provide an efficient fallback. | Not started

## 24. Testing and physical device verification

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H24-001 | For every major milestone: | Not started
H24-002 | Run existing automated tests. | Not started
H24-003 | Add relevant new tests. | Not started
H24-004 | Build the application. | Not started
H24-005 | Verify the APK signature. | Not started
H24-006 | Install the update in place. | Not started
H24-007 | Confirm that existing data remains intact. | Not started
H24-008 | Confirm that Nocturne remains the default Home launcher. | Not started
H24-009 | Confirm that Projectivy remains available. | Not started
H24-010 | Test the new functionality on the actual TV. | Not started
H24-011 | Inspect screenshots and visual states. | Not started
H24-012 | Test D-pad navigation. | In development
H24-013 | Test Hebrew and English. | Not started
H24-014 | Check logs for errors. | Not started
H24-015 | Measure performance. | Not started
H24-016 | Fix regressions. | Not started
H24-017 | Update documentation and the tracker. | Not started
H24-018 | Commit the verified milestone. | Not started
H24-019 | Use ADB to inspect actual behavior, not just screenshots from an emulator. | Not started
H24-020 | Test: | Not started
H24-021 | Home navigation. | Not started
H24-022 | Every settings category. | Not started
H24-023 | All major dialogs. | Not started
H24-024 | Focus restoration. | In development
H24-025 | Back navigation. | Not started
H24-026 | Widgets. | Not started
H24-027 | Layout persistence. | Not started
H24-028 | Spaces. | Not started
H24-029 | Themes. | Not started
H24-030 | Profiles. | Not started
H24-031 | Folders. | Not started
H24-032 | Search. | Not started
H24-033 | Media sessions. | Not started
H24-034 | Track changes. | Not started
H24-035 | Playback controls. | Not started
H24-036 | Companion security. | Not started
H24-037 | Backup restoration. | Not started
H24-038 | Invalid configuration. | Not started
H24-039 | Missing applications. | Not started
H24-040 | Denied permissions. | Not started
H24-041 | Extension installation and removal. | Not started
H24-042 | Error recovery. | Not started
H24-043 | Long-duration application stability without power tests. | Not started
H24-044 | Do not perform destructive testing on my real profile. | Not started
H24-045 | Do not interrupt active television usage unnecessarily. | Not started
H24-046 | Do not power off, reboot, sleep, or disconnect the TV. | Not started

## 25. Git and release management

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H25-001 | Use small, meaningful commits on `main`. | Not started
H25-002 | Do not leave all development in one massive uncommitted change. | Not started
H25-003 | After each verified milestone: | Not started
H25-004 | Review the diff. | Not started
H25-005 | Run relevant tests. | Not started
H25-006 | Commit the changes. | Not started
H25-007 | Update the tracker. | Not started
H25-008 | Push verified changes to the existing GitHub `main` branch. | Not started
H25-009 | Do not force-push or rewrite history. | Not started
H25-010 | If remote changes conflict with local work, reconcile them safely. | Not started
H25-011 | Create local signed APK artifacts for: | Not started
H25-012 | 3.0 Final. | Not started
H25-013 | 3.1 Motion. | Not started
H25-014 | 3.2 Intelligence. | Not started
H25-015 | 3.3 Spaces. | Not started
H25-016 | 3.4 Connected. | Not started
H25-017 | 3.5 Resonance. | Not started
H25-018 | 4.0 Horizon. | Not started
H25-019 | Use appropriate version names and increasing version codes. | Not started
H25-020 | Do not publish public releases or upload private artifacts without separate authorization. | Not started
H25-021 | The final Horizon APK must preserve the existing signing identity and support a normal in-place update. | Not started

## 26. Visual quality requirements

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H26-001 | I want Nocturne to feel like a premium television operating system experience, not a collection of disconnected Android settings screens. | Not started
H26-002 | Maintain and refine the Lucent identity: | Not started
H26-003 | Elegant glass surfaces. | Not started
H26-004 | Cinematic wallpapers. | Not started
H26-005 | Beautiful application banners. | Not started
H26-006 | Intentional typography. | Not started
H26-007 | Consistent spacing. | Not started
H26-008 | Subtle depth. | Not started
H26-009 | Smooth animations. | Not started
H26-010 | Clear focus indicators. | Not started
H26-011 | Minimal unnecessary clutter. | Not started
H26-012 | Excellent readability. | Not started
H26-013 | Thoughtful empty states. | Not started
H26-014 | Consistent visual language. | Not started
H26-015 | Do not add features merely to increase the feature count. | Not started
H26-016 | Every feature should be discoverable, useful, integrated, and visually polished. | Not started
H26-017 | Make independent design decisions when necessary, but preserve existing customization options and user data. | Not started
H26-018 | Inspect actual TV screenshots throughout development and refine the appearance. | Not started

## 27. Additional improvements

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H27-001 | You are encouraged to discover and implement additional meaningful features beyond this prompt. | Not started
H27-002 | Research the existing launcher, competing launcher concepts, Android TV capabilities, and opportunities for better usability. | Not started
H27-003 | Additional features must: | Not started
H27-004 | Fit the product vision. | Not started
H27-005 | Be technically realistic. | Not started
H27-006 | Respect Android security. | Not started
H27-007 | Avoid paid dependencies. | Not started
H27-008 | Preserve performance. | Not started
H27-009 | Be optional where appropriate. | Not started
H27-010 | Be documented and tested. | Not started
H27-011 | Add every accepted additional feature to the master tracker. | Not started
H27-012 | Do not allow additional ideas to cause the original requirements to be forgotten. | Not started

## 28. Autonomous execution

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H28-001 | Do not merely return a plan. | Not started
H28-002 | Actually inspect, implement, build, install, test, refine, and document the project. | Not started
H28-003 | Continue autonomously through the entire roadmap until Horizon 4.0 is completed as far as technically possible. | Not started
H28-004 | Do not stop after Lucent 3.0 Final. | Not started
H28-005 | Do not stop after a successful build. | Not started
H28-006 | Do not stop after adding UI placeholders. | Not started
H28-007 | Do not ask me to approve every routine engineering decision. | Not started
H28-008 | Only ask for my involvement when: | Not started
H28-009 | Physical interaction is genuinely required. | Not started
H28-010 | A necessary credential or permission is unavailable. | Not started
H28-011 | A destructive or irreversible operation would be required. | Not started
H28-012 | A change to another repository requires authorization. | Not started
H28-013 | A critical blocker cannot be resolved safely. | Not started
H28-014 | When one feature is blocked, document it and continue working on independent features. | Not started
H28-015 | Do not repeatedly attempt a blocked operation without a meaningful change in approach. | Not started
H28-016 | If context or execution limits are approaching, update all progress documents, commit safe completed work, and leave exact continuation instructions. | Not started
H28-017 | Do not silently abandon unfinished requirements. | Not started

## 29. Final completion audit

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H29-001 | Before declaring Horizon 4.0 complete, assign independent subagents to audit the entire project again. | Not started
H29-002 | Perform: | Not started
H29-003 | Full requirements audit against this original prompt. | Not started
H29-004 | Architecture review. | Not started
H29-005 | Security review. | Not started
H29-006 | Performance review. | Not started
H29-007 | UI/UX review. | Not started
H29-008 | Accessibility review. | Not started
H29-009 | Hebrew and English review. | Not started
H29-010 | Regression testing. | Not started
H29-011 | Extension-system review. | Not started
H29-012 | Backup and recovery review. | Not started
H29-013 | Physical TV verification. | Not started
H29-014 | Git and release integrity review. | Not started
H29-015 | Compare the master tracker with the actual implementation. | Not started
H29-016 | Find missing features, incomplete controls, placeholder functionality, unreachable settings, fake data, broken workflows, and unverified claims. | Not started
H29-017 | Fix every practical issue discovered. | Not started
H29-018 | Repeat the review where necessary. | Not started
H29-019 | A requirement may remain incomplete only when there is a genuine technical limitation, missing authorization, unavailable hardware capability, or owner-imposed restriction. | Not started
H29-020 | Clearly document such cases. | Not started

## 30. Final deliverables

All versions · P0 · Coordinator · Depends on applicable milestone evidence

ID | Requirement | Implementation
---|---|---
H30-001 | At the end, provide: | Not started
H30-002 | Complete Nocturne 4.0 Horizon source code. | Not started
H30-003 | Updated GitHub main branch. | Not started
H30-004 | Signed Horizon APK. | Not started
H30-005 | Verified installation on my TV. | Not started
H30-006 | Complete feature inventory. | Not started
H30-007 | Updated architecture documentation. | Not started
H30-008 | Extension developer documentation. | Not started
H30-009 | User guide. | Not started
H30-010 | Full changelog. | Not started
H30-011 | Security review. | Not started
H30-012 | Test results. | Not started
H30-013 | Performance comparison. | Not started
H30-014 | Screenshots of major features. | Not started
H30-015 | Backup and recovery instructions. | Not started
H30-016 | Known limitations. | Not started
H30-017 | List of excluded tests. | Not started
H30-018 | Final master tracker. | Not started
H30-019 | Exact Git commit and installed APK version. | Not started
H30-020 | Provide an honest final report distinguishing implemented, tested, device-verified, blocked, and excluded functionality. | Not started
H30-021 | Never claim that everything is complete unless the evidence supports it. | Not started
H30-022 | Continue actual development through Lucent, Motion, Intelligence, Spaces, Connected, Resonance, and finally Horizon 4.0. | Not started
H30-023 | Remember the most important operational restriction throughout the entire mission: | Not started
H30-024 | **NEVER TURN OFF, REBOOT, OR PUT MY TELEVISION INTO STANDBY.** | Not started

## Evidence and additional issues

ID | Scope and owner | Change | Host | TV | Limit and next action
---|---|---|---|---|---
H1-010 | Coordinator · baseline | a7be726 | Git main matched origin | Device verified | Original APK matched prior record
H7-017/018, H19-019 | Coordinator · timing | e13e676, 916fdb4 | Host tested | Navigation only | Inspect reduced-motion switches
H8-015/016, BUG-01 | Coordinator · shared profile history | 5e163f3 | Host tested | Not started | Original Home retains mixed historical counts. Test separate profiles
H15-017/018, BUG-02 | csr_builder · bilingual Companion and RTL clock | c26ca03, 1889b5f | Host tested | Not started | Physical browser and TV-originated labels
H17-003/004 | Coordinator · filter and group | 916fdb4 | Storage host tested | Not started | Test live source groups and access changes
H18-013/017, BUG-03 | Coordinator · controller identity | a3bbb82 | Host tested | Home artwork visible | Multiple real sources needed
H18-003 | Coordinator · related app inspection | 92a43c5 baseline | Investigating | Investigating | Read both manifests and MobileLyrics sources. Spotv lacks exported lyrics bridge
H24, H25 | Coordinator · RC 2 | 92a43c5 | Host tested | Device verified for update and Home only | See TEST-MATRIX.md. No stable release yet
H9-004–011, H9-024–026, H9-028, H9-036–040 except export | csr_builder and coordinator · local Space storage and presets | 79a5bea | Host tested | Preset list viewed | Test edits and persistence on disposable device
H9-032 | Coordinator · selector | 1711dfb | Implemented | Device verified | Hebrew Control Center, picker, presets and Back only
BUG-04 | Coordinator · private wallpaper overwrite across Spaces | 79a5bea, 1711dfb | Host tested | Not started | Test actual Android image imports
BUG-05 | Coordinator · interrupted copy blocks creation | 79a5bea | Host tested | Not started | Skips occupied slots. Add orphan recovery and AtomicFile sidecar handling
BUG-06 | Coordinator · failed Space recovery | 1711dfb | Implemented | Not started | Inspect safe-mode exit using disposable data
BUG-07 | Coordinator · build 30 startup and extended jank | 1711dfb | Investigating | Device verified sample | Repeat measurements and profile startup. See PERFORMANCE-HISTORY.md
H18-028 | Coordinator · provider contract | SPOTV-CONTRACT.md | Investigating | Blocked | Provider interface absent. No changes to related projects
H24, H25 | Coordinator · RC 3 | 1711dfb | Host tested | Device verified for update and listed views | All stable release gates remain applicable

## Build 31 · Spaces preview

All items here target preview 31 on the signed build 30 baseline. Priority P1 except data safety P0. Device status applies only to the described screens. Original final-release acceptance criteria still apply.

Scope | Owner | Source | Host | TV | Limits and remaining work
---|---|---|---|---|---
H9-027/037 | csr_builder | c553f41 | Host tested | Not started | Reversible archive, no purge. Portable single layout without private assets. Check physical file picker
H10-038/039/044 | Coordinator | c553f41, 7db382e | Storage host tested | Not started | Exercise D-pad cycling and title length
H8-018–038, H9-034 | csr_builder and coordinator | 7482337, 7db382e | Host tested | Editor opened, cancelled | One action per rule on foreground Home. Missing app events, control tiles and launching
H20-004/005/007/008/012–015/017/018/021 | Coordinator | c553f41 | Profile recovery host tested | Not started | Five local checkpoints per Space. No external full archive or images
H21-005–014/019–021/025/026/032 | csr_builder | 7142d7f | Host tested | Examples and installation preview opened | Three declarative adapters. No executable code. No remote catalog. Registry repair open
ADD-01 Smart Dock | Coordinator | 7db382e | Implemented | Not started | Opt-in suggestions fill unpinned positions. Verify on disposable profile
ADD-02 Daily Dashboard | csr_builder | 7142d7f | Host tested | Preview opened | Uses real installed widget sources. Apply only to a new layout
BUG-08 Unknown media state | Coordinator | 7db382e | Host tested | Not started | Missing access no longer satisfies inactive condition
BUG-09 Corrupt checkpoint target | Coordinator | c553f41 | Host tested | Not started | Preserve unreadable primary when restoring validated component

Owner steering after build 30 prioritizes functionality and design. Investigate performance only for significant regressions, instability or perceptible lag. Pending innovation inventory includes Scene Composer, interactive live tiles, command palette, dynamic wallpapers, music visual experience, Companion Studio, Integration Center, Widget Designer, Health Center, advanced focus and gallery. Retain all original roadmap items above.

## Build 32 · Resonance preview

P1 unless marked P0. Depends on build 31. Only specific observations in the TV column are device verified.

Scope | Owner | Change | Host | TV | Limits and next action
---|---|---|---|---|---
H15-037, H10-038 | csr_builder and coordinator | 72cbe67 | Host tested | Not started | Authenticated Space transfers, stack titles and layer editing. Physical phone required
H15-053/054 | csr_builder | f0dd36b | Host tested | Not started | Manual private IPv4 HEAD requests, no discovery. Isolate worker and bound total time
H13-027/028 | csr_builder | d48dcc0 | Compiled | Typography preview opened | Test saved values at large size. No audible test
H17-013/016 | csr_builder | d48dcc0 | Compiled | Palette and D-pad navigation verified | Test pin persistence and English
H18-006/009/010/012/018 | csr_reviewer | d48dcc0 | Compiled | Real source, album, track, progress, controls and seek focus verified | No playback commands sent
ADD-03 Live wallpaper lighting | csr_builder | d48dcc0 | Compiled | Not started | Three optional presets, no video. Inspect pause and low-memory behavior
BUG-10 P0 Different stack validation between TV and phone | Coordinator | 72cbe67 | Host tested | Not started | One predicate for all adapters. Retest roundtrip on phone

## Horizon developer preview 1 · build 33

Scope | Owner | Change | Host | TV | Limits and next action
---|---|---|---|---|---
H20-009/014/015/018 | Coordinator and csr_reviewer | 835a020 | 26 recovery checks | Pending disposable profile | Profile routines restored disabled, no history. Exercise failure during write
H17-010/011 | csr_builder | ec355b9 | Compiled | Pending opt-in | Home only. Verify both clock positions, hidden details and ACL changes
H21-027/029/031 | csr_builder and coordinator | ec355b9 | 83 extension checks | Six samples listed and controls preview inspected | Test Apply and update in isolated profile
H15-053/054 | Coordinator | ec355b9 | Endpoint checks passed | Pending controlled endpoint | Dedicated executor and deadline, no credentials
H21-018/052 | Coordinator | 9165664 | SDK tests passed | Host tool | Six templates, typed validation and upgrade checks. More adapters and publisher workflow remain

## Horizon developer preview 2 · build 34

Scope | Owner | Change | Host | TV | Limits and next action
---|---|---|---|---|---
H17-014/015/017 | Coordinator | 334b76a | 6 new matching checks | Hebrew results for widget and setting, opened exact setting, Back | Exercise a saved routine and widget draft on a disposable profile
H25-019/021 | Coordinator | 334b76a | Certificate unchanged | 33 → 34 installed and hash verified | All versions 31–34 remain evaluation builds. Stable release gates open

## Build 35 · 79819c4

Source review corrected stale implementation labels. Implemented indicates code exists. Only explicit device evidence establishes verification. Cross-language, failure paths and complete feature scope remain separate gates.

Scope | Change | Host | TV | Limits
---|---|---|---|---
H8-018/027/038 | 79819c4 | 103 routine checks | Manual one-step dispatch on isolated data | Scenes 1–4 actions, preflight, priority, partial history, return from launcher-started app. Foreground Home only. Test actual app return and partial execution
H9, H11-009, H12-020/021 | af5fddd | 174 Space checks | Creation, rename, switching, archive, restore, title and stack persistence | Legacy banners read through until overridden. Device image import pending
H20-009/015/018/019 | 79819c4 | 67 recovery checks | Manual checkpoint, appearance and disabled rule restoration | No disk failure injection. Asset archive and profile export open
H21-017/018/023/050 | b399daa | 112 extension checks | Twilight install, activation, application, upgrade, rollback, disable and remove | Local included update only. Test visual management and recovery
H18 timing contract | 5a685f8 | 28 checks | No compatible provider | Authorized session metadata, real line/word/character timing only. Spotv producer unavailable
H24 isolated workflows | 79819c4 | Build and signer verified | English and Hebrew test package, 29 checks each | Lab D-pad inconclusive. No production profile writes from lab

## Build 36 · 2f85037

H9 visual previews, H10-034/035/043, H15-028/036, H19 accessibility · coordinator after agent allowance limits

Read-only Space gallery, per-widget color and opacity, Companion lighting, text, contrast and capsule settings. Gallery represents saved layouts and base wallpaper. Scheduled and animated states are excluded.

701 Java checks, integration fixtures and 14 Node tests passed. Lab instrumentation verified 31 checks per language including two-step execution via test callback and restored scene definitions. English and Hebrew gallery focus changed without selection. Adjusted panel opacity and RTL spacing after screenshots, then aligned the heading. Companion physical browser pending. Installed over 35, signer, pulled APK hash, Home resolution, fallback and first-install timestamp verified.

## Build 37 · e64c645

H20-011/015/018, H10-035/043 · coordinator with independent review

Space-specific backups for imported photos and custom banners. Recovery checks dimensions and integrity, isolates two undo generations, and keeps the current wallpaper selection. Older Companion drafts preserve widget colors.

719 Java checks, integration fixtures and 14 Node tests passed from staged snapshot. Device Lab saved a JPEG, replaced it, restored and undid the restore, verifying the exact bytes. In-place installation over 36, signer and pulled APK hash verified. Interrupted image sidecars currently block replacement to preserve them. No full profile archive yet.

## Build 38 · 0230951

H11-002, H14 · folder and Ambient specialists with coordinator

One level of nested launcher folders and opt-in local wallpaper slideshow. Parent deletion leaves child folders at top level. Only active Spaces of the same profile can contribute photos.

742 Java checks including 23 folder hierarchy assertions, integrations and 14 Node tests passed. English and Hebrew lab folders inspected, Hebrew slideshow changed photos at 15 seconds. Adjusted clipping and animated Back. Signed APK installed over 37, matching certificate and pulled digest, Home and fallback verified. Folder depth is intentionally limited. Verify ongoing focus across folder and editor transitions.

## Build 39 · 5496fba

H8-035–038, H15-052, H21-011–013/017/033/049–050. The routine adapter currently covers wallpaper and Ambient steps only.

Routine windows now have schedule previews. Manual app opens require confirmation and a focused Home. Shortcut actions keep the other pins and stop at capacity. The Evening Scene extension opens a disabled draft. Optional Home Assistant reads one sensor on demand.

826 Java checks, integration fixtures, 14 Node tests and offline SDK checks passed. Production APK matched the original signing certificate and the installed bytes, retained the original installation time and resolved as Home. The isolated lab initially raced app discovery. After waiting for a visible app, English and Hebrew trials passed template activation, review, D-pad save, disabled persistence, shortcut prioritization and removal. Hebrew sensor menu inspected. Actual confirmed external launch, live TLS sensor access and real phone testing remain open.

## Build 40 · 86a9cb4

H19-003–009/013, H20-003/006/010/013–019/025–026. Follow BACKUP-RECOVERY.md for contents and exclusions. Earlier per-Space and image evidence is in Builds 35–38.

Recovery Center saves up to three profile configurations, including archived Spaces, supported preferences, layouts, widgets, folders, themes and disabled routines. Import validates a bounded checksum envelope and stages data in a new unused slot. Images, accounts, private notes and extensions remain separate.

948 Java checks, integration fixtures, offline SDK and 14 Node tests passed on the staged tree. Original signer, installed APK hash, version, first install time and Home resolution verified. English local copy list and Hebrew restore exercised in an earlier isolated lab build. The lab created a new profile, verified its language, disabled rules, Space and widget title, and checked the original selection and data. A repeat lab operation was declined by automatic review. After independent review, host tests covered filter retention, skipped orphan slots, failed commits, clock rollback, changed copies and wrong-type component fallback. External document picker, timeout behavior and post-review restore on TV remain unverified.

## Build 41 · f579429

H10-011/019/022/024/027–031/036–042, H21-030/034–035. Aliases are local, and integration shortcuts have no direct service or account control.

Thirty bilingual widget types, search by title and category, nine new actions or readouts, configurable local refresh intervals, and ten SDK examples. Enabled search aliases map to built-in launcher actions. Integration packages open a review menu. Optional network and playback conditions keep imported routines disabled.

1,206 Java checks, integration fixtures, 14 Node tests and offline SDK passed on the staged source. Inspected the Hebrew gallery and nine-tile layout, English filtered results and the Space picker opened via a focused widget D-pad event in the isolated lab. Preview settings and layout selection unchanged. Confirmed APK identity, installed bytes, first install time and default Home. Manual server results, integration packages, Companion interval round trips and all widget sizes still need broader physical verification.

## Build 42 · 0a3b292

H15-034, H16-003–007/017–018/021. No changes to the owner’s artwork or active layout.

Companion can replace one visible app banner after preview and confirmation. The TV checks the current Space and artwork revision, re-encodes the image and atomically replaces the selected banner. Control Center offers ordered launcher and system tiles, three styles and a compatibility path for legacy tile lists.

1,258 Java checks, 19 Node tests, integrations and offline SDK passed. APK signature matched the existing app. The isolated TV lab verified real JPEG decoding, replacement, rejection of stale or invalid inputs and reload without changing foreground focus. Production installation deferred during active playback on Build 41. Physical Companion and Control Center review pending.

## Build 43 · c960a11

H15-027/039/045–047, H16-003–007, H18-013/017/023–041. Timed lyrics support is conditional on the provider in SPOTV-CONTRACT.md.

The Companion manages disabled routine drafts and can ask the TV to open visible apps. TV confirmation is required. Players identify inactive, stopped and failed sessions and suppress stale progress.

1,332 Java checks, 29 Node tests, integration and SDK fixtures passed. Both APKs verified. The original signer and installed SHA-256 matched after an in-place 41 to 43 update. First install time, Home and Projectivy were retained. On the Hebrew Home screen, Android reported NONE and the widget changed to לא פעיל without the old progress bar. Build 42 Control Center in Hebrew and tile picker in English also passed on the TV lab. The csr_builder and csr_reviewer covered routine drafts and app launch behavior. Physical pairing, live launch approval, real transport and a timed Spotv source remain unverified.

## Build 44 · 57dbe33

H16-019–020, H19-010–015 and H19-020–025. Removal is reversible and retains the slot. This is launcher privacy only. Guest mode does not restrict Android accounts or apps.

Profiles now support a private Home, a separate guest app grid, optional local PINs, and reversible removal from the picker. Privacy and Guest are optional Control Center tiles. Files and reserved slots survive removal.

1,486 Java checks and 29 Node tests passed, along with integration, SDK, both signed builds and whitespace checks. The isolated TV lab passed temporary PIN creation, wrong and right PIN checks, phone exclusion and removal. Direct Activity dispatch failed to move focus. Sending a real arrow through the focused test window passed in the Hebrew guest grid and English private view, with profile and layout unchanged. The csr_builder and csr_reviewer covered the verifier and lifecycle. The in-place update retained Home, original install time and Projectivy. The installed binary matched the signed build. Full numeric keypad navigation remains unverified. No PIN was created on the owner profile.

## Build 45 · 7012dce

H8-009, H11-003/007/011–012/014–015/019–020. Folder pins within the library are independent of the saved dock order.

Add smart folders with preview, manual-first membership, reversible sorting, recent installations, library pins and folder appearance choices. Local profile backups include the new settings.

1,555 Java checks, 29 Node tests, integration and SDK fixtures, signed production and lab builds passed. The csr_builder covered smart membership and 65 new fixtures. Hebrew smart-folder options and English library sorting opened on the TV lab with settings and saved layout unchanged. Production 44 stays on the TV until the next combined update. Rule application and sorting are host tested.

## Build 46 · 090c162

H15-024, H17-002–022. A separate csr_explorer code audit mapped H12–14 to current renderer, Studio, LucentThemes, TypographyStudio, LucentSounds and AmbientSlideshow. Partial collection, video, custom color and Ambient work remains explicit.

Unified local search with the command catalog, added recent search controls, labeled app switching, remote arrow routing, notification management and optional source-only history.

1,722 Java checks, 29 Node tests, integration, SDK and both builds passed. The csr_builder tested the journal. The lab verified Remote Right from Home to Search, a Hebrew query returning Spaces, the permission-off Notification Center in English, and the Hebrew switcher with labels. The final alignment and permission copy adjustment was host built after the screenshots. In-place 44 to 46 verified installed bytes, signature, retained install time, default Home and Projectivy. Physical phone pairing, notification history with live traffic and actual snooze/dismissal have not been exercised. No owner notifications were changed.

## Build 47 · f71c6ee

H12-022/024–033. No audio playback or TV system settings were changed.

Native video wallpaper accepts bounded silent H.264 clips. Optional album art follows compatible active playback. Both layers keep a static fallback.

1,769 Java checks, 29 Node tests, integration and offline SDK fixtures and both signed APKs passed. The csr_builder supplied the lifecycle view and limit tests. The isolated English TV lab validated, imported and played a generated silent four-second gradient. It verified reduced-motion fallback, first frame, hide, resume and a simulated low-memory callback, then removed its test clip. The clip was absent from the production APK. The Android document picker and live album mode require separate verification. Production remains at 46 pending the next combined update.

## Build 48 · 4c4fe66

H12-002–006/018–019, H14 album source. Independent H8 and H10 review identified explicit profile conditions, widget visibility actions, per-feature suggestion controls and recommendation gaps. App events currently cover launcher-originated launches and returns. Weather temperature is available. Numeric system temperature is not established.

Added private Space albums, favorite photos and supplied wallpapers, reversible archiving, image selection and JPEG export. Home supports 15-minute, hourly and daily collection rotation, adjustable night hours and album-based Ambient slideshows.

2020 Java assertions including 209 library and 42 rotation checks, 29 Node tests, integration and offline SDK tests passed. Signed production and lab APKs verified. Isolated TV profiles created an album from two built-in test photos, saved a favorite, displayed the gallery in English and Hebrew, navigated by D-pad and previewed a photo on Hebrew Home with unchanged saved layout and settings. Installed production 46 to 48 in place, matched the certificate and installed APK hash, retained first-install time, default Home, visible layout and Projectivy. Android document picker round trips and timed transitions on a live clock remain unverified.

## Build 49 · 2171d1c

H13-007–013/016/023. H21-017 corrected after independent review. TV extension rollback was verified separately from the host-only registry repair checks.

Added live color, glass and focus editing on Home, wallpaper and active-album accents, portable palette choices, phone controls, theme document export and daily theme overlays. Archive and Space exports now omit the private gallery selection.

2,291 Java assertions including 197 palette and 74 theme cases, 29 Node tests, integration and offline SDK tests passed. Both signed APKs verified. TV lab passed the English editor, Hebrew swatch selection and cancel, plus Hebrew Home with wallpaper-derived color, glass tint, foreground and focus contrast checks. Persistent settings and layout were unchanged. Production remains on 48 pending a grouped update. Live playback, clock crossing, physical phone and document picker round trips remain open.

## Build 50 · d1ce87f

H21-007/011–023/040–044/046/049–051. Catalog files are offline and require individual approval. Category filtering, pinning and nicknames have host or implementation evidence only.

Added explicit per-entry extension repair with bounded preservation, shared Android and SDK UTF-8 validation, searchable offline catalogs, local extension settings, included update checks and fresh validation of deferred actions.

2,385 Java checks including 305 extension and 43 document checks, 29 Node tests, integration and offline SDK checks passed. Production and lab signatures verified. Isolated Hebrew TV dialogs installed Twilight disabled, enabled it, applied its version 2 update, rolled it back, disabled it and removed it. English repair dialog retained a valid enabled row and archived the exact damaged list. Both trials kept the original lab layout and settings. Android file selection, long-list margins and physical-phone tests remain to verify. Production remains on 48.

## Build 51 · 3704bad

H21-028/039/045/052. Independent connected-feature audit marks address migration, cross-address reapproval, offline installation and remote backup coverage as remaining work.

Added native icon and banner design packages, an eleventh bundled sample, theme colors, an optional bounded screenshot format and SDK screenshot conversion. Limited long dialog heights to keep the list inside the TV picture.

2,431 Java checks including 310 extension and 41 visual pack assertions, 29 Node tests, integration fixtures and offline SDK commands passed. SDK emitted a validated 13,029-byte example with a preview. Original signatures verified. Hebrew TV lab displayed the artwork review and installed the disabled sample, showed all 11 catalog entries and passed the Twilight lifecycle again. English Home preview rendered app banners without changing stored settings or the layout. Production upgraded from 48 to 51. Pulled bytes matched the signed APK, and first-install time, default Home, Projectivy and the visible owner layout were preserved. Author screenshot display with a picked document remains unverified.

## Build 52 · 3ca3eb9

H14-001, H14-007, H14-009, H14-011, H14-013, H14-015–019. Power behavior is excluded from testing.

Ambient Studio adds a time window, a personal dashboard with one, two or four configurable cards, a rotating landscape gallery and a privacy-aware music scene. Reduced motion and resource pressure disable slideshow fades. The extension validator requires build 52 for new styles.

The staged tree passed 2,594 JVM assertions including 163 Ambient checks, integration, offline SDK, 29 Node tests and both signed builds. On TV, the test package passed Hebrew four-card grid, English column, Hebrew hidden playback, English Studio and Hebrew gallery tests. Gallery artwork changed after the 15-second interval. The remote exited each scene and saved layout and settings matched their original values. Reviewed five screenshots. The overnight transition, live playback art, memory pressure and long-duration shifting remain unobserved on hardware. Production remained on build 51.

## Build 53 · d8977ff

H12 gallery and H20-011, H20-014, H20-015, H20-017, H20-018, H20-021, H20-025 and H20-026. Gallery copies are optional and separate from portable profile settings.

Recovery Center can now save, inspect and restore a Space gallery. Three private slots are shared within a profile. The optional portable ZIP has strict metadata, file, image and size checks. Restore targets empty galleries. Unfinished transfers are cleaned up on cold start and a recovery record covers interrupted publication.

The staged tree passed 2,698 JVM assertions including 104 archive checks, integration, offline SDK, 29 Node tests and both signed builds. English and Hebrew TV trials saved a gallery, canceled review, confirmed restore into a separate empty Space, decoded the JPEG, compared album and favorites, checked that existing data blocks another restore and verified preview cleanup. A reviewer identified a partial-copy failure window. The revised flow publishes the checked images in one directory and tests simulated interruption, failed index publication, retry and later edits. Repeated both TV trials after that change. No process interruption was performed on the TV. External document provider behavior and extreme storage pressure remain unverified. Production stayed on build 51.

## Build 54 · d2fcca3

H9-001, H9-016, H9-026, H9-033, H9-037, H11-004, H11-014, H11-019 and H11-020. Companion editing evidence includes browser simulations for layout and Space operations, with more controls still under review.

Space duplication and import track unpublished writes, roll back recoverable failures and preserve occupied destinations. Portable exports resolve source favorites and the visible default app list without including usage-based suggestions. A saved folder link takes precedence over automatic ownership. Folder icons support initials, symbols and visible applications independently of cover art.

2,822 JVM assertions including 297 Space, 94 folder rule and 89 profile archive checks, integration, offline SDK, 29 Node tests and signed APKs passed. Trial failures covered gallery, banner, layout, theme, UI and index writes plus slot reuse. The TV lab verified English and Hebrew badge rendering, saved icon metadata, visible app fallback, favorite selection, hidden rows and the separate gallery restore flow. Inspected both directions. A legacy export without explicit dock IDs cannot supply the old favorites. A failed index rollback conservatively retains unpublished files. Phone hardware remains unverified. Build 51 remained installed in production.

## Build 55 · eb2c278

H12-007, H19-022, H19-025, H24 and H25. No power or network interruption tests.

Gallery photos can be cropped to TV, square or portrait with a D-pad, a movable frame and a side-by-side preview. Saving writes a new JPEG into the same album. The selected favorite and the original are preserved.

The staged tree passed 9,368 JVM assertions, including 6,546 crop geometry checks, integration, offline SDK, 29 Node tests and both signed builds. TV lab checked both languages, cancel, directional aspect selection, zoom, moving, Back, reaching Save by remote, distinct ID, album retention, exact original bytes and saved dimensions. Both screenshots reviewed. Production updated in place from 51 to 55. The original install timestamp, default Nocturne Home, fallback launcher package and signing certificate were retained. Android briefly exposed the pre-existing Settings activity under Home. Resolved Home again, pulled the installed APK and verified identical SHA-256. Home retained the same Hebrew layout, wallpaper and dock. The light navigation surface still needs more text contrast.

## Build 56 · b8d8a70

H20-014, H20-015, H20-019, H20-021–024. Reviewed settings changes and stored layouts separately.

Recovery Center can reset one of nine settings groups or repair unavailable app links in a selected component. Confirmed changes checkpoint the old data first. Saved layouts and themes check storage commits, preserve readable fallbacks, and reject stale or failed changes.

The staged production and test APKs passed signature checks, 9,514 JVM assertions including 68 layout and theme checks and 78 repair checks, integration, offline SDK and 29 Node tests. The TV lab canceled and confirmed English glass settings reset and Hebrew app-link repair, verified history and privacy preservation and restored the original checkpoint. Both dialogs kept Cancel focused first. Missing app fixtures used private test identifiers. No apps were removed. Production stayed on 55.

## Build 57 · a9ac53e

APP-57 and MEDIA-57 · P0 · 4.0 · coordinator, csr_builder, csr_tester, csr_reviewer · Device verified on the installed launcher. H7-003/004/014/018 cover the grid, H7-021/022 cover contrast calculations, H10-017 covers the latest movie card. H24-012/024 still require coverage across the rest of the product.

Press Down from the Home dock to lift the pinned apps into a full-screen grid. Browse real artwork, reach Search, Folders and Sort above the tray, or hold Select to rearrange apps. Back returns to the original tile. The Latest movies widget now rotates through distinct Jellyfin titles and artwork every nine seconds. Focusing it holds the current selection. Glass contrast adjusts to the wallpaper behind navigation and the clock.

The staged source passed 9,586 JVM checks, integrations, the offline SDK, 29 Node tests and both signed builds. Two additional offline Robolectric widget tests exercised image replacement, wrap, click binding and visibility. The isolated TV lab exercised English and Hebrew grid navigation, short rows, five and six columns, folders and Search, real tile displacement, OK and Back, reduced motion, bottom navigation, a top dock and an interrupted move. The movie trial skipped a duplicate and paused on focus. Earlier trials caught a layout invalidation issue. Independent review identified order overflow, refresh interruption and bottom navigation reachability. Regression checks passed after the fixes. The production installation matched the signed APK. The previous Android Settings task surfaced during replacement, so Home was re-opened without touching settings. The first-install time, default Home and Projectivy were retained. The owner TV showed four distinct Jellyfin titles with corresponding artwork, Down entered the grid and Back restored the original tile. Other wallpaper types and every possible TV font scale were not sampled.
