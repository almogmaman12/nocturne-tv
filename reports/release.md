# Nocturne TV release evidence

- Application package `com.almog.nocturnetv`
- Version `1.0.6`, Android version code `7`, minimum API 28, target API 34
- APK `dist/NocturneTV.apk`
- APK SHA-256 `3c43ce9cccceb5a7761604ddb5b51cca1e1c3c2a84eda4535cab0bd5428beccf`
- Signer certificate SHA-256 `ee99ec4520bfa1647486d04f9781491319d9019b16e10025f2d06807f6ebbc04`
- Android APK Signature Scheme v3 verified with SDK Build Tools 36.0.0
- Local Git branch `main`

The device accepted signed in-place installs from the original build through version code 7. Nocturne retained its UI profile and the Jellyfin account remained connected after updates. The GitHub source stays unset. The integration fixtures cover release metadata, SHA-256 metadata requirements and permitted download redirects. End-to-end GitHub download, notification delivery and installation need a release source under the user's control.

The signing identity lives in the workspace `work/nocturne-signing` directory. [Build, install, and update instructions](../README.md)
