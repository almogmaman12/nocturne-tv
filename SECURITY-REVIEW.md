# Security review · interim

- The installed build 28 and update 29 verify with the same signing certificate. No new permissions. No change to Projectivy or Home assignment.
- Before 29 all profiles shared one opt-in recommendation history. The original Home retains the legacy counts, which may include launches by other profiles. Reset suggestion history from Home to discard them. New profiles have independent counts. Turning suggestions off suppresses ranking, recording and the frequent-apps widget data.
- Notification filters store package identifiers in profile settings. Only active records are queried. Opening an item checks access again. Notification text stays out of preferences and the phone draft. Local profile settings backups can include package IDs and search history. Keep them private.
- Companion uses an explicit foreground HTTPS listener. Only language preference is added to browser storage by localization. Existing pairing checks and session lifetimes remain. Verify trust, expiry, revocation and stale writes with a physical phone before release.
- Global cleartext remains permitted for existing configured Jellyfin endpoints. Inventory all URL construction and redirect paths before tightening. Never send tokens to a different origin. This review has not established that every client enforces this property.
- No deliberate power, sleep or network disruption. No credential, raw log, screenshot, APK or signing material belongs in Git.
