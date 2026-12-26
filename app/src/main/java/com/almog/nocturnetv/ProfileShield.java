package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** A launcher-only curtain. Guest app launches never run through Home history or routine code. */
final class ProfileShield {
    private static String openScope;
    private final Activity host;
    private boolean he;
    private int pauseGeneration;
    private AlertDialog pinDialog,progress;
    void language(boolean hebrew) {
        he=hebrew;
        if (ProfileAccess.protectedProfile(host,scope)) flags().edit().putBoolean("he"+scope,he).apply();
    }
    void pause() {
        pauseGeneration++;
        if (pinDialog!=null) pinDialog.dismiss();
    }
    void destroy() {
        pause();
        if (progress!=null) progress.dismiss();
    }
    private final Executor worker;
    private final Consumer<AlertDialog> style;
    private final String scope;
    private final String name;
    private boolean busy;
    private View backTarget;

    ProfileShield(Activity host, boolean he, Executor worker, Consumer<AlertDialog> style) {
        this.host=host;
        this.he=he;
        this.worker=worker;
        this.style=style;
        scope=LocalProfiles.suffix(host);
        name=LocalProfiles.current(host);
    }

    private String t(String en,String hebrew) { return he?hebrew:en; }
    private int dp(float size) { return Math.round(host.getResources().getDisplayMetrics().density*size); }
    private SharedPreferences flags() { return host.getSharedPreferences("lucent_privacy",Context.MODE_PRIVATE); }
    private boolean live() {
        return !host.isFinishing() && !host.isDestroyed() && scope.equals(LocalProfiles.suffix(host));
    }
    static void forget() { openScope=null; }
    static boolean phoneSelectable(Context context,String name) {
        String target=LocalProfiles.scope(context,name);
        return target!=null && LocalProfiles.names(context).contains(name)
                && !ProfileAccess.protectedProfile(context,target)
                && !context.getSharedPreferences("lucent_privacy",0).contains("mode"+target);
    }
    static boolean required(Context host, String scope) {
        if (!scope.equals(openScope)) forget();
        return host.getSharedPreferences("lucent_privacy",0).contains("mode"+scope)
                || (!scope.equals(openScope) && ProfileAccess.protectedProfile(host,scope));
    }
    private boolean changeMode(String target,String mode) {
        SharedPreferences p=flags();
        String key="mode"+target;
        Object before=p.getAll().get(key);
        if (mode==null && before==null) return true;
        if ((mode==null ? p.edit().remove(key) : p.edit().putString(key,mode).putBoolean("he"+target,he)).commit()) return true;
        if (before==null) p.edit().remove(key).commit();
        else p.edit().putString(key,"guest".equals(before)?"guest":"private").commit();
        toast(t("Could not save privacy settings","שמירת הגדרות הפרטיות נכשלה"));
        return false;
    }
    void enter(boolean guest) {
        if (!live() || !changeMode(scope,guest?"guest":"private")) return;
        forget();
        host.recreate();
    }
    private void toast(String text) { Toast.makeText(host,text,Toast.LENGTH_LONG).show(); }
    void select(String selected) {
        String target=LocalProfiles.scope(host,selected);
        if (target==null || !LocalProfiles.names(host).contains(selected)) return;
        Runnable enter=()->{
            if (!live() || !target.equals(LocalProfiles.scope(host,selected))) return;
            if (!LocalProfiles.select(host,selected,false)) {
                toast(t("Could not switch profile","לא ניתן להחליף פרופיל"));
                return;
            }
            if (changeMode(target,null)) openScope=target;
            else forget();
            host.recreate();
        };
        if (ProfileAccess.protectedProfile(host,target)) authenticate(target,selected,false,enter);
        else enter.run();
    }
    private void choose(String title,List<String> names,Consumer<String> selected) {
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle(title)
                .setItems(names.toArray(new String[0]),(d,i)->selected.accept(names.get(i)))
                .setNegativeButton(t("Cancel","ביטול"),null).show();
        style.accept(dialog);
    }
    void options() {
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        labels.add(t("Privacy mode · hide Home","מצב פרטיות · הסתרת מסך הבית"));
        actions.add(()->enter(false));
        labels.add(t("Guest mode · apps only","מצב אורח · אפליקציות בלבד"));
        actions.add(()->enter(true));
        boolean secured=ProfileAccess.protectedProfile(host,scope);
        labels.add(secured?t("Remove this profile’s PIN","הסרת הקוד של הפרופיל"):t("Set a local profile PIN","הגדרת קוד לפרופיל מקומי"));
        actions.add(secured?()->authenticate(scope,name,true,()->{
            forget();
            toast(t("PIN removed","הקוד הוסר"));
        }):this::explainPin);
        List<String> removable=LocalProfiles.names(host);
        removable.remove("Home");
        removable.remove(name);
        if (!removable.isEmpty()) {
            labels.add(t("Remove another profile from the picker","הסרת פרופיל אחר מרשימת הבחירה"));
            actions.add(()->choose(t("Remove from picker","הסרה מרשימת הבחירה"),removable,n->archive(n,true)));
        }
        List<String> removed=LocalProfiles.removed(host);
        if (!removed.isEmpty()) {
            labels.add(t("Restore a removed profile","שחזור פרופיל שהוסר"));
            actions.add(()->choose(t("Restore profile","שחזור פרופיל"),removed,n->archive(n,false)));
        }
        choose(t("Privacy and guests","פרטיות ואורחים"),labels,label->actions.get(labels.indexOf(label)).run());
    }

    private void archive(String selected,boolean remove) {
        String target=LocalProfiles.scope(host,selected);
        if (target==null || target.isEmpty() || target.equals(scope)) return;
        Runnable commit=()->{
            if (!live() || !LocalProfiles.archive(host,selected,remove)) {
                toast(t("Could not update the profile list","עדכון רשימת הפרופילים נכשל"));
                return;
            }
            toast(remove?t("Profile removed. Restore it in Privacy and guests.","הפרופיל הוסר. ניתן לשחזר אותו בפרטיות ואורחים.")
                    :t("Profile restored","הפרופיל שוחזר"));
        };
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle(selected).setMessage(
                remove?t("Remove this profile from the picker? Its files, PIN and profile slot stay on this TV for recovery.",
                        "להסיר את הפרופיל מהרשימה? הקבצים, הקוד ומקום הפרופיל יישמרו בטלוויזיה לשחזור.")
                        :t("Restore this profile to the picker?","להחזיר את הפרופיל לרשימת הבחירה?"))
                .setNegativeButton(t("Cancel","ביטול"),null)
                .setPositiveButton(remove?t("Remove","הסרה"):t("Restore","שחזור"),(d,w)->{
                    if (ProfileAccess.protectedProfile(host,target)) authenticate(target,selected,false,commit);
                    else commit.run();
                }).show();
        style.accept(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void explainPin() {
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle(t("Local profile PIN","קוד לפרופיל מקומי"))
                .setMessage(t("A PIN is required after locking, switching profiles or restarting the launcher process. It protects the Nocturne profile only. Android and apps keep their own access. Keep the PIN safe. There is no PIN reset or exported copy.",
                        "הקוד נדרש לאחר נעילה, החלפת פרופיל או הפעלה מחדש של תהליך המשגר. הוא מגן רק על הפרופיל ב־Nocturne. חשבונות Android ואפליקציות נשארים זמינים. שמרו את הקוד. אין איפוס קוד והוא אינו כלול בגיבוי."))
                .setNegativeButton(t("Cancel","ביטול"),null)
                .setPositiveButton(t("Continue","המשך"),(d,w)->code(t("Choose 4–8 digits","בחירת 4–8 ספרות"),first->
                        code(t("Enter the PIN again","הקלידו שוב את הקוד"),second->{
                            if (!first.equals(second)) {
                                toast(t("The PINs do not match","הקודים אינם תואמים"));
                                return;
                            }
                            perform(scope,second,1,()->{
                                flags().edit().putBoolean("he"+scope,he).apply();
                                openScope=scope;
                                toast(t("PIN saved. Use Privacy mode to lock now.","הקוד נשמר. לנעילה עכשיו בחרו במצב פרטיות."));
                            });
                        }))).show();
        style.accept(dialog);
    }
    private void authenticate(String target,String title,boolean remove,Runnable success) {
        if (busy || !live()) return;
        long wait=ProfileAccess.remainingMillis(host,target);
        if (wait>0) { cooldown(wait); return; }
        code(t("PIN for ","קוד עבור ")+title,pin->perform(target,pin,remove?2:0,success));
    }
    private void cooldown(long wait) {
        toast(t("Try again in ","נסו שוב בעוד ")+((wait+999)/1000)+t(" seconds"," שניות"));
    }
    private void perform(String target,String pin,int operation,Runnable success) {
        if (busy || !live()) return;
        busy=true;
        AlertDialog working=new AlertDialog.Builder(host).setMessage(t("Checking PIN…","בדיקת הקוד…")).setCancelable(false).show();
        style.accept(working);
        progress=working;
        int generation=pauseGeneration;
        worker.execute(()->{
            boolean accepted;
            try {
                accepted=operation==1?ProfileAccess.create(host,target,pin):operation==2?
                        ProfileAccess.remove(host,target,pin):ProfileAccess.verify(host,target,pin);
            } catch (RuntimeException unavailable) { accepted=false; }
            boolean ok=accepted;
            host.runOnUiThread(()->{
                busy=false;
                if (host.isDestroyed()) return;
                working.dismiss();
                progress=null;
                if (!live()) return;
                if (ok && operation==0) {
                    afterFocus(generation,success,8);
                } else if (ok) success.run();
                else {
                    long delay=ProfileAccess.remainingMillis(host,target);
                    if (delay>0) cooldown(delay);
                    else toast(t("PIN not accepted. No changes made.","הקוד לא התקבל. לא בוצעו שינויים."));
                }
            });
        });
    }

    private void afterFocus(int generation,Runnable success,int attempts) {
        if (pauseGeneration!=generation || !live()) return;
        if (host.hasWindowFocus()) { success.run(); return; }
        if (attempts>0) host.getWindow().getDecorView().postDelayed(()->afterFocus(generation,success,attempts-1),60);
    }
    private void code(String heading,Consumer<String> submit) {
        if (!live() || busy) return;
        LinearLayout panel=column();
        panel.setPadding(dp(22),dp(16),dp(22),dp(18));
        panel.addView(label(heading,19,true));
        TextView mask=label("—",23,true);
        mask.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        panel.addView(mask,new LinearLayout.LayoutParams(-1,dp(44)));
        GridLayout pad=new GridLayout(host);
        pad.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        pad.setColumnCount(3);
        panel.addView(pad);
        AlertDialog dialog=new AlertDialog.Builder(host).setView(panel).create();
        StringBuilder digits=new StringBuilder();
        TextView[] keys=new TextView[12];
        String[] captions={"1","2","3","4","5","6","7","8","9","⌫","0",t("OK","אישור")};
        for (int i=0;i<keys.length;i++) {
            int slot=i;
            TextView key=button(captions[i],()->{
                if (slot==11) {
                    if (digits.length()<4) { toast(t("Use 4–8 digits","הזינו 4–8 ספרות")); return; }
                    String value=digits.toString();
                    dialog.dismiss();
                    submit.accept(value);
                    return;
                }
                if (slot==9) {
                    if (digits.length()>0) digits.deleteCharAt(digits.length()-1);
                } else if (digits.length()<8) digits.append(captions[slot]);
                mask.setText(digits.length()==0?"—":TextUtils.join("  ",Collections.nCopies(digits.length(),"●")));
                mask.setContentDescription(digits.length()+t(" digits"," ספרות"));
            });
            if (slot==9) key.setContentDescription(t("Delete digit","מחיקת ספרה"));
            keys[i]=key;
            GridLayout.LayoutParams size=new GridLayout.LayoutParams();
            size.width=dp(90); size.height=dp(47); size.setMargins(dp(3),dp(3),dp(3),dp(3));
            pad.addView(key,size);
        }
        dialog.setOnKeyListener((d,key,event)->{
            int slot;
            if (key>=KeyEvent.KEYCODE_0 && key<=KeyEvent.KEYCODE_9) slot=key==KeyEvent.KEYCODE_0?10:key-KeyEvent.KEYCODE_1;
            else if (key==KeyEvent.KEYCODE_DEL) slot=9;
            else return false;
            if (event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0) keys[slot].performClick();
            return true;
        });
        pinDialog=dialog;
        dialog.setOnDismissListener(d->{ digits.setLength(0); if (pinDialog==dialog) pinDialog=null; });
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        style.accept(dialog);
        dialog.getWindow().setLayout(dp(350),-2);
        keys[4].requestFocus();
    }

    void show() {
        boolean guest="guest".equals(flags().getAll().get("mode"+scope));
        LinearLayout root=column();
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff142d43,0xff101827,0xff1b1933}));
        root.setPadding(dp(36),dp(22),dp(36),dp(22));
        root.setGravity(Gravity.CENTER);
        root.addView(label(guest?t("Guest mode","מצב אורח"):t("Private Home","מסך בית פרטי"),29,true));
        TextView message=label(guest?t("Nocturne won’t save launches. Apps and Android accounts stay shared.",
                "Nocturne לא תשמור הפעלות. האפליקציות וחשבונות Android משותפים."):
                t("Your Home, widgets and notifications are hidden.","מסך הבית, הווידג׳טים וההתראות מוסתרים."),15,false);
        message.setTextColor(0xffc1d4e9);
        message.setPadding(0,dp(6),0,dp(16));
        root.addView(message);
        LinearLayout row=new LinearLayout(host);
        row.setGravity(Gravity.CENTER);
        backTarget=button(guest?t("End guest mode","סיום מצב אורח"):t("Return to profile","חזרה לפרופיל"),()->select(name));
        row.addView(backTarget);
        row.addView(button(t("Switch profile","החלפת פרופיל"),()->choose(t("Profiles","פרופילים"),LocalProfiles.names(host),this::select)));
        if (!guest) row.addView(button(t("Guest apps","אפליקציות לאורחים"),()->enter(true)));
        root.addView(row);
        if (guest) {
            ScrollView scroll=new ScrollView(host);
            scroll.setPadding(0,dp(16),0,0);
            GridLayout apps=new GridLayout(host);
            int columns=Math.max(2,Math.min(6,(host.getResources().getConfiguration().screenWidthDp-72)/150));
            apps.setColumnCount(columns);
            apps.setPadding(dp(4),dp(4),dp(4),dp(4));
            scroll.addView(apps);
            root.addView(scroll,new LinearLayout.LayoutParams(-2,0,1));
            worker.execute(()->loadApps(apps,columns));
        }
        host.setContentView(root);
        backTarget.requestFocus();
    }

    void back() { if (backTarget!=null) backTarget.requestFocus(); }

    private void loadApps(GridLayout grid,int columns) {
        PackageManager pm=host.getPackageManager();
        Map<String,ResolveInfo> found=new LinkedHashMap<>();
        for (String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo info:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category),0)) {
                if (info.activityInfo==null || !info.activityInfo.enabled || !info.activityInfo.exported
                        || host.getPackageName().equals(info.activityInfo.packageName)) continue;
                found.putIfAbsent(info.activityInfo.packageName,info);
            }
        }
        List<ResolveInfo> entries=new ArrayList<>(found.values());
        Collections.sort(entries,new ResolveInfo.DisplayNameComparator(pm));
        int width=Math.max(102,(host.getResources().getConfiguration().screenWidthDp-88)/columns-10);
        for (ResolveInfo app:entries) {
            if (Thread.currentThread().isInterrupted()) return;
            try {
                ComponentName target=new ComponentName(app.activityInfo.packageName,app.activityInfo.name);
                String text=app.loadLabel(pm).toString();
                android.graphics.drawable.Drawable icon=app.loadIcon(pm);
                host.runOnUiThread(()->{
                    if (!live()) return;
                    LinearLayout tile=column();
                    tile.setFocusable(true);
                    tile.setBackground(surface());
                    tile.setContentDescription(text);
                    ImageView image=new ImageView(host); image.setImageDrawable(icon);
                    tile.addView(image,new LinearLayout.LayoutParams(dp(39),dp(39)));
                    TextView title=label(text,13,true);
                    title.setPadding(dp(5),dp(5),dp(5),0);
                    title.setMaxLines(1);
                    title.setEllipsize(TextUtils.TruncateAt.END);
                    tile.addView(title);
                    tile.setOnClickListener(v->{
                        try { host.startActivity(new Intent(Intent.ACTION_MAIN).setComponent(target)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)); }
                        catch (RuntimeException unavailable) { toast(t("App unavailable","האפליקציה אינה זמינה")); }
                    });
                    GridLayout.LayoutParams size=new GridLayout.LayoutParams();
                    size.width=dp(width); size.height=dp(93); size.setMargins(dp(4),dp(4),dp(4),dp(4));
                    grid.addView(tile,size);
                });
            } catch (RuntimeException disappeared) { /* Package list changed during loading. */ }
        }
    }
    private LinearLayout column() {
        LinearLayout result=new LinearLayout(host);
        result.setLayoutDirection(he?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        result.setOrientation(LinearLayout.VERTICAL);
        result.setGravity(Gravity.CENTER);
        return result;
    }
    private TextView label(String title,int size,boolean bold) {
        TextView text=new TextView(host);
        text.setText(title);
        text.setTextSize(size);
        text.setTextColor(Color.WHITE);
        text.setGravity(Gravity.CENTER);
        text.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        return text;
    }
    private TextView button(String title,Runnable action) {
        TextView text=label(title,15,true);
        text.setPadding(dp(17),dp(12),dp(17),dp(12));
        text.setFocusable(true);
        text.setBackground(surface());
        text.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,-2);
        size.setMargins(dp(4),0,dp(4),0);
        text.setLayoutParams(size);
        return text;
    }
    private StateListDrawable surface() {
        StateListDrawable states=new StateListDrawable();
        for (boolean focused:new boolean[]{true,false}) {
            GradientDrawable shape=new GradientDrawable();
            shape.setColor(focused?0xff365b7b:0xaa223349);
            shape.setCornerRadius(dp(15));
            shape.setStroke(dp(focused?2:1),focused?0xffcbeaff:0x4481a5cc);
            states.addState(focused?new int[]{android.R.attr.state_focused}:new int[0],shape);
        }
        return states;
    }
}
