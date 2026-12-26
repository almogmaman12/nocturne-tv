# Security review · interim

- The installed build 28 and update 29 verify with the same signing certificate. No new permissions. No change to Projectivy or Home assignment.
- Before 29 all profiles shared one opt-in recommendation history. The original Home retains the legacy counts, which may include launches by other profiles. Reset suggestion history from Home to discard them. New profiles have independent counts. Turning suggestions off suppresses ranking, recording and the frequent-apps widget data.
- Notification filters store package identifiers in profile settings. Active records are queried for display. Optional local history is described below. Opening an item checks access again. Notification text stays out of preferences and the phone draft. Local profile settings backups can include package IDs and search history. Keep them private.
- Companion uses an explicit foreground HTTPS listener. Only language preference is added to browser storage by localization. Existing pairing checks and session lifetimes remain. Verify trust, expiry, revocation and stale writes with a physical phone before release.
- Global cleartext remains permitted for existing configured Jellyfin endpoints. Inventory all URL construction and redirect paths before tightening. Never send tokens to a different origin. This review has not established that every client enforces this property.
- No deliberate power, sleep or network disruption. No credential, raw log, screenshot, APK or signing material belongs in Git.

Build 30 keeps pairing trust at profile scope. Spaces provide customization, not access control. Duplicating a Space copies local launcher settings including recent activity and both private wallpaper files within that same profile. Deletion and orphan cleanup remain unavailable. The selector blocks switching during a phone session. The existing phone profile switch is a separate path and needs a race-condition review around delayed disconnect.

## Horizon preview through build 34

No new exported components. Extension payloads select built-in behavior from bounded lists. Local package IDs do not authenticate publishers. Check source and capability before applying an update. CRC detects accidental damage only. Restored rules start disabled. A malformed primary profile has four quarantine slots. If full or the primary has the wrong type, fallback changes are session-only until storage is repaired. Quarantined strings do not guarantee preservation of separate artwork. No general credential backup. The capsule is off by default. Shared rooms should hide its details. Local endpoint tests are manual and unauthenticated. No automated discovery or account login.

## Builds 35–40

Sensor setup uses a secure window, excludes password autofill and stores a Keystore-encrypted token bound to the profile and exact endpoint. One manual HTTPS request goes to an explicit private IPv4 sensor path. Redirects are disabled. There is no control route. A real trusted endpoint is still needed for end-to-end validation.

Route app-opening routines only through explicit confirmation, current package visibility and focused Home. Extension templates start disabled. Profile copies use bounded, allowlisted configuration with no account stores, extension data or note content. Labels and app lists are personal. CRC checks are for accidental damage. A profile is published after its components are written. An interrupted import can strand an unpublished destination and must never silently overwrite it.

Independent review identified six risks in Build 40 development. The implementation now preserves muted notification packages, skips stranded profile slots, tolerates plain labels such as www.lounge, marks recovered components in the restore preview, uses a monotonic sequence and a content digest for local copies, and isolates cancellable document provider I/O. A stalled provider may still leave a partial output. Always export to a new file. URL-like labels with schemes are rejected.

## Companion actions in builds 42–43

App artwork is restricted to known, visible installed targets and the current Space. JPEG input is size checked and re-encoded at a maximum dimension of 640 pixels. A scoped revision prevents stale saves. Requests to open an app require a local TV decision with Cancel focused and a 30-second limit. While the prompt is visible, PhoneLink blocks remote input and mutations. An approved app launch ends the foreground session. The browser treats a lost session as disconnected and makes no claim that a target opened.

Routine updates require a current profile and revision. Reviewed drafts always save disabled. The browser can disable an existing rule or delete a disabled rule with confirmation. Execution, enabling, app launches inside routines and app-return triggers remain on TV. Host tests cover stale input, unsupported actions, invalid conditions, approvals in the browser and connection loss. The physical phone workflow remains unverified.

## Profile gate in build 44

An optional launcher PIN uses a per-profile random salt and a versioned PBKDF2-HMAC-SHA256 verifier in separate private preferences. Failed attempts trigger a persisted delay. The numeric keypad uses a secure window. PIN derivation runs on a worker. Successful entry requires an uninterrupted foreground transition. Profile files, histories, integrations and the Home view stay outside locked and guest startup. The phone cannot switch to a protected or covered profile.

This is a local launcher privacy feature. It does not protect Android accounts or applications. Guest mode lists launchable Android apps by their original labels. Neither guest access nor the profile PIN offers parental restrictions. A profile stays unlocked while using other apps unless locked or switched. Keep the PIN safe. Removal requires the current PIN. The recovery archives exclude access records.

## Notification history and remote navigation in build 46

Notification history is off by default and separate for each Space. Enabling it records only the Android app ID and posting time. Text, titles, notification keys, images and intents are never retained in that history. Up to 60 entries are saved. Records older than seven days are excluded and removed on access. Disabling clears the list. The journal is excluded from portable transfers. Locked, guest and safe modes skip collection. Source filters and hidden apps are excluded from recording.

Only the TV can operate the Notification Center. Open, snooze and dismissal recheck the active record. Supported management functions require a clearable notification. A paired phone can navigate Nocturne. Remote app selection on Home routes through the TV confirmation dialog, and no remote command can confirm a local prompt.
