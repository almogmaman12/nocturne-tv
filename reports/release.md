# Nocturne TV release evidence

- Application package `com.almog.nocturnetv`
- Version `1.2.1`, Android version code `10`, minimum API 28, target API 34
- APK `dist/NocturneTV.apk`
- APK SHA-256 `f012d77cc5487e48718bfffab08041233749e2e397c59082cf9ab14e316fd5fa`
- Signer certificate SHA-256 `ee99ec4520bfa1647486d04f9781491319d9019b16e10025f2d06807f6ebbc04`
- Android APK Signature Scheme v3 verified with SDK Build Tools 36.0.0
- Local Git branch `main`

The device accepted signed in-place installs from the original build through version code 8. Nocturne retained its UI profile and the Jellyfin account remained connected after updates. Default update source is [Nocturne TV Releases](https://github.com/almogmaman12/nocturne-tv/releases). The integration fixtures cover release metadata, SHA-256 metadata requirements and permitted download redirects. On the GO710FR, the launcher discovered v1.2.1, displayed the release notes, downloaded the verified APK and opened the Android update confirmation. Device readback confirmed version code 10. Nocturne has Android install-from-this-source permission. Android requires confirmation for installation. Notification delivery was not tested.

The signing identity lives in the workspace `work/nocturne-signing` directory. [Build, install, and update instructions](../README.md)



