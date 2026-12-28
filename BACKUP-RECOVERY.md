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

## Gallery files

Gallery backups are separate from profile configuration and wallpaper or banner copies. Each backup contains one Space’s private JPEGs, their names, album membership, archive state, favorites and built-in wallpaper favorites. It excludes video, live phone access, accounts and the Android gallery outside Nocturne. The ZIP and local slots are unencrypted. Only share files with trusted recipients.

1. Save from a populated gallery. The three local slots belong to the current profile and are shared among its Spaces. Replacing one requires confirmation. The app verifies the new ZIP before replacing an older slot.
2. For a portable copy, use **Export gallery ZIP** with a private document provider. Keep the file as exported. Nocturne checks the manifest, exact entry list, sizes, integrity and Android JPEG decoding. Repacking, compressing or editing the ZIP can make it unreadable.
3. Switch to an empty gallery in the destination Space. Open the saved slot or **Review a ZIP file**, check the photo, album and archived counts, then choose **Restore**. Opening or canceling the review leaves the gallery unchanged. A nonempty destination can review the backup. Use a separate empty Space to restore it.
4. Verify photos and favorites before replacing any older backup. If an export was interrupted, retry with a fresh document and check the result through Review.

Allow room for the ZIP and a temporary decoded collection. A gallery supports up to 32 images, 8 MiB each, and 12 albums. Abandoned temporary reviews are removed on the next cold start. A recovery record inside a published image directory allows the index write to finish after interruption. Unexpected existing data and unidentified files are preserved. Never clear launcher data to get around an unavailable restore.

## Repair one part of a Space

In **Recovery Center**, choose **Reset one module** to restore a group of preferences to its defaults. The menu lists only groups that have saved settings. It keeps your saved layouts, themes, gallery, accounts and privacy controls. Cancel is focused first.

Choose **Repair missing app links** when an app no longer appears in the launcher. Select a missing package, then a visible replacement. The review identifies which group will change. Repeat for saved docks and widget links if needed. Your usage history, permission grants, hidden apps and routines stay as they were.

Nocturne makes a checkpoint first. To undo, open **Recovery Center → Before restore** and restore the affected settings or layout library. A stale selection or unreadable library stops the operation. Reopen the list after a concurrent edit.
