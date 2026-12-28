package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.json.JSONException;

/** Targeted Space repairs. A confirmation always describes one recoverable checkpoint component. */
final class RepairCenter {
    private final Activity activity;
    private final boolean he;
    private final Executor worker;
    private final Consumer<AlertDialog> style;
    private final Supplier<Set<String>> installed;
    private final Supplier<Map<String,String>> visible;
    private final BooleanSupplier available;
    private final RecoveryStore store;
    private final android.content.Context context;
    private final Runnable refresh;
    private final String scope;

    RepairCenter(Activity activity,boolean he,Executor worker,Consumer<AlertDialog> style,
                 Supplier<Set<String>> installed,Supplier<Map<String,String>> visible,BooleanSupplier available) {
        this(activity,activity,he,worker,style,installed,visible,available,activity::recreate);
    }
    RepairCenter(Activity activity,android.content.Context context,boolean he,Executor worker,
                 Consumer<AlertDialog> style,Supplier<Set<String>> installed,Supplier<Map<String,String>> visible,
                 BooleanSupplier available,Runnable refresh) {
        this.context=context;
        this.refresh=refresh;
        this.activity=activity;
        this.he=he;
        this.worker=worker;
        this.style=style;
        this.installed=installed;
        this.visible=visible;
        this.available=available;
        store=new RecoveryStore(context);
        scope=LocalSpaces.suffix(context);
    }
    private String t(String english,String hebrew) {return he?hebrew:english;}
    private boolean live() {
        return !activity.isFinishing() && !activity.isDestroyed() && available.getAsBoolean()
                && scope.equals(LocalSpaces.suffix(context));
    }
    private void notice(String title,String body) {
        if (live()) style.accept(new AlertDialog.Builder(activity).setTitle(title).setMessage(body)
                .setPositiveButton(t("Close","סגירה"),null).show());
    }
    private void failed() {
        notice(t("Review required","נדרשת בדיקה"),t("Could not apply this change. Check storage, reload the app list or review the previous configuration in Recovery Center.",
                "לא ניתן לבצע את השינוי. בדקו את האחסון, רעננו את רשימת האפליקציות או בדקו את התצורה הקודמת במרכז השחזור."));
    }
    private void menu(String title,List<String> names,List<Runnable> actions) {
        if (live()) style.accept(new AlertDialog.Builder(activity).setTitle(title)
                .setItems(names.toArray(new String[0]),(d,i)->{if (live()) actions.get(i).run();})
                .setNegativeButton(t("Cancel","ביטול"),null).show());
    }
    private String module(RecoveryChange.Module module) {
        switch (module) {
            case GLASS:return t("Glass and depth","זכוכית ועומק");
            case COLORS:return t("Colors and focus outline","צבעים ומסגרת המיקוד");
            case TYPE:return t("Typography","טיפוגרפיה");
            case MOTION:return t("Animation and lighting","הנפשה ותאורה");
            case SOUNDS:return t("Navigation and confirmation sounds","צלילי ניווט ואישור");
            case CONTROLS:return t("Control Center tiles and app links","אריחי מרכז הבקרה וקישורי אפליקציות");
            case QUICK:return t("Quick action shortcuts","קיצורי דרך לפעולות מהירות");
            case AMBIENT:return t("Ambient and its schedule","אווירה והתזמון שלה");
            case SCHEDULE:return t("Scheduled Home layouts","תזמון פריסות הבית");
            default:throw new IllegalArgumentException();
        }
    }

    void modules() {
        if (!live()) return;
        String title=t("Reset one module","איפוס רכיב אחד");
        try {
            String raw=store.editable(0);
            List<String> names=new ArrayList<>();
            List<Runnable> actions=new ArrayList<>();
            if (raw!=null) for (RecoveryChange.Module option:RecoveryChange.Module.values()) {
                RecoveryChange selected=RecoveryChange.reset(raw,option);
                if (selected.count==0) continue;
                String name=module(option);
                names.add(name+"   ·   "+selected.count);
                actions.add(()->confirm(name,t("Return these settings to their defaults in the current Space? Saved layouts, themes, images and account access are kept.",
                        "להחזיר את ההגדרות לברירות המחדל במרחב הנוכחי? פריסות שמורות, ערכות עיצוב, תמונות וגישה לחשבונות יישמרו."),
                        selected,null,null));
            }
            if (names.isEmpty()) notice(title,t("These modules already use their defaults.","הרכיבים האלה כבר משתמשים בברירות המחדל."));
            else menu(title,names,actions);
        } catch (Exception unreadable) {failed();}
    }

    private String component(int kind) {
        return kind==0?t("Favorites, folders and controls","מועדפים, תיקיות ובקרות"):t("Saved docks and widget links","סרגלים שמורים וקישורי רכיבים");
    }

    void applications() {
        if (!live()) return;
        String title=t("Repair missing app links","תיקון קישורים לאפליקציות חסרות");
        Set<String> known=installed.get();
        if (known.isEmpty()) {
            notice(title,t("The app list is not available yet. Reopen after Home finishes loading.",
                    "רשימת האפליקציות עדיין אינה זמינה. נסו שוב לאחר סיום טעינת מסך הבית."));
            return;
        }
        List<String> names=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        for (int i=0;i<=1;i++) {
            int kind=i;
            try {
                String raw=store.editable(kind);
                if (raw==null) continue;
                Map<String,Integer> missing=RecoveryChange.missing(kind,raw,known);
                for (String id:missing.keySet()) {
                    names.add(id+"   ·   "+component(kind)+"   ·   "+missing.get(id));
                    actions.add(()->choose(kind,raw,id));
                }
            } catch (Exception unreadable) {
                names.add(component(kind)+"   ·   "+t("Unavailable","לא זמין"));
                actions.add(this::failed);
            }
        }
        if (names.isEmpty()) notice(title,t("All app links in this Space’s favorites, folders, controls and saved layouts are available.",
                "כל הקישורים במועדפים, בתיקיות, בבקרות ובפריסות השמורות במרחב זה זמינים."));
        else menu(title,names,actions);
    }

    private void choose(int kind,String raw,String from) {
        Map<String,String> apps=visible.get();
        List<String> names=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        for (Map.Entry<String,String> app:apps.entrySet()) {
            String to=app.getKey(), label=app.getValue();
            names.add(label+"   ·   "+to);
            actions.add(()->{
                try {
                    RecoveryChange selected=RecoveryChange.replace(kind,raw,from,to,installed.get(),visible.get().keySet());
                    if (selected.count==0) {failed();return;}
                    String details=from+"\n"+t("Replace with ","החלפה ב־")+label+"  ("+to+")\n\n"
                            +t("Only the selected links change. History, hidden status, routines, app data and permissions stay unchanged.",
                             "רק הקישורים שנבחרו ישתנו. ההיסטוריה, ההסתרה, השגרות, נתוני האפליקציות וההרשאות יישמרו.");
                    confirm(component(kind),details,selected,from,to);
                } catch (JSONException changed) {failed();}
            });
        }
        if (names.isEmpty()) notice(component(kind),t("No visible replacement apps.","אין אפליקציות גלויות להחלפה."));
        else menu(t("Choose a replacement","בחירת אפליקציה חלופית"),names,actions);
    }

    private void confirm(String name,String summary,RecoveryChange change,String from,String to) {
        if (!live()) return;
        String body=summary+"\n\n"+t("Changes","שינויים")+"   ·   "+change.count+"\n"+
                t("A checkpoint will be saved first.","לפני ביצוע הפעולה תישמר נקודת שחזור.");
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(name).setMessage(body)
                .setNegativeButton(t("Cancel","ביטול"),null)
                .setPositiveButton(from==null?t("Reset module","איפוס הרכיב"):t("Update links","עדכון הקישורים"),(d,w)->{
                    if (!live()) return;
                    if (from!=null && (installed.get().contains(from) || !visible.get().containsKey(to))) { failed();return; }
                    apply(change);
                }).show();
        style.accept(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void apply(RecoveryChange change) {
        AlertDialog saving=new AlertDialog.Builder(activity).setCancelable(false)
                .setMessage(t("Saving a checkpoint…","שמירת נקודת שחזור…")).show();
        style.accept(saving);
        worker.execute(()->{
            boolean ok;
            try {ok=store.apply(change);}catch (Exception failure){ok=false;}
            final boolean done=ok;
            activity.runOnUiThread(()->{
                if (activity.isDestroyed() || activity.isFinishing()) return;
                saving.dismiss();
                if (!live()) return;
                if (done) {
                    Toast.makeText(activity,t("Saved. The checkpoint is in Recovery Center.",
                            "נשמר. נקודת השחזור זמינה במרכז השחזור."),Toast.LENGTH_SHORT).show();
                    refresh.run();
                } else failed();
            });
        });
    }
}
