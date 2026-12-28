# Horizon preview · evaluation guide

## Open your apps

From the Home dock, press **Down** once. The small preview along the bottom shows the next row. Your dock rises to the top of the screen. Use the arrows to move between apps and press **Select** to open one. **Back** returns to your original Home tile. If widgets or navigation sit below your dock, continue down through them to the bottom edge.

* To rearrange the library, hold **Select** on an app below the dock and choose **Move in grid**. Use the arrows to swap tiles. **OK** saves your order and **Back** cancels every move. Edit the dock itself with **Edit Home visually**.
* Move up past the pinned row for **Folders**, **Sort** and **Search**. Folders appears when you have at least one folder. Hold **Select** on Folders to filter the grid by folder. Press **Back** to leave the folder view.
* In Hebrew, press **למטה** from the dock, then use **תיקיות**, **מיון** or **חיפוש**. To move a tile, choose **הזזה ברשת** and confirm with **אישור**. **חזרה** cancels.

## Watch the Latest movies widget

When Jellyfin is connected, **Latest movies** (סרטים חדשים) rotates through the distinct movies in the latest feed every nine seconds. Focus the card to pause it. Press **Select** to see the movie on screen. In a stack, hold **Select** and choose the movie widget to open it. A single movie stays visible. The widget stops cycling while hidden or while you use the Apps grid. **Continue watching** stays on the first resumable item.

## Find a widget

Choose Edit Home → Widgets → Search widgets. Search in English or Hebrew, including a custom widget title. The Actions group opens Spaces, manual routines, controls, local servers, Home Assistant and the music player. Server status displays the last manual result in this session. It makes no background requests. To change how often local status is redrawn, edit a supported widget and choose its refresh interval. The CPU count is the number available to Android. The temperature card shows weather.

## Recover a profile

Open **Profile backups** in the profile picker or Recovery Center. Save on TV for a local copy, or use a document provider for export. Restore to a new profile and review disabled routines before enabling them. See [Backup and recovery](BACKUP-RECOVERY.md) for exclusions and failure handling.

## Automations and sensors

Open **Quick controls → Routines**. Choose a manual trigger, a Home schedule or a return from an app launched by Nocturne. A schedule preview lists upcoming windows in local time. Evaluation requires Home in the foreground. A scene may contain up to four different actions. Switching Space and opening an app each run alone. Opening an app requires explicit confirmation every time. Prioritizing an app shortcut keeps the other pins. Free a slot first if all four are occupied.

In **Extensions**, enable **Evening Scene** and review the wallpaper and Ambient steps. Save creates a disabled rule. Open Routines to enable it. For a single read-only sensor, see [Home Assistant setup](HOME-ASSISTANT.md).

## Spaces

Open Quick controls → Spaces or Settings → Home → Spaces. In Hebrew use בקרה מהירה ← מרחבים. Original Home keeps the existing layout. Duplicate this Space copies the current settings, layouts, themes and imported photos. New Space from a preset starts a new layout library with the selected widgets and appearance. Existing app choices carry over. The Smart Home preset surfaces network, favorites and weather. It does not connect to a home automation service.

Choose a Space to switch. Open the selector again to rename or move the current custom Space. Original Home stays first. Each profile can have eight Spaces including Home. Archive a custom Space to remove it from the active list. Restore it when a slot is free. Up to sixteen archived Spaces are retained. Permanent deletion remains unavailable. Close the phone connection before switching. Pair again to edit the active Space. New custom banners belong to a Space. Older banners can appear as a fallback. Android accounts remain shared.

## Privacy and accessibility

Use Reduce motion under Appearance. Local app suggestions are opt-in. Why these apps shows the weighting and top visible launch counts. Reset suggestion history clears counts for the active profile, including its other Spaces. Notification Center → Filter notification sources hides sources locally without dismissing Android notifications. Nocturne only lists active sources and those already filtered.

## Recovery

Return to Original Home through Spaces. Safe mode also offers this route from a custom Space. A local settings backup applies only to the current Space. It is not a full archive of libraries, artwork or integrations. Keep exports private. If Home fails, retain Projectivy as installed and use Android's Home app chooser as needed. Never uninstall Nocturne to update it. Preserve the existing signing identity.
## Home tools

Open Quick controls → Command palette to find a Space, app or studio. Long-press a result to pin it. The optional Home capsule opens full-screen music and notifications. Hide capsule details for a shared room. Android access and what each player publishes determine what appears. Spotv timed lyrics remain unavailable.

Open Routines to choose conditions and an action. Automatic evaluation runs while Home is active. Review history before changing a schedule. Use Recovery Center to create a local checkpoint or turn on daily checkpoints. The newest five are retained per Space. Review the names before replacing one component. Restoring routines affects the entire active profile across its Spaces and clears their run history. Re-enable reviewed rules individually.

Quick controls → Extensions offers six examples. Review the capability and required build before installing. Applying a controls pack replaces the tile list after confirmation. Wallpaper packs offer a choice and turn off rotation on selection. Space packs start the new Space flow.

## Search shortcuts

Type part of a name or category in Quick controls → Command palette (בקרה מהירה ← לוח פקודות). Words can appear in either order. Settings appear when you type or pin one. Opening a setting focuses its row. Opening a routine offers actions. A widget enters a Home draft where you can add it or change its options before saving. Close the phone session first to edit widgets on TV.

## Companion editing and launch requests

On the TV open Phone companion, scan the local QR code and compare the numbers before approving. Use **Apps** to preview a new app banner, then save it to the current Space. An old draft cannot overwrite a newer banner. Use **Remote → Open an app** while Home is visible. Confirm on the phone and then choose Open with the TV remote within 30 seconds. Cancel leaves the session available. Opening the app ends this session and discards unsaved edits. Save work first.

In **Routines**, create a disabled manual or scheduled rule, review the days, local time, conditions and action order, and save. Set up app events and app-opening rules on TV. Enabling and executing a rule require the TV. Disable before editing or deleting a rule. Routine changes are saved separately from Home edits.

במסך הבית פתחו את חיבור הטלפון, סרקו את הקוד והשוו את הספרות לפני האישור. לשינוי תמונה בחרו אפליקציה ואשרו שמירה במרחב הנוכחי. לפתיחת אפליקציה מהטלפון אשרו את הבקשה בשלט הטלוויזיה בתוך 30 שניות. הפתיחה מסיימת את החיבור. שמרו תחילה שינויים חשובים. שגרה חדשה נשמרת מושבתת. יש להפעיל אותה בטלוויזיה.

## Privacy, guests and local PINs

From Profiles choose **Privacy and guests**. Add Privacy mode or Guest mode to your Control Center if you use them often. Disconnect the phone before switching.

* **Privacy mode** covers Home, widgets and notifications. Use Return to profile or choose another profile. With no PIN, anyone using the remote can return.
* **Guest mode** shows installed apps by their Android names. Nocturne skips launch history, suggestions and routines. Android accounts, app data, and Android’s own controls stay shared. Guests can see launchable apps, including apps hidden on a personal Home. Choose End guest mode to leave.
* **Set a local profile PIN** uses the TV keypad. Enter four to eight digits twice. Keep a separate record. There is no forgotten PIN recovery. The PIN applies after changing profiles, activating the curtain or restarting the launcher process. Returning from another app normally keeps your active profile open. To remove a PIN, enter it again in this menu. Neither the PIN nor its verifier is exported.
* **Remove another profile from the picker** is reversible. The profile must be inactive and cannot be Home. The TV retains the files and slot. Use **Restore a removed profile** to show it again. A protected profile needs its PIN for removal or restoration.

בפרופילים בחרו **פרטיות ואורחים**. מצב פרטיות מסתיר את הבית. מצב אורח מציג אפליקציות ללא תיעוד הפעלות במשגר. חשבונות Android והאפליקציות נשארים משותפים. הקוד המקומי מגן רק על פרופיל המשגר. הקלידו 4 עד 8 ספרות פעמיים ושמרו את הקוד בנפרד. אין איפוס לקוד שנשכח. הסרה מרשימת הבחירה שומרת את הקבצים לשחזור.

## Smart folders and sorting

Open a folder, choose Edit folder and select **Smart folder**. Review extra matches before applying. Your manual picks stay first. Favorite apps, recent launches, installations in the last 30 days and Android app categories update as the library changes. Frequent apps require local suggestions. Hold Select on a match to keep it as a manual pick. Choose Manual only to stop matching without changing your picks.

Use **Folder appearance** for a mosaic, first-app poster or initial. Automatic uses an imported cover if available. Pin to top moves a folder earlier in its current list. Add to dock opens Home editing, where you can position the folder and save or cancel. In the Apps grid, Sort changes the library only. My order restores the manual app order. Hidden apps stay out of smart results.

## Search and notifications

Search finds visible apps by display name, original name or Android package. It also searches commands, folders, Spaces, settings, routines and widget titles. Under an empty search field, stop saving searches or clear the recent list. The app switcher puts an active player first, followed by recent apps and favorites.

Notifications are grouped by app. Open a record on the TV to read it. Manage a clearable notification to dismiss it or ask Android to snooze it for 15 minutes. Local history is optional. With access granted, it can retain up to 60 app IDs and posting times in the current Space. Entries expire after seven days and are purged on use. Turning history off erases it. Clearing history keeps the feature on. Neither operation dismisses Android notifications.

במרכז ההתראות בחרו **היסטוריה מקומית** להפעלה או לכיבוי. נשמרים רק מקור ההתראה והזמן, עד 60 רשומות למשך שבעה ימים. כיבוי מוחק את ההיסטוריה. פעולות ניהול התראה זמינות בשלט הטלוויזיה. במסך החיפוש ניתן לעצור שמירת חיפושים או לנקות את הרשימה.

## Video and album artwork

Use **Appearance → Video and album artwork**. Choose an MP4 with one H.264 video track and no audio or subtitle tracks. Local clips are limited to 32 MiB, 90 seconds, 1080p and 30 fps. Imports are checked before publication. Choose Play saved silent clip after import. Static wallpaper turns the layer off while keeping the clip. Reduced motion, low memory and performance settings can keep the still image visible. The video stops when Home loses focus. Duplicating a Space copies its clip. Portable configuration backups do not include videos.

Album mode shows artwork during active playback when the source supplies a suitable image. It requires Android notification access and visible capsule details. Nocturne does not save album art to disk.

בהגדרות המראה בחרו **וידאו ועטיפות אלבומים**. אפשר לייבא קובץ MP4 מקומי ללא שמע ולבחור בניגון הסרטון השמור. במצב הפחתת תנועה יישאר הטפט הרגיל. עטיפת אלבום מוצגת בזמן ניגון בלבד ובהתאם להרשאת המדיה.

## Photos, albums and rotation

From Appearance or the command palette open **Photo library and favorites**. Choose **Albums and favorites** to create an album, browse the supplied wallpapers, or restore archived items. Open an album before importing to put new photos in it. Android’s picker can select multiple images when the installed picker supports it. Nocturne makes private JPEG copies up to 1920 pixels on the long side. Choose a photo and **Export JPEG copy** to save a copy elsewhere. Keep original files separately.

Choose **Rotation and slideshow** on a collection to change Home every 15 minutes, hourly, or daily. Favorites can mix built-in wallpapers and imported photos. Ambient uses imported photos. A selected album is local to its Space. Changing the general slideshow scope switches back to all imported photos. Selecting a static photo stops the old rotation, motion layer and night schedule. To restore Obsidian at night, turn it on again and choose the start and end times.

Each Space holds up to 32 photos and 12 albums. Archiving hides an item without deleting it. Archived entries still count toward both limits. Duplicating a Space copies the library. Keep originals outside the launcher for recovery.

בהגדרות המראה או בתפריט הפקודות פתחו **ספריית תמונות ומועדפים**. בחרו באלבום לפני הייבוא כדי לשמור בו תמונות. בחירת תמונה מאפשרת להגדיר אותה כטפט, לסמן כמועדפת, להעביר לאלבום, לייצא עותק JPEG או להעביר לארכיון. ניתן לשחזר פריטים מתוך **אלבומים ומועדפים**. בכל מרחב עד 32 תמונות ו־12 אלבומים, כולל פריטים בארכיון. **החלפה ומצגת** מאפשרת להחליף טפט כל רבע שעה, שעה או יום, או להציג את התמונות במצב אווירה. שמרו גם את קובצי המקור.

## Theme colors, focus and schedules

In **Theme Studio → Colors and focus**, try a swatch or enter a six-digit color such as `#89CDEA`. Accent source can follow the current theme, a custom color, wallpaper, or a playing album. Album colors require permission to read media sessions and visible media details. With no suitable art, the regular accent returns. The background color fills a solid wallpaper or tints the shading over a photo. Glass, text and focus colors can be adjusted separately. Contrast adjustments can change the exact color rendered. Select **Apply** to save, or press Back to discard the draft.

Choose **Save current appearance** first, then **Daily theme schedule** to assign a saved copy to a time window. Choose two different times. An earlier end time means the next day. This overlays the regular Home appearance during the chosen hours, without replacing the original settings. The schedule keeps its own copy even if you later rename or delete the saved theme. Reopen this menu to turn off the schedule. Wallpaper rotation and the night wallpaper take priority over a theme's wallpaper.

Choose a saved theme to duplicate, rename or export it. The Android file option is available on TVs with a document picker. Exports include color values and supported appearance options. They omit private photo files, album IDs and media data. The phone editor includes the same color and focus choices. Use the TV preview for artwork-derived colors.

בסטודיו ערכות העיצוב בחרו **צבעים ומיקוד**. אפשר לבחור דוגמית, להזין קוד צבע, להתאים את עובי מסגרת המיקוד ולבחור צבע לפי הטפט או לפי עטיפת האלבום המתנגן. **החלה** שומרת את ההגדרות ולחיצה על חזרה מבטלת את הטיוטה. לאחר שמירת המראה בחרו **תזמון ערכה יומית** והגדירו שעות התחלה וסיום. בתום הזמן יוצג שוב המראה הרגיל.

## Managing extensions

Open **System → Horizon extensions**. Choose an included example or a local JSON package or catalog. Check its requested action, version and compatibility. Installation adds a disabled package. Enable it, then choose Apply when you want to use it. A catalog lets you search and filter multiple packages without installing the full set. **Manage** offers local naming, pinning, Space-specific blocking and removal. A previous version is available after a successful update. Repair previews show which entries can be kept and whether a previous list must be restored.

פתחו **מערכת ← הרחבות Horizon**. בחרו דוגמה כלולה או קובץ JSON מתאים. עיינו בהרשאה ובגרסה לפני התקנה. הפעילו את ההרחבה ובחרו בהחלה כדי להשתמש בה. בקטלוג ניתן לסנן לפי קטגוריה ולחפש. בתפריט הניהול ניתן להצמיד הרחבה לראש הרשימה, לשנות את השם המקומי ולחסום פעולות במרחב הנוכחי.

## Icon and banner packs

In the offline extension catalog choose **Afterglow**. Review its icon and banner examples, install and enable the pack, then select Apply. This changes the current Space. Existing custom banners stay in place. To change packs or return to the original look, open **Appearance → App icons and banners**. Removing an extension leaves an already applied design available. Use the restore option to turn it off.

בקטלוג ההרחבות בחרו **אור אחרון**. לאחר ההתקנה הפעילו את החבילה ובחרו בהחלה. כרזות אישיות יישמרו. לחזרה למראה הקודם פתחו את הגדרות המראה ובחרו **סמלי יישומים וכרזות**.

## Ambient Studio

Open **Ambient Studio** in the command palette. **Preview now** opens the style for the current time. Press a direction or OK to return. Each Space keeps its own choices.

- Under **Personal dashboard**, choose one, two or four cards. Pick a grid, row or column and a screen position. Selecting a card that already has a position swaps the two. Hidden positions keep their selections.
- Choose a black background, Home wallpaper, built-in gallery or local slideshow. **Slideshow transitions** controls the fade. Reduced motion and low-resource mode switch to instant changes.
- Use **Schedule** to set the style between two times, including across midnight. Outside those hours the default style returns. The schedule only affects the launcher while it is open.
- **Music and light** uses available playback artwork and respects playback privacy. Calendar and server cards use their existing access and setup. Choose cards appropriate for anyone who might see the TV.

The clock and information group shift slightly each minute. Ambient leaves the television’s sleep and power settings alone.

## Back up your photo gallery

Open **Recovery Center → Gallery backups**. Select **Save on this TV** to choose one of three slots shared by your profile’s Spaces. Check the date before replacing a slot. **Export gallery ZIP** creates an unencrypted file through the Android file picker. Store it privately. Photos, album names, archived items, and favorites are included.

To restore, open the destination Space and choose a saved backup or **Review a ZIP file**. Check the counts before confirming. Restoring requires an empty gallery, including its wallpaper favorites. Use an empty Space in the same profile to keep the current collection. See [Backup and recovery](BACKUP-RECOVERY.md) for details.

## Dock and folder details

In **Edit folder → Folder icon**, choose a symbol, enter one or two letters or digits, or choose an app icon. The small mark sits above the cover. It follows the reading direction and disappears when its app is hidden or unavailable. Choose **None** to remove the mark and keep the cover.

Saving a generated folder on any dock protects it from future automatic changes and undo. A canceled draft has no effect. A portable Space export captures up to six standard dock apps or your custom app order. It skips usage suggestions, folder links, private artwork and free-form notes. Use a profile backup for folder membership and saved layouts. A previously exported file without its original dock choices cannot reconstruct them.

## Crop a gallery photo

Open a photo and select **Crop and save a copy**. Choose TV, square, or portrait, then zoom in or out. Select **Move** and press the arrows to reposition the crop. OK or Back ends movement. The unobscured second image shows the exact area that will be saved.

Choose **Save as new photo** to add a JPEG to the same album. The original image and its favorite status stay intact. A new copy requires an available gallery slot. Cancel or press Back outside move mode to leave without adding a photo.

## Repair one part of a Space

In **Recovery Center**, choose **Reset one module** to restore a group of preferences to its defaults. The menu lists only groups that have saved settings. It keeps your saved layouts, themes, gallery, accounts and privacy controls. Cancel is focused first.

Choose **Repair missing app links** when an app no longer appears in the launcher. Select a missing package, then a visible replacement. The review identifies which group will change. Repeat for saved docks and widget links if needed. Your usage history, permission grants, hidden apps and routines stay as they were.

Nocturne makes a checkpoint first. To undo, open **Recovery Center → Before restore** and restore the affected settings or layout library. A stale selection or unreadable library stops the operation. Reopen the list after a concurrent edit.
