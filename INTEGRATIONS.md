# Jellyfin and launcher updates

## Jellyfin

Open **Settings → Jellyfin** and enter your server's base URL, including any reverse proxy path. **Quick Connect** lets you approve a six-digit code in a Jellyfin client where you are already signed in. Username and password sign-in is also available. The launcher saves the resulting session token encrypted with an Android Keystore key. It does not store the password.

Use HTTPS for hostnames and remote servers. An explicit confirmation permits HTTP on a literal RFC 1918 IPv4 address on a trusted LAN. If a reverse proxy redirects requests, enter the final HTTPS base URL in the launcher settings.

The launcher uses one active server and user. Continue Watching, Recently Added Movies, Recently Added Shows and Next Up each hold up to ten items. Metadata and previously loaded artwork remain available when the connection drops. Android can evict these caches when storage is low. **Disconnect** clears local media rows, caches and the saved token. The launcher also attempts to revoke its session on the server if reachable.

Open a media card to see its description and progress, then choose **Open on Jellyfin**. The launcher passes that media ID to the official Android TV client when its exported startup activity is available. The official client must have an active session on the same server. It owns playback, account selection and resume behavior.

The integration follows the [Jellyfin library controller](https://github.com/jellyfin/jellyfin/blob/master/Jellyfin.Api/Controllers/UserLibraryController.cs), [item controller](https://github.com/jellyfin/jellyfin/blob/master/Jellyfin.Api/Controllers/ItemsController.cs), [Next Up controller](https://github.com/jellyfin/jellyfin/blob/master/Jellyfin.Api/Controllers/TvShowsController.cs), [Quick Connect controller](https://github.com/jellyfin/jellyfin/blob/master/Jellyfin.Api/Controllers/QuickConnectController.cs) and [Android TV item routing](https://github.com/jellyfin/jellyfin-androidtv/blob/master/app/src/main/java/org/jellyfin/androidtv/ui/startup/StartupActivity.kt).

## GitHub Releases

The launcher checks `almogmaman12/nocturne-tv` by default. You can select a different release source in Settings. After you have a GitHub repository and have authorized uploading the launcher there, create a stable release and attach the signed APK as `nocturne-tv-<versionCode>.apk`. For example, a build with Android version code 2 goes in the release as `nocturne-tv-2.apk`. Use the same signing key and a higher version code for each update. Write the user-facing notes in the GitHub release body.

On the TV, open **Settings → Launcher updates → Configure GitHub Releases** and enter `owner/repository`. For a private repository, use a fine-grained token with access to that repository and **Contents: Read-only**. Enter it directly on the TV. The token is encrypted in the app's private storage. **Reset** removes the release source and access token.

Select **Check for updates** to see the latest eligible release and notes. Optional notifications check at most daily as the launcher comes to the foreground. Update packages must match the GitHub asset length and SHA-256 digest, the existing app's package name and signing certificate, and a higher Android version code. Android shows its own install confirmation. On some firmware you also need to grant Nocturne TV permission to launch the package installer under **Install unknown apps**. If the firmware blocks this workflow, install a trusted same-signed build through ADB with `adb install -r <path-to-apk>`, or use the PC-side recovery instructions to return to Projectivy.

The release and asset requests use the official [GitHub Releases API](https://docs.github.com/en/rest/releases/releases) and [GitHub release asset API](https://docs.github.com/en/rest/releases/assets).

## Fixture coverage

On Windows, run `powershell -ExecutionPolicy Bypass -File .\tests\Test-Integrations.ps1` from the repository. If needed, pass an existing `org.json` JAR with `-JsonJar`. Android provides JSON support in the APK.

The host fixtures cover Jellyfin URL validation, feed query construction, item and poster mapping, playback progress, cached row parsing, release metadata selection and asset redirect restrictions. The real-TV test covered Quick Connect, encrypted session persistence across signed updates, all four live library rows, artwork, and rendering from the cache during a timed Wi-Fi outage. Live GitHub asset download and its Android installer confirmation require a configured release source.



