# Horizon extension developer guide

Extensions are local JSON packages for Android TV. The first manifest schema supports themes, Ambient presets, built-in widget arrangements, Space presets, wallpaper collections, Control Center presets, routine templates, launcher search providers, integration shortcuts and native icon and banner packs. The manager lists installed packages by category and provides local search, details, installation, updates, activation and removal. Included examples are available offline.

## Try a sample

Open Settings → System → Horizon extensions. Browse included examples or choose Import or update from file. The examples directory contains the same manifests. Confirm installation and enable the package from its details. Use Apply for settings and templates, search the launcher for an enabled provider's phrases, or choose Review shortcuts for an integration collection. Disabling or removing a package takes it out of use. You can manage already applied settings, layouts and routines from the launcher.

## Manifest version 1

| Field | Accepted value |
|---|---|
| schema | Integer 1 |
| minLauncherBuild | Integer 1 through the SDK’s ADAPTER_BUILD value. Space, wallpaper and Control Center packages require 33. Photo slideshows require 38. Routine templates require 39. Search providers, integration shortcuts and routine conditions require 41. |
| id | Stable lowercase dotted identifier with two to six components, each beginning with a letter |
| version | Increasing integer 1–1,000,000 |
| name / nameHe | English and Hebrew labels, up to 48 UTF-16 code units each |
| description / descriptionHe | English and Hebrew descriptions, up to 220 UTF-16 code units each |
| type | theme, ambient, widgets, space, wallpapers, controls, routine, search, integrations or artwork |
| capability | One matching built-in capability from the next table |
| payload | Object restricted to the supported adapter fields |

Package limit is 16 KiB of UTF-8 JSON. A profile can hold 16 packages. Local file import requires review and confirmation. A replacement must keep both ID and type and increase the version. Installed activation status carries over to updates. Installing and updating never applies a payload automatically.

| Type | Capability | Payload |
|---|---|---|
| theme | appearance.apply | At least one supported theme field |
| artwork | artwork.apply | Tile format, native motif, mark, gradient colors and optional symbol overrides. Requires build 51. |
| ambient | ambient.apply | style from landscape, black, glass, playing, weather, calendar, analog or photos. Build 52 also supports gallery, dashboard and music with a declared minimum of 52 or higher |
| widgets | widgets.layout | modules array and cells object mapping each widget to its grid position |
| space | space.create | preset with one supported template ID |
| wallpapers | wallpaper.choose | wallpapers array of built-in IDs and optional light setting |
| controls | controls.layout | tiles array and optional wide subset |
| routine | routine.create | One or two ordered steps selecting a built-in wallpaper or Ambient style, and optional conditions |
| search | search.aliases | One to twelve localized aliases for supported launcher screens |
| integrations | integrations.review | One to four distinct, built-in integration shortcuts |

Routine templates open the routine editor with a fresh disabled manual draft. The person using the TV reviews and saves the draft in the editor. It can be enabled separately after saving. The payload is a steps array with action and value fields on each step. Use each action at most once.

- wallpaper accepts aurora, tideline, obsidian, porcelain, dusk and solid.
- ambient accepts the styles in the table above.

On build 41 and later, a template may include a conditions object with one or both fields. Omitting a field leaves the corresponding condition unrestricted. When a condition is present, the routine engine requires a known matching status before running the saved routine.

| Condition | Accepted values |
|---|---|
| network | available, unavailable |
| playback | playing, idle |

The manifest accepts no app IDs, schedules, triggers or external targets for routine templates. Removing the extension leaves any saved routines available in the routine editor. Try examples/evening-scene.horizon.json to see both steps.

Try examples/quiet-night.horizon.json to review a disabled manual routine draft with both conditions.

## Launcher search providers

Put the entries in the aliases array. Each entry has phrase, phraseHe and destination. Both phrases are plain text up to 48 UTF-16 code units. They must begin with a letter or number and can include spaces, hyphens, combining marks and apostrophes. Search matches terms against either language with case and diacritics folded. A normalized phrase may appear on only one entry in a package. Enabling a provider makes its aliases available in the active profile. Selecting a result opens the named launcher screen.

| Destination | Launcher screen |
|---|---|
| spaces | Spaces |
| routines | Routine list |
| gallery | Space gallery |
| editor | Home editor |
| server-status | Local server status |
| home-assistant | Home Assistant menu |
| recovery | Recovery Center |
| music | Music Stage |

Try examples/launcher-search.horizon.json and search for “Switch rooms” or “החלפת חדרים” to find Spaces. A package only supplies search text and predefined screen IDs. The launcher determines availability and navigation for each screen.

## Integration shortcuts

The operations array lists the shortcuts in review order. Use server-status, home-assistant, music or jellyfin-connection. A shortcut opens a built-in review or settings flow from which the user can choose how to proceed. Opening the collection only shows the review list. Integration endpoints, credentials, app launches and automatic requests are outside the package format. See examples/integration-shortcuts.horizon.json.

## Appearance and layout packages

Theme fields and supported values

- theme — ice, mint, violet, amber
- lucentAppearance — auto, dark, light
- lucentReflection — normal, soft
- glassOpacity — standard, clear, airy
- lucentCorners — round, soft, crisp
- lucentType — system, compact, serif
- lucentShadow — none, soft
- wallpaper — aurora, stillwater, tideline, obsidian, porcelain, dusk, solid

A widget package places up to 12 different built-in widgets. Each cell is encoded as the string x,y,width,height. Columns are logical start-to-end positions in a 20-column grid and mirror automatically in Hebrew. Widths are 4, 6 or 8 and heights are 2, 3 or 4. Keep every cell within 24 rows and avoid overlaps. The shortcut widget needs a device-specific app and is excluded. Availability still follows the launcher. Calendar and media widgets rely on existing Android access and media data. Jellyfin widgets require an optional Jellyfin connection.

A Space preset opens the creation flow for a separate named Space. The supported preset IDs are PERSONAL, CINEMA, MUSIC, GAMING, MINIMAL, SMART, WORK and NIGHT.

A wallpaper collection contains one or more distinct built-in wallpaper IDs from the theme allowlist. On Apply, choose an image for the current Space. The optional light value is off, drift, dawn or moonlight. It defaults to off. Motion and performance preferences still apply to lighting.

A Control Center preset replaces the current Space’s tile arrangement on Apply. The tiles array is in display order. Allowed IDs are wifi, bluetooth, display, audio, network, installed and ambient. The optional wide array can contain any subset of the listed tiles. Unsupported tiles on the current TV are skipped. Packages cannot invoke the tiles or include system-wide Settings, dream, or power actions.

The format cannot declare code, URLs, external assets, credentials or Android permissions. The client handles declared capabilities only after confirmation. Compatibility, version, type, size, placement and allowed values are checked on ingest and storage load. Coverage includes tests/ExtensionFixtures.java. Remote catalogs, arbitrary custom widgets, formal publisher identity and additional adapter types remain outside schema 1.

## Offline developer toolkit

Run from a source checkout in PowerShell with Android SDK platform 34, Android Studio JBR and a host org.json JAR. The script looks for adb on PATH to locate the SDK and uses the local Gradle cache for org.json. Override with -Sdk, -Java and -JsonJar. No TV connection or download is needed.

~~~powershell
./sdk/Horizon.ps1 -Arguments @('new','examples/twilight.horizon.json','studio.night','night.horizon.json')
./sdk/Horizon.ps1 -Arguments @('check','night.horizon.json')
./sdk/Horizon.ps1 -Arguments (@('check') + (Get-ChildItem examples/*.json).FullName)
./sdk/Horizon.ps1 -Arguments @('upgrade','night.horizon.json','night-v2.horizon.json')
~~~

Choose a template for your adapter. The new command creates version 1 and refuses to overwrite a file. Replace both localized names and descriptions and edit the payload before import. The batch checker rejects repeated IDs. For an update, save a second file with a higher integer version. The upgrade command checks both files and compares their types, IDs and versions. The SDK and TV use the same bounded UTF-8 reader, strict JSON grammar and adapter validator. Check on Android too, as tile availability and dialog layouts depend on the device. Use a disposable profile for installation, enable, apply, update, disable and removal. Run tests/Test-HorizonSdk.ps1 for positive and negative tests.

## Updates, rollback and diagnostics

Install Twilight from the included examples. Open Twilight from the installed list, choose Manage and review its included version 2 update. The portable equivalent lives in examples/updates/twilight-v2.horizon.json. Enabling the package controls whether Apply is available. Installation, updates and rollback never apply settings.

After an update, Manage offers one previous version of that package. Rolling back restores its earlier payload and keeps its current enabled or disabled state. To change Home, review and Apply the restored package. Removing a package also removes its rollback option.

Diagnostics shows enabled counts, updates and rollback coverage. If the list is damaged, open **Review repair**. Check the retained package count, omitted entries and damaged rollback versions before approving. The repair keeps readable packages in their current state. When no valid current entries survive and a previous list is available, its entries return disabled. The original is preserved privately before any replacement. At most four distinct originals are retained. If no slot is free or a value exceeds the archive limit, Nocturne leaves it untouched. A changed list must be reviewed again.

## Local catalogs

A catalog is one UTF-8 JSON document with exactly two fields, integer `catalog` set to 1 and an array named `packages`. Include one to sixteen distinct manifests within a combined 16 KiB. The SDK refuses duplicate IDs, malformed UTF-8, duplicate JSON keys and overwrite of an existing output. In PowerShell run the following commands from the project root.

~~~powershell
./sdk/Horizon.ps1 -Arguments (@('catalog','catalog.json') + (Get-ChildItem examples -Filter '*.horizon.json').FullName)
./sdk/Horizon.ps1 -Arguments @('check-catalog','catalog.json')
~~~

Select **Import or update from file** on the TV. Search by either localized name, package ID, category or description. Filter by category to narrow the list. Each package requires its own review and installation. The catalog is a file, has no network dependency and installs nothing by itself.

Under **Manage → Extension settings**, pin a package, assign a local display name or block its actions in this Space. Pinning and display names follow the profile. A Space block suppresses its search aliases and future actions. A block does not undo an appearance, layout or template already applied. Removing the package removes its local manager preferences. **Check for updates** compares included examples and accepts a manually selected package or catalog. An update requires review and keeps the activation state of the existing package.

## Visual packages from build 51

See `examples/afterglow.horizon.json` for an icon and banner design. Choose `icons`, `banners` or `both` for `format`. The motif can be `halo`, `ribbons` or `steps`. The mark can be `original` or `letter`. The `left`, `right` and `ink` fields are opaque #RRGGBB colors. Supply up to 32 optional per-app symbols in `overrides`, mapping an Android package ID to `original`, `letter`, `play`, `star`, `screen` or `music`. Names and installed artwork remain local to the TV. Pack designs cannot execute instructions or replace an app's original resources.

A theme with minimum build 51 may also include `accentMode` (base, wall, album or custom), `focusWidth` (normal, fine or bold) and `accentHex`, `canvasHex`, `surfaceHex`, `textHex` and `focusHex` colors. An empty color means automatic. Custom accent mode requires an accent color.

Add an optional author screenshot with the SDK. Use a PNG or JPEG you may share. Review it for personal data first. The tool writes a new manifest, raises its minimum build to at least 51 and checks the final size. It will not overwrite an existing file.

~~~powershell
./sdk/Horizon.ps1 -Arguments @('screenshot','examples/afterglow.horizon.json','preview.png','afterglow-preview.json')
./sdk/Horizon.ps1 -Arguments @('check','afterglow-preview.json')
~~~

The screenshot object contains `width` and `rgb565`. Width is 80, 96, 128, 160, 192, 256 or 320. Height is width × 9/16. Pixels use row-major big-endian RGB565. The byte stream uses zlib compression and Base64 with standard padding, up to 13,700 characters. The package limit remains 16 KiB. The SDK scales the picture to fit and omits source metadata. The TV verifies exact dimensions, decompressed length and end of stream. The image is labelled as an author's screenshot. It grants no capabilities.
