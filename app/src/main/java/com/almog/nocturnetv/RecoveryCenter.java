package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Never writes to the signed-in account or to Android settings. */
final class RecoveryCenter {
    private final Activity activity;
    private final boolean he;
    private final Executor worker;
    private final Consumer<AlertDialog> style;
    private final RecoveryStore store;
    private final Runnable profileBackups, galleryBackups;
    private final RepairCenter repairs;

    RecoveryCenter(Activity activity, boolean he, Executor worker, Consumer<AlertDialog> style, Runnable profileBackups, Runnable galleryBackups, RepairCenter repairs) {
        this.repairs = repairs;
        this.galleryBackups = galleryBackups;
        this.profileBackups = profileBackups;
        this.activity = activity;
        this.he = he;
        this.worker = worker;
        this.style = style;
        store = new RecoveryStore(activity);
    }
    private String t(String en,String hebrew) { return he ? hebrew : en; }
    private void report(boolean ok) {
        Toast.makeText(activity, ok ? t("Checkpoint saved","נקודת שחזור נשמרה")
                : t("Recovery unavailable. Check storage and configuration.","השחזור אינו זמין. בדקו את האחסון וההגדרות."),Toast.LENGTH_LONG).show();
    }
    private void present(String title, List<String> items, List<Runnable> actions) {
        style.accept(new AlertDialog.Builder(activity).setTitle(title)
            .setItems(items.toArray(new String[0]),(d,i)->actions.get(i).run())
            .setNegativeButton(t("Close","סגירה"),null).show());
    }
    void show() {
        worker.execute(() -> {
            try {
                RecoveryStore.Inspection state = store.inspect();
                activity.runOnUiThread(() -> present(state));
            } catch (Exception failure) { activity.runOnUiThread(() -> report(false)); }
        });
    }

    private void present(RecoveryStore.Inspection state) {
        if (activity.isDestroyed() || activity.isFinishing()) return;
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (!state.readOnlyHistory) {
            labels.add(t("Save checkpoint · last five kept","שמירת נקודת שחזור · חמש האחרונות נשמרות"));
            actions.add(() -> change(null, 0));
        }
        if (!state.readOnlyAutomatic) {
            labels.add(t("Daily on launch","גיבוי יומי בפתיחה") + "   ·   " +
                    (state.automatic ? t("On","פעיל") : t("Off","כבוי")));
            actions.add(() -> {
                if (!store.automatic(!state.automatic)) report(false);
                show();
            });
        }
        labels.add(t("Wallpaper and banner backups","גיבוי טפטים וכרזות"));
        actions.add(this::artwork);
        labels.add(t("Gallery backups","גיבוי גלריה"));
        actions.add(galleryBackups);
        labels.add(t("Profile backups","גיבוי פרופיל"));
        actions.add(profileBackups);
        labels.add(t("Repair missing app links","תיקון קישורים לאפליקציות חסרות"));
        actions.add(repairs::applications);
        labels.add(t("Reset one module","איפוס רכיב אחד"));
        actions.add(repairs::modules);
        if (state.previous != null) {
            labels.add(t("Previous known-good configuration","תצורה קודמת תקינה"));
            actions.add(() -> preview(state.previous, state.readOnlyHistory));
        }

        DateFormat fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT,
                he ? Locale.forLanguageTag("he-IL") : Locale.ENGLISH);
        int corrupt = 0;
        for (RecoveryStore.Entry entry : state.checkpoints) {
            if (entry == null) { corrupt++; continue; }
            String source = state.damagedHistory ? t("Recovered checkpoint","נקודת שחזור שנמצאה בגיבוי")
                    : "before".equals(entry.reason) ? t("Before restore","לפני שחזור")
                    : "daily".equals(entry.reason) ? t("Automatic","אוטומטי") : t("Manual","ידני");
            labels.add(source + "   ·   " + fmt.format(new Date(entry.time)));
            actions.add(() -> preview(entry, state.readOnlyHistory));
        }
        if (state.readOnlySettings) {
            labels.add(t("Settings are read-only","ההגדרות זמינות לקריאה בלבד"));
            actions.add(() -> notice(t("Temporary settings","הגדרות זמניות"),
                    t("The original settings are unreadable and have been kept. Changes may last only for this session. A readable checkpoint can repair the settings if the damaged data can be stored separately.",
                            "ההגדרות המקוריות אינן ניתנות לקריאה ונשמרו ללא שינוי. ייתכן ששינויים יישמרו רק בהפעלה הנוכחית. אפשר לשחזר מנקודה תקינה אם ניתן לשמור בנפרד את הנתונים הפגומים.")));
        }
        if (state.damagedHistory || corrupt > 0) {
            labels.add(t("Checkpoint history needs attention","בעיה בהיסטוריית נקודות השחזור"));
            actions.add(() -> notice(t("Damaged checkpoint history","היסטוריית נקודות שחזור פגומה"),
                    state.readOnlyHistory
                            ? t("The original history could not be kept separately. Checkpoint previews are available. Restore and Save need a writable history.",
                                    "לא ניתן לשמור את ההיסטוריה המקורית בנפרד. אפשר לצפות בנקודות שחזור. שמירה ושחזור דורשים היסטוריה שניתנת לכתיבה.")
                            : t("Only readable checkpoints are shown. Saving a checkpoint keeps unreadable history separately when the index needs repair.",
                                    "מוצגות רק נקודות שחזור תקינות. אם נדרש תיקון של האינדקס, שמירת נקודת שחזור שומרת בנפרד את ההיסטוריה הפגומה.")));
        }
        if (state.readOnlyAutomatic) {
            labels.add(t("Daily checkpoints paused","גיבוי יומי מושהה"));
            actions.add(() -> notice(t("Daily checkpoints paused","גיבוי יומי מושהה"),
                    t("The daily schedule is unreadable. Its original value has been kept.",
                            "ההגדרה היומית אינה ניתנת לקריאה. הערך המקורי נשמר ללא שינוי.")));
        }
        present(t("Recovery Center","מרכז שחזור") + "  ·  " + new LocalSpaces(activity).current(), labels, actions);
    }

    private String assetName(String id) {
        if ("phone".equals(id)) return t("Phone wallpaper","טפט מהטלפון");
        if ("local".equals(id)) return t("Imported wallpaper","טפט מיובא");
        return t("Banner","כרזה")+" · "+id.substring(4);
    }

    private void artwork() {
        ArtworkRecovery photos = new ArtworkRecovery(activity);
        worker.execute(() -> {
            try {
                int count = photos.images().size();
                List<ArtworkRecovery.Entry> saved = new ArrayList<>(), undo = new ArrayList<>();
                int damaged=0;
                for (int slot=0;slot<3;slot++) {
                    try { (slot==0?saved:undo).addAll(photos.inspect(slot)); }
                    catch (java.io.IOException invalid) { damaged++; }
                }
                undo.sort((a,b)->Long.compare(b.time,a.time));
                final boolean incomplete=damaged>0;
                activity.runOnUiThread(() -> {
                    if (activity.isDestroyed() || activity.isFinishing()) return;
                    String title=t("Wallpaper and banner backups","גיבוי טפטים וכרזות");
                    if (incomplete) {
                        Toast.makeText(activity,t("An image archive is unreadable. Available copies are shown.",
                                "גיבוי תמונות אינו קריא. העותקים הזמינים מוצגים."),Toast.LENGTH_LONG).show();
                    }
                    if (count==0 && saved.isEmpty() && undo.isEmpty()) {
                        notice(title,t("Import a wallpaper or app banner in this Space to back it up.",
                                "ייבאו טפט או כרזת אפליקציה במרחב הזה כדי לגבות אותם."));
                        return;
                    }
                    List<String> names=new ArrayList<>();
                    List<Runnable> actions=new ArrayList<>();
                    if (count>0) {
                        names.add(t("Save local copy","שמירת עותק מקומי")+" · "+count);
                        actions.add(() -> confirmImage(photos,null));
                    }
                    DateFormat fmt=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,
                            he?Locale.forLanguageTag("he-IL"):Locale.ENGLISH);
                    for (ArtworkRecovery.Entry item:undo) {
                        names.add(t("Before restore","לפני שחזור")+" · "+assetName(item.id)+" · "+fmt.format(new Date(item.time)));
                        actions.add(() -> confirmImage(photos,item));
                    }
                    for (ArtworkRecovery.Entry item:saved) {
                        names.add(assetName(item.id)+" · "+fmt.format(new Date(item.time)));
                        actions.add(() -> confirmImage(photos,item));
                    }
                    present(title,names,actions);
                });
            } catch (Exception unavailable) { activity.runOnUiThread(() -> report(false)); }
        });
    }

    private void confirmImage(ArtworkRecovery photos,ArtworkRecovery.Entry item) {
        boolean saving=item==null;
        AlertDialog confirm=new AlertDialog.Builder(activity)
                .setTitle(saving?t("Save image backup?","לשמור גיבוי תמונות?"):assetName(item.id))
                .setMessage(saving?t("Replaces this Space’s image backup. Custom banners and imported wallpapers stay on this TV. Up to 256 images and 64 MB.",
                        "הגיבוי יחליף את גיבוי התמונות במרחב הזה. כרזות מותאמות וטפטים מיובאים יישמרו בטלוויזיה בלבד. עד 256 תמונות ו־64 מגה־בייט.")
                        :t("Replace this image only? Up to two previous files are kept. The wallpaper selection stays unchanged.",
                        "להחליף רק את התמונה הזאת? יישמרו עד שני קבצים קודמים. בחירת הטפט לא תשתנה."))
                .setNegativeButton(t("Cancel","ביטול"),(d,w)->artwork())
                .setPositiveButton(saving?t("Save","שמירה"):t("Restore","שחזור"),(d,w)->{
                    AlertDialog busy=new AlertDialog.Builder(activity).setCancelable(false)
                            .setMessage(t("Checking images…","בדיקת תמונות…")).show();
                    style.accept(busy);
                    worker.execute(()->{
                        boolean done=false;
                        try {
                            ArtworkRecovery.Decoder decoder = file -> LocalArtwork.load(file,192)!=null;
                            if (saving) photos.save(decoder); else photos.restore(item,decoder);
                            done=true;
                        } catch (Exception failure) { /* Report failure without exposing private paths. */ }
                        boolean ok=done;
                        activity.runOnUiThread(()->{
                            if (activity.isDestroyed() || activity.isFinishing()) return;
                            busy.dismiss();
                            if (!ok) report(false);
                            else if (saving) {
                                Toast.makeText(activity,t("Image backup saved","גיבוי התמונות נשמר"),Toast.LENGTH_SHORT).show();
                                artwork();
                            } else activity.recreate();
                        });
                    });
                }).show();
        style.accept(confirm);
        confirm.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void notice(String title, String message) {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title).setMessage(message).setNegativeButton(t("Back","חזרה"),(d,k) -> show()).show();
        dialog.setOnCancelListener(d -> show());
        style.accept(dialog);
    }

    private void preview(RecoveryStore.Entry entry, boolean readOnly) {
        String[] kinds = {
                t("Settings and folders","הגדרות ותיקיות"),
                t("Layouts and widgets","פריסות ורכיבים"),
                t("Themes","ערכות עיצוב"),
                t("Profile routines","שגרות הפרופיל")
        };
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (int i=0;i<kinds.length;i++) if (entry.has(i)) {
            final int kind = i;
            String details;
            try {
                labels.add(kinds[i] + "   ·   " + entry.count(i));
                details = details(entry, kind);
            } catch (Exception invalid) { report(false); return; }
            actions.add(() -> {
                AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle(kinds[kind])
                        .setMessage(details)
                        .setNegativeButton(t("Back","חזרה"), (d,k) -> preview(entry, readOnly));
                if (!readOnly) builder.setPositiveButton(t("Restore","שחזור"),(d,k) -> change(entry,kind));
                AlertDialog dialog = builder.show();
                dialog.setOnCancelListener(d -> preview(entry, readOnly));
                style.accept(dialog);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
            });
        }
        labels.add(t("Back to checkpoints","חזרה לנקודות השחזור"));
        actions.add(this::show);
        present(t("Choose one component to review","בחרו רכיב לבדיקה"), labels, actions);
    }

    private String details(RecoveryStore.Entry entry, int kind) throws org.json.JSONException {
        StringBuilder text = new StringBuilder();
        if (kind == RecoveryStore.ROUTINES) {
            text.append(t("This replaces the routine definitions for the active profile across its Spaces. Restored routines start disabled and run history starts empty.",
                    "השחזור מחליף את הגדרות השגרות של הפרופיל הפעיל בכל המרחבים שלו. השגרות המשוחזרות מושבתות והיסטוריית ההפעלות מתחילה מחדש."));
        } else {
            text.append(t("This replaces only the selected component in the current Space. Photos are kept separately.",
                    "השחזור מחליף רק את הרכיב שנבחר במרחב הנוכחי. התמונות נשמרות בנפרד."));
        }
        text.append("\n\n").append(t("Readable current data is saved in a checkpoint before replacement.",
                "הנתונים הנוכחיים שניתנים לקריאה נשמרים בנקודת שחזור לפני ההחלפה."));
        if (kind == 1 && !entry.activeLayout().isEmpty()) {
            text.append("\n\n").append(t("Active layout","פריסה פעילה")).append(" · ").append(entry.activeLayout());
        }
        List<String> names = entry.names(kind);
        if (!names.isEmpty()) {
            text.append("\n");
            for (String name : names) text.append("\n").append("• ").append(name);
        }
        return text.toString();
    }

    private void change(RecoveryStore.Entry entry,int kind) {
        AlertDialog progress = new AlertDialog.Builder(activity).setCancelable(false)
                .setMessage(t("Checking checkpoint…","בדיקת נקודת שחזור…")).show();
        style.accept(progress);
        worker.execute(() -> {
            boolean saved;
            try { saved = entry==null ? store.save("manual") : store.restore(entry,kind); }
            catch (Exception failure) { saved = false; }
            final boolean ok = saved;
            activity.runOnUiThread(() -> {
                if (activity.isDestroyed() || activity.isFinishing()) return;
                progress.dismiss();
                if (entry != null && ok) {
                    Toast.makeText(activity, t("Component restored","הרכיב שוחזר"), Toast.LENGTH_SHORT).show();
                    activity.recreate();
                } else {
                    report(ok);
                    show();
                }
            });
        });
    }
}
