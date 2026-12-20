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

    RecoveryCenter(Activity activity, boolean he, Executor worker, Consumer<AlertDialog> style) {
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
                List<RecoveryStore.Entry> entries = store.list();
                boolean enabled = store.automatic();
                activity.runOnUiThread(() -> {
                    if (activity.isDestroyed() || activity.isFinishing()) return;
                    List<String> labels = new ArrayList<>();
                    List<Runnable> actions = new ArrayList<>();
                    labels.add(t("Save checkpoint · last five kept","שמירת נקודת שחזור · חמש האחרונות נשמרות"));
                    actions.add(() -> change(null,0));
                    labels.add(t("Daily on launch","גיבוי יומי בפתיחה") + "   ·   " +
                            (enabled ? t("On","פעיל") : t("Off","כבוי")));
                    actions.add(() -> {store.automatic(!enabled); show();});
                    DateFormat fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,
                            he ? Locale.forLanguageTag("he-IL") : Locale.ENGLISH);
                    int corrupt = 0;
                    for (RecoveryStore.Entry entry : entries) {
                        if (entry == null) { corrupt++; continue; }
                        String source = "before".equals(entry.reason) ? t("Before restore","לפני שחזור")
                                : "daily".equals(entry.reason) ? t("Automatic","אוטומטי") : t("Manual","ידני");
                        labels.add(source + "   ·   " + fmt.format(new Date(entry.time)));
                        actions.add(() -> preview(entry));
                    }
                    present(t("Recovery Center","מרכז שחזור") + "  ·  " + new LocalSpaces(activity).current(),labels,actions);
                    if (corrupt>0) Toast.makeText(activity,t("Damaged checkpoints skipped","נקודות שחזור פגומות הוסתרו"),Toast.LENGTH_LONG).show();
                });
            } catch (Exception failure) { activity.runOnUiThread(() -> report(false)); }
        });
    }

    private void preview(RecoveryStore.Entry entry) {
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
                AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(kinds[kind])
                    .setMessage(details)
                    .setNegativeButton(t("Cancel","ביטול"),null)
                    .setPositiveButton(t("Restore","שחזור"),(d,k)->change(entry,kind)).show();
                style.accept(dialog);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
            });
        }
        present(t("Choose one component to restore","בחרו רכיב לשחזור"),labels,actions);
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
                if (entry!=null && ok) activity.recreate();
                else { report(ok); if (ok) show(); }
            });
        });
    }
}
