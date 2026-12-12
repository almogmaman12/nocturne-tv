# Project Zenith

Three interactive browser designs were built and tested before the native changes. Their local 1920×1080 captures and keyboard prototypes are in `concepts/zenith`. Meridian uses a vertical app rail and a large editorial title. Vector uses a low horizontal dock beneath a diagonal field. Facet uses a two-column app gallery and a separate reading area. Arrow navigation, app selection, menus, Back, controls and ambient mode were tested in all three. Prototype launch and settings actions are simulations.

Meridian was selected for the straight up/down focus path and the room it gives long app names and RTL. Apple TV's ready access to app favorites and controls was the commercial usability reference. Zenith uses its own vertical interaction and asymmetrical composition. [Apple TV navigation](https://support.apple.com/en-euro/guide/tv/atvbe55a4b4e/tvos) · [Apple TV Control Centre](https://support.apple.com/en-gb/guide/tv/atvb0a416871/tvos)

The native stage uses thin contours drawn from cached paths. Focus updates a single lighting shader and a bounded title and card movement. It uses the application's available banner or icon, handles long names, and needs no account or background artwork request. Home opens on the rail. The prior Eclipse and media layouts remain selectable. The 2.2 update was signed with the existing identity and installed in place while retaining the app package and data.

The first TV pass showed reversed counter digits in RTL and navigation pills that broke the composition. The second flattened the navigation, fixed the counter direction, and used matching controls. The final pass brought app options to the rail edge in the same palette. The ambient clock uses the same contour system. TV screenshots and recordings remain local.

## Device measurements

The Zenith run used 32 paced Down/Up pairs for its vertical rail. Eclipse used Left/Right pairs for its horizontal dock. The workload is structurally similar but the input direction and focus targets differ, so the figures are a comparison of how each layout behaves under repeated navigation.

| Build | Cold start median | Frame time p95 | Janky frames | PSS before → after |
| --- | --- | --- | --- | --- |
| Eclipse | 419 ms | 24 ms | 34 / 395 | 75,011 → 82,332 KiB |
| Zenith before lighting cache | 413 ms | 26 ms | 36 / 385 | 80,798 → 92,880 KiB |
| Zenith final | 535 ms | 23 ms | 43 / 388 | 71,787 → 82,839 KiB |

Final cold starts were 525, 535 and 640 ms. The median exceeded the Eclipse comparison, and jank increased even though p95 improved. This is a short capture, so the changes between runs are descriptive. Final video and screenshots were captured outside the benchmark. Installed version is 2.2.0, version code 13. Host integration fixtures and signing verification passed.

The final remote check launched Partner TV and returned to Nocturne through Home. The local 8.75-second recording shows the focus-driven title and lighting changes, the rail-side context menu, and focus returning when the menu closes. The final APK SHA-256 is `68e0f80d1974208891e3bd361a5354bfb2ec73d1fd7daffdeea728757141abf9`.
