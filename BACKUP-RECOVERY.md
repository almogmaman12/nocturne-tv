# Backup and recovery

Open **Quick controls → Recovery Center** or **Settings → Backup and restore → Recovery Center**. In Hebrew, look for **מרכז שחזור**. End the Companion session before making a restore. Keep power and network settings unchanged.

## Choose what to recover

| Goal | Where to look | What happens |
| --- | --- | --- |
| Undo a layout, theme or folder change | Checkpoint → component | Review the component and confirm. The selected component replaces the current Space's version. |
| Undo a routine change | Checkpoint → Profile routines | Replaces the active profile's rules across Spaces. They start disabled, with empty run history. |
| Get a missing picture back | Wallpaper and banner backups | Save a snapshot first. Select one image to restore. Undo history keeps up to two earlier states. Wallpaper selection is separate. |
| Keep several Spaces together | Profile backups → Save on TV | Keep up to three private configuration copies for this profile. If a copy is unreadable, keep it intact and use a new export when all slots are in use. |
| Bring over a published configuration | Profile backups → Import as a new profile | Check the source name, counts and exclusions. Choose a new name. The current profile stays active. |
| Recover a damaged component | Previous known-good configuration | Select a readable component and review it. An unreadable primary is retained separately when a quarantine slot is available. |

Enable **Daily on launch** for a checkpoint when Home starts on a new day. Up to five checkpoints are kept per Space. Profile copies and images are manual. A saved copy on this TV is vulnerable to device loss. Use **Export profile to file** for a portable configuration if an Android document provider is available. Save to a new file and store it privately.

## Scope and limits

Profile copies include the original Home, visible and archived Spaces, supported preferences, folder membership, layouts, widget configuration, themes and portable routine definitions. They omit accounts, access tokens, browser pairing, PINs, free-form widget notes, custom image files, extension installations, unknown settings and run history. App lists, labels and titles may still reveal private information. The file is unencrypted. Do not put secrets in names or labels.

An import validates the document before publishing a new profile. It refuses duplicate names, unknown formats, occupied destinations and a full eight-profile index. A checksum detects accidental changes. It cannot establish who produced a file. Review all imported rules before enabling them. Missing apps and provider permissions must be resolved separately. Android accounts, legacy fallback banners and existing Jellyfin access remain shared on this TV. A standalone Space export carries a smaller selection of presentation settings and a single layout.

## If recovery is blocked

- An unreadable copy stays in place. Try a different date or a compatible build. Never clear the launcher to repair a file.
- An interrupted artwork write may leave a recovery sidecar. Keep both files until a readable version is identified.
- A full quarantine or damaged index can leave a component read-only. Preserve the original and export any readable configuration. New profiles skip unpublished occupied slots. A profile with URL-like names may require renaming before export.
- If a document picker is missing, use TV-local copies. Restore to a new name and inspect the recovered Home before making other changes.
