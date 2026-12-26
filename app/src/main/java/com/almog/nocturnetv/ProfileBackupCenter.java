package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.text.InputFilter;
import android.widget.EditText;
import java.io.*;
import android.content.res.AssetFileDescriptor;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** A file picker is optional. Private copies work on TVs without a document provider. */
final class ProfileBackupCenter {
    static final int EXPORT = 765, IMPORT = 766;
    private final Activity activity;
    private final boolean he;
    private final Executor worker;
    private final Consumer<AlertDialog> style;
    private final Runnable profiles;
    private final ProfileBackups copies;

    ProfileBackupCenter(Activity a, boolean he, Executor worker, Consumer<AlertDialog> style, Runnable profiles) {
        activity = a;
        this.he = he;
        this.worker = worker;
        this.style = style;
        this.profiles = profiles;
        copies = new ProfileBackups(a);
    }

    private String t(String en,String hebrew) { return he ? hebrew : en; }
    private boolean active() { return !activity.isDestroyed() && !activity.isFinishing() && copies.active(); }
    private String title() { return t("Profile backups","גיבוי פרופיל"); }
    private String contents() {
        return t("Includes Spaces, layouts, widgets, themes, folders and disabled routines. Photos, note text, extensions and account connections are excluded.",
                "כולל מרחבים, פריסות, רכיבים, ערכות עיצוב, תיקיות ושגרות מושבתות. ללא תמונות, תוכן פתקים, הרחבות וחיבורי חשבון.");
    }

    private interface Work<T> { T run() throws Exception; }

    private <T> void run(Work<T> operation, Consumer<T> done) {
        if (!active()) return;
        AlertDialog progress = new AlertDialog.Builder(activity).setCancelable(false)
                .setMessage(t("Checking profile data…","בדיקת נתוני הפרופיל…")).show();
        style.accept(progress);
        worker.execute(() -> {
            try {
                if (!copies.active()) throw new IOException("Profile changed");
                T result = operation.run();
                activity.runOnUiThread(() -> {
                    if (!activity.isDestroyed()) progress.dismiss();
                    if (active()) done.accept(result);
                });
            } catch (Exception failure) {
                activity.runOnUiThread(() -> {
                    if (!activity.isDestroyed()) progress.dismiss();
                    if (active()) notice(t("Could not complete this operation. Check the file, available storage and profile slots.",
                            "לא ניתן להשלים את הפעולה. בדקו את הקובץ, שטח האחסון והמקום לפרופילים נוספים."));
                });
            }
        });
    }

    private void notice(String text) {
        style.accept(new AlertDialog.Builder(activity).setTitle(title()).setMessage(text)
                .setPositiveButton(t("Close","סגירה"),null).show());
    }

    void show() {
        run(copies::list, entries -> {
            List<String> labels = new ArrayList<>();
            List<Runnable> actions = new ArrayList<>();
            labels.add(t("Save on TV · last three kept","שמירה בטלוויזיה · שלושת הגיבויים האחרונים נשמרים"));
            actions.add(() -> confirm(contents(),t("Save","שמירה"),() ->
                    run(() -> { copies.save(); return true; }, saved -> show())));
            labels.add(t("Export profile to file","ייצוא פרופיל לקובץ"));
            actions.add(() -> confirm(contents()+"\n\n"+t("The file is unencrypted. Keep personal names and app lists private.",
                    "הקובץ אינו מוצפן. שמרו על פרטיות השמות ורשימות האפליקציות."),
                    t("Choose destination","בחירת יעד"),() -> picker(EXPORT)));
            labels.add(t("Import as a new profile","ייבוא כפרופיל חדש"));
            actions.add(() -> picker(IMPORT));
            DateFormat date = DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,
                    he ? Locale.forLanguageTag("he-IL") : Locale.ENGLISH);
            for (ProfileBackups.Entry entry : entries) {
                labels.add((he ? "\u200f" : "\u200e") + (entry.preview==null ? t("Unreadable copy","עותק לא קריא") : entry.preview.sourceName)
                        + "   ·   " + date.format(new Date(entry.time)));
                actions.add(() -> {
                    if (entry.preview==null) notice(t("This copy was kept intact. Try a compatible version.",
                            "העותק נשמר ללא שינוי. נסו גרסה תואמת."));
                    else run(() -> copies.read(entry), data -> preview(data,entry.preview));
                });
            }
            style.accept(new AlertDialog.Builder(activity).setTitle(title()+" · "+LocalProfiles.current(activity))
                    .setItems(labels.toArray(new String[0]),(d,i)->actions.get(i).run())
                    .setNegativeButton(t("Close","סגירה"),null).show());
        });
    }

    private void confirm(String message, String label, Runnable action) {
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(title()).setMessage(message)
                .setPositiveButton(label,(d,w) -> { if (active()) action.run(); })
                .setNegativeButton(t("Back","חזרה"),(d,w) -> show()).setOnCancelListener(d -> show()).show();
        style.accept(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void picker(int request) {
        Intent intent = new Intent(request==EXPORT ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .setType(request==EXPORT ? "application/json" : "*/*").addCategory(Intent.CATEGORY_OPENABLE);
        if (request == EXPORT) intent.putExtra(Intent.EXTRA_TITLE,"Nocturne-Profile.json");
        try { activity.startActivityForResult(intent,request); }
        catch (android.content.ActivityNotFoundException | SecurityException unsupported) {
            notice(t("No document picker is available. You can still save and restore copies on this TV.",
                    "אין בורר קבצים זמין. עדיין אפשר לשמור ולשחזר עותקים בטלוויזיה הזו."));
        }
    }

    private static final AtomicBoolean FILE_ACTIVE = new AtomicBoolean();

    void document(int request, Uri uri) {
        if (!active() || !"content".equals(uri.getScheme())) return;
        if (!FILE_ACTIVE.compareAndSet(false,true)) {
            notice(t("A previous file operation is still closing.","פעולת הקובץ הקודמת עדיין נסגרת."));
            return;
        }
        boolean exporting = request == EXPORT;
        Handler ui = new Handler(Looper.getMainLooper());
        CancellationSignal signal = new CancellationSignal();
        AtomicReference<AssetFileDescriptor> opened = new AtomicReference<>();
        AtomicBoolean cancelled = new AtomicBoolean();
        AlertDialog wait = new AlertDialog.Builder(activity)
                .setMessage(exporting ? t("Writing profile…","כתיבת הפרופיל…") : t("Reading profile…","קריאת הפרופיל…"))
                .setNegativeButton(t("Cancel","ביטול"),null).show();
        style.accept(wait);
        Runnable deadline = () -> {
            if (wait.isShowing()) {
                wait.dismiss();
                if (active()) notice(t("The file provider timed out. A partial export may remain.",
                        "תם הזמן להמתנה לספק הקבצים. ייתכן שנשאר קובץ חלקי."));
            }
        };
        wait.setOnDismissListener(d -> {
            ui.removeCallbacks(deadline);
            if (cancelled.compareAndSet(false,true)) new Thread(() -> {
                signal.cancel();
                AssetFileDescriptor afd = opened.getAndSet(null);
                if (afd != null) try { afd.close(); } catch (IOException ignored) { }
            },"Nocturne file cancellation").start();
        });
        ui.postDelayed(deadline,30000);
        new Thread(() -> {
            Runnable completion;
            try {
                byte[] output = exporting ? ProfileArchive.exportCurrent(activity) : null;
                if (output != null) ProfileArchive.inspect(output);
                if (cancelled.get() || !copies.active()) throw new IOException("Scope changed");
                try (AssetFileDescriptor afd = activity.getContentResolver().openAssetFileDescriptor(
                        uri,exporting ? "wt" : "r",signal)) {
                    if (afd == null) throw new IOException("Missing document");
                    opened.set(afd);
                    if (cancelled.get() || !copies.active()) throw new IOException("Scope changed");
                    if (exporting) {
                        try (OutputStream out = afd.createOutputStream()) { out.write(output); }
                        completion = () -> notice(t("Profile exported","הפרופיל יוצא"));
                    } else {
                        byte[] data;
                        try (InputStream in = afd.createInputStream()) { data = ProfileArchive.read(in); }
                        ProfileArchive.Preview info = ProfileArchive.inspect(data);
                        completion = () -> preview(data,info);
                    }
                }
            } catch (Exception failure) {
                completion = () -> notice(t("Unable to read or write this profile file.",
                        "לא ניתן לקרוא או לכתוב את קובץ הפרופיל."));
            } finally {
                opened.set(null);
                FILE_ACTIVE.set(false);
            }
            Runnable done = completion;
            ui.post(() -> {
                if (!wait.isShowing() || !cancelled.compareAndSet(false,true)) return;
                wait.dismiss();
                if (active()) done.run();
            });
        },"Nocturne profile document").start();
    }

    private void preview(byte[] bytes, ProfileArchive.Preview info) {
        if (LocalProfiles.names(activity).size()>=8) {
            notice(t("All eight profile slots are in use.","כל שמונת המקומות לפרופילים בשימוש."));
            return;
        }
        String details = info.sourceName+"\n"+info.spaceCount+t(" Spaces"," מרחבים")+"  ·  "
                +info.archivedCount+t(" archived"," בארכיון")+"  ·  "+info.routineCount+t(" routines"," שגרות")
                +"\n\n"+contents()+"\n\n"+t("Your current profile stays selected and unchanged.",
                "הפרופיל הנוכחי יישאר פעיל וללא שינוי.");
        if (info.recovered) details += "\n\n"+t("A damaged component was replaced by its previous readable version.",
                "רכיב פגום הוחלף בגרסה הקודמת הניתנת לקריאה.");
        confirm(details,t("Create a copy","יצירת עותק"),() -> name(bytes,info));
    }

    private static boolean taken(List<String> names, String candidate) {
        for (String existing : names) if (existing.equalsIgnoreCase(candidate)) return true;
        return false;
    }

    private void name(byte[] bytes, ProfileArchive.Preview info) {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        String proposed = info.sourceName;
        List<String> names = LocalProfiles.names(activity);
        if (taken(names,proposed)) {
            int n=1;
            do { proposed = t("Restored ","שחזור ")+n++; } while (taken(names,proposed));
        }
        input.setText(proposed);
        input.selectAll();
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(t("New profile name","שם הפרופיל החדש"))
                .setView(input).setPositiveButton(t("Create","יצירה"),null)
                .setNegativeButton(t("Cancel","ביטול"),null).show();
        style.accept(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String target = input.getText().toString().trim();
            if (target.isEmpty() || taken(LocalProfiles.names(activity),target)) {
                input.setError(t("Choose a unique name","בחרו שם ייחודי"));
                return;
            }
            dialog.dismiss();
            run(() -> ProfileArchive.importAsNew(activity,bytes,target),id ->
                    style.accept(new AlertDialog.Builder(activity).setTitle(t("Profile created","הפרופיל נוצר"))
                            .setMessage(target).setPositiveButton(t("View profiles","הצגת פרופילים"),(d,w)->profiles.run())
                            .setNegativeButton(t("Close","סגירה"),null).show()));
        });
    }
}
