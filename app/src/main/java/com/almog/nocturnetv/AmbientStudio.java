package com.almog.nocturnetv;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** All choices are local to the Space that opened the editor. */
final class AmbientStudio {
    interface Host {
        void choose(String title,List<String> labels,List<Runnable> actions);
        void preview();
        void slides();
        String module(String key);
        boolean available();
    }
    private final Host host;
    private final Profile profile;
    private final Activity activity;
    private final boolean he;
    private final String scope;
    AmbientStudio(Activity activity,Profile profile,boolean he,Host host) {
        this.activity=activity;this.profile=profile;this.he=he;this.host=host;
        scope=LocalSpaces.suffix(activity);
    }
    private boolean live() {
        return !activity.isFinishing() && !activity.isDestroyed() && host.available()
                && !profile.readOnly() && scope.equals(LocalSpaces.suffix(activity));
    }
    private String t(String en,String hebrew) { return he?hebrew:en; }
    private final class Rows {
        private final List<String> labels=new ArrayList<>();
        private final List<Runnable> actions=new ArrayList<>();
        void add(String label,Runnable action) {
            labels.add(label);
            actions.add(()->{if (live()) action.run();});
        }
        void open(String title) { if (live()) host.choose(title,labels,actions); }
    }
    private String label(String key) {
        switch (key) {
            case "landscape":return t("Landscape","נוף");
            case "black":return t("Night clock","שעון לילה");
            case "glass":return t("Glass clock","שעון זכוכית");
            case "music":return t("Music and light","מוזיקה ואור");
            case "photos":return t("Photo slideshow","מצגת תמונות");
            case "gallery":return t("Wallpaper gallery","גלריית טפטים");
            case "dashboard":return t("Personal dashboard","לוח אישי");
            case "off":return t("Off","כבוי");
            case "minimal":return t("One card","כרטיס אחד");
            case "balanced":return t("Two cards","שני כרטיסים");
            case "full":return t("Four cards","ארבעה כרטיסים");
            case "grid":return t("Grid","רשת");
            case "row":return t("Row","שורה");
            case "column":return t("Column","עמודה");
            case "start":return t("Start","התחלה");
            case "center":return t("Center","מרכז");
            case "end":return t("End","סוף");
            case "fade":return t("Soft fade","מעבר עדין");
            case "cut":return t("Instant","מיידי");
            case "slow":return t("Slow fade","מעבר איטי");
            case "wall":return t("Home wallpaper","טפט הבית");
            case "note":return t("Personal note","פתק אישי");
            case "ram":return t("Available memory","זיכרון פנוי");
            default:return host.module(key);
        }
    }
    void open() {
        if (!live()) return;
        Rows rows=new Rows();
        String style=profile.get(AmbientPlan.KEY,"landscape");
        String timed=profile.get(AmbientPlan.TIMED,"off");
        String now=AmbientPlan.style(profile,java.time.LocalTime.now().toSecondOfDay()/60);
        rows.add(t("Preview now","תצוגה מקדימה")+"   ·   "+label(now),host::preview);
        rows.add(t("Default style","סגנון ברירת מחדל")+"   ·   "+label(style),()->styles(false));
        rows.add(t("Personal dashboard","לוח אישי"),this::dashboard);
        rows.add(t("Schedule","תזמון")+"   ·   "+label(timed)+("off".equals(timed)?"":"   "
                +profile.get(AmbientPlan.FROM,"22:00")+" – "+profile.get(AmbientPlan.UNTIL,"07:00")),()->styles(true));
        rows.add(t("Slideshow transitions","מעברי מצגת")+"   ·   "+label(AmbientPlan.value(profile,3)),()->options(3));
        rows.add(t("Photo selection and interval","בחירת תמונות ומרווח זמן"),host::slides);
        rows.open(t("Ambient Studio","סטודיו אווירה"));
    }
    private void save(String key,String value) {
        if (live() && AmbientPlan.valid(key,value)) profile.set(key,value);
    }
    private void styles(boolean schedule) {
        Rows rows=new Rows();
        if (schedule) rows.add(t("Turn off schedule","ביטול תזמון"),()->{save(AmbientPlan.TIMED,"off");open();});
        for (String key:AmbientPlan.STYLES) rows.add(label(key),()->{
            if (schedule) times(key);
            else {save(AmbientPlan.KEY,key);open();}
        });
        rows.open(schedule?t("Style during scheduled hours","סגנון בשעות המתוזמנות"):t("Default Ambient style","סגנון האווירה הרגיל"));
    }
    private void error() { Toast.makeText(activity,t("Could not save Ambient settings","לא ניתן לשמור את הגדרות האווירה"),Toast.LENGTH_LONG).show(); }
    private void times(String style) {
        int start=WallpaperCycle.minutes(profile.get(AmbientPlan.FROM,"22:00"),1320);
        int end=WallpaperCycle.minutes(profile.get(AmbientPlan.UNTIL,"07:00"),420);
        TimePickerDialog first=new TimePickerDialog(activity,(v,h,m)->{
            if (!live()) return;
            TimePickerDialog last=new TimePickerDialog(activity,(v2,eh,em)->{
                if (!live()) return;
                if (h==eh && m==em) {
                    Toast.makeText(activity,t("Choose different times","בחרו שעות שונות"),Toast.LENGTH_LONG).show();
                    open(); return;
                }
                try {
                    profile.importJson(new JSONObject(profile.json()).put(AmbientPlan.TIMED,style)
                            .put(AmbientPlan.FROM,String.format(Locale.ROOT,"%02d:%02d",h,m))
                            .put(AmbientPlan.UNTIL,String.format(Locale.ROOT,"%02d:%02d",eh,em)).toString());
                    open();
                } catch (JSONException invalid) { error(); }
            },end/60,end%60,true);
            last.setTitle(t("Return to default style","חזרה לסגנון הרגיל"));last.show();
        },start/60,start%60,true);
        first.setTitle(t("Start time","שעת התחלה")+"   ·   "+label(style));first.show();
    }
    private String optionLabel(int index) {
        switch(index) {
            case 0:return t("Information density","צפיפות מידע");
            case 1:return t("Layout","פריסה");
            case 2:return t("Position","מיקום");
            case 3:return t("Transitions","מעברים");
            case 4:return t("Background","רקע");
            default:return t("Card ","כרטיס ")+(index-4);
        }
    }
    private void dashboard() {
        Rows rows=new Rows();
        rows.add(t("Set as default and preview","הגדרה כברירת מחדל ותצוגה מקדימה"),()->{
            save(AmbientPlan.KEY,"dashboard");
            if (!"dashboard".equals(AmbientPlan.style(profile,java.time.LocalTime.now().toSecondOfDay()/60)))
                Toast.makeText(activity,t("A scheduled style is active now","סגנון מתוזמן פעיל כעת"),Toast.LENGTH_LONG).show();
            host.preview();
        });
        int count=new AmbientPlan(profile,0,false).cards.size();
        for (int i:new int[]{0,1,2,4,5,6,7,8}) {
            int index=i;
            String value=AmbientPlan.value(profile,i);
            String name=i==4 && "black".equals(value)?t("Black","שחור"):label(value);
            rows.add(optionLabel(i)+"   ·   "+name+(i>=5+count?t("   ·   Hidden","   ·   מוסתר"):""),()->options(index));
        }
        rows.add(t("Back to Ambient Studio","חזרה לסטודיו אווירה"),this::open);
        rows.open(t("Personal dashboard","לוח אישי"));
    }
    private void options(int i) {
        Rows rows=new Rows();
        String[] options=AmbientPlan.OPTIONS[i];
        for (int n=1;n<options.length;n++) {
            String choice=options[n];
            String name=i==4 && "black".equals(choice)?t("Black","שחור"):label(choice);
            rows.add((choice.equals(AmbientPlan.value(profile,i))?"✓  ":"")+name,()->{
                if (i>=5) {
                    try { profile.importJson(AmbientPlan.swap(profile,i-5,choice).toString()); }
                    catch (JSONException invalid) {error();return;}
                } else save(options[0],choice);
                if (i==3) open(); else dashboard();
            });
        }
        rows.open(optionLabel(i));
    }
}
