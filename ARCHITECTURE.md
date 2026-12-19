# Nocturne implementation map

Android API 28–34 Java launcher built with Build.ps1. The manifest exposes Home, a permission-protected notification listener and an unexported update provider. No backend is required for Home. MainActivity had 6,589 lines at a7be726. It owns rendering, navigation, dialogs, launcher lifecycle, media controls and phone command dispatch. Further extraction is needed.

- Profile validates settings, LocalProfiles resolves local identity. HomeGrid and WidgetBoard handle cell geometry and rendering. HomeLayouts and LucentThemes keep bounded libraries with previous-readable fallback.
- LucentMotion scales existing durations around 150 ms. MainActivity checks system animator availability, reduced motion, safe mode and local performance settings. LucentRail retains its focus highlight. FocusBackdrop uses the same motion preference.
- LocalSuggestions retains bounded counts outside exports. Search and Frequent apps share the opt-in gate. MediaSessions subscribes only while observed. PlaybackMath compares stable session tokens and bounds time estimates.
- PhoneLink serves the embedded companion.html. PhoneDraft validates proposed changes. Treat browser control labels and protocol values separately. Only explicit TV approval grants initial access.
- Jellyfin, weather and calendar remain optional. IntegrationSupport manages protected secrets. See INTEGRATIONS.md and SECURITY-REVIEW.md.
