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
