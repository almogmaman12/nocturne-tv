# Horizon extension developer guide

Extensions are local JSON packages for Android TV. The first manifest schema supports themes, Ambient presets and arrangements of built-in widgets. The manager lists installed packages by category and provides local search, details, installation, updates, activation and removal. Included examples are available offline.

## Try a sample

Open Settings → System → Horizon extensions. Browse included examples or choose Import or update from file. Three portable examples live in the examples directory. Confirm installation, enable the package from its details and choose Apply. Only Apply changes the active Space or creates a reusable layout. Disabling or removing a package removes its availability. Settings and layouts you have already applied are yours to keep or change.

## Manifest version 1

| Field | Accepted value |
|---|---|
| schema | Integer 1 |
| minLauncherBuild | Integer 1–31 |
| id | Stable lowercase dotted identifier with two to six components, each beginning with a letter |
| version | Increasing integer 1–1,000,000 |
| name / nameHe | English and Hebrew labels, up to 48 UTF-16 code units each |
| description / descriptionHe | English and Hebrew descriptions, up to 220 UTF-16 code units each |
| type | theme, ambient or widgets |
| capability | One matching built-in capability from the next table |
| payload | Object restricted to the supported adapter fields |

Package limit is 16 KiB of UTF-8 JSON. A profile can hold 16 packages. Local file import requires review and confirmation. A replacement must keep both ID and type and increase the version. Installed activation status carries over to updates. Installing and updating never applies a payload automatically.

| Type | Capability | Payload |
|---|---|---|
| theme | appearance.apply | At least one supported theme field |
| ambient | ambient.apply | style from landscape, black, glass, playing, weather, calendar or analog |
| widgets | widgets.layout | modules array and cells object mapping each widget to its grid position |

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

The format cannot declare code, URLs, external assets, credentials or Android permissions. The client handles declared capabilities only after confirmation. Compatibility, version, type, size, placement and allowed values are checked on ingest and storage load. Coverage includes tests/ExtensionFixtures.java. Remote catalogs, screenshots, arbitrary custom widgets, formal publisher identity and additional adapter types remain outside schema 1.
