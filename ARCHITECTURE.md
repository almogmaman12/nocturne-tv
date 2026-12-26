# Nocturne implementation map

Android API 28–34 Java launcher built with Build.ps1. The manifest exposes Home, a permission-protected notification listener and an unexported update provider. No backend is required for Home. MainActivity had 6,589 lines at a7be726. It owns rendering, navigation, dialogs, launcher lifecycle, media controls and phone command dispatch. Further extraction is needed.

- Profile validates settings, LocalProfiles resolves local identity. HomeGrid and WidgetBoard handle cell geometry and rendering. HomeLayouts and LucentThemes keep bounded libraries with previous-readable fallback.
- LucentMotion scales existing durations around 150 ms. MainActivity checks system animator availability, reduced motion, safe mode and local performance settings. LucentRail retains its focus highlight. FocusBackdrop uses the same motion preference.
- LocalSuggestions retains bounded counts outside exports. Search and Frequent apps share the opt-in gate. MediaSessions subscribes only while observed. PlaybackMath compares stable session tokens and bounds time estimates.
- PhoneLink serves the embedded companion.html. PhoneDraft validates proposed changes. Treat browser control labels and protocol values separately. Only explicit TV approval grants initial access.
- Jellyfin, weather and calendar remain optional. IntegrationSupport manages protected secrets. See INTEGRATIONS.md and SECURITY-REVIEW.md.

## Build 30 · Spaces

LocalSpaces reads a schema 1 index per LocalProfiles identity. ID 0 is always the original unmodified suffix. Other IDs are stable across rename and reorder. At most seven custom entries are selectable. Copies use an unoccupied slot, write photo files and preferences first, then commit the index. Corrupt indexes fall back to Home. Unreferenced slot data is retained. Never clear or reuse it without validated recovery.

Settings, layout and theme libraries, local backup, safe mode and private wallpaper paths follow the Space. Recommendations and phone trust are profile-wide. App artwork is shared. Folder cover tokens are checked against readable profiles, Spaces and backups before file removal. SpacePreset creates a new layout library only in the new Space. MainActivity grew to 6,780 lines. Extract the selector and dialog routing before expanding the editor.

## Horizon preview through build 34

LocalSpaces isolates layout and theme libraries. SpaceTransfer validates portable JSON. RoutineEngine and ExtensionRegistry use profile storage. RecoveryStore keeps five Space checkpoints with per-component validation, including profile-wide routine definitions. CommandPalette indexes labels locally via CommandSearch and shares the existing setting routes. MusicStage and LucentIsland bind to media only while visible. ServerHealth uses a dedicated worker. The offline SDK compiles ExtensionRegistry from the same sources as Android.

## Storage and execution boundaries since Build 34

RoutineEngine owns the rule schema, conflict ordering, schedule windows and history. RoutineEditor presents choices from the current host. It defers explicitly confirmed app opens until Home regains focus. ExtensionRegistry converts a bounded template into a disabled manual draft. HomeAssistantEndpoint validates the sensor origin, entity and response before display.

ProfileArchive reads the active profile and all Space indices, canonicalizes portable settings and stages imports into a fresh profile. ProfileBackups rotates three local files. ProfileBackupCenter owns the preview and document flows. RecoveryStore retains independent Space checkpoints. ArtworkRecovery keeps custom image bytes outside JSON and checks image size, integrity and decoding before replacement.
