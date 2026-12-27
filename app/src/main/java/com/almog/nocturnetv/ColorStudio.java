package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.Consumer;
import org.json.JSONException;
import org.json.JSONObject;

/** A temporary color draft. The underlying Home is rendered on every explicit choice. */
final class ColorStudio {
    interface Host {
        void style(AlertDialog dialog);
        void prompt(String before,Consumer<String> change);
        void preview(JSONObject draft);
        void close(boolean saved);
        boolean canEdit();
    }
    private static final String[] SWATCHES={
        "#C9ECFF","#63B1FA","#4981ED","#A293F7","#D590D2","#F18FA3",
        "#FFBE85","#ECC265","#87CDA6","#36C5B0","#638DA4","#7B7287",
        "#FFF9EB","#DDE8F5","#9EADBF","#435775","#202B40","#0A1120"
    };
    private final Activity activity;
    private final Host host;
    private final Profile profile;
    private final boolean he;
    private final String scope;
    private final TextView[] rows=new TextView[7];
    private final String[] names;
    private final JSONObject draft;
    private AlertDialog dialog;
    private boolean saved;

    ColorStudio(Activity activity,Profile profile,boolean he,Host host) throws JSONException {
        this.activity=activity; this.profile=profile; this.he=he; this.host=host;
        scope=LocalSpaces.suffix(activity);
        draft=ThemeColors.read(profile);
        names=new String[]{t("Accent","צבע הדגשה"),t("Background","רקע"),t("Glass tint","גוון הזכוכית"),
                t("Text","טקסט"),t("Focus ring","מסגרת מיקוד"),t("Accent source","מקור צבע ההדגשה"),
                t("Ring width","עובי המסגרת")};
    }
    private String t(String en,String hebrew) { return he?hebrew:en; }
    private int dp(int value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
    private boolean live() {
        return !activity.isDestroyed() && !activity.isFinishing() && host.canEdit()
                && scope.equals(LocalSpaces.suffix(activity));
    }
    private GradientDrawable shape(int color,int edge,int corner) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(corner));
        if (edge!=0) d.setStroke(dp(2),edge);
        return d;
    }
    private TextView label(String value,int size,boolean bold) {
        TextView v=new TextView(activity);
        v.setTextSize(size); v.setTextColor(bold?0xfff3f8ff:0xffbecfe4); v.setText(value);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        return v;
    }
    private LinearLayout panel(boolean vertical) {
        LinearLayout p=new LinearLayout(activity);
        p.setLayoutDirection(he?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        p.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        return p;
    }
    private TextView button(LinearLayout p,String text,boolean half,Runnable click) {
        TextView v=label(text,14,true);
        v.setPaddingRelative(dp(11),dp(6),dp(11),dp(6)); v.setMinHeight(dp(33));
        v.setFocusable(true); v.setOnClickListener(view->{ if (live()) click.run(); });
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},shape(0xff345b7b,0xffc2e5ff,10));
        states.addState(new int[0],shape(0xa02b3b4f,0,10));
        v.setBackground(states);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(half?0:-1,-2,half?1:0);
        params.topMargin=dp(4);
        if (half) {params.setMarginStart(dp(2));params.setMarginEnd(dp(2));v.setGravity(Gravity.CENTER);}
        p.addView(v,params);
        return v;
    }
    private String[] modes() { return new String[]{t("Theme","ערכה"),t("Custom","אישי"),
            t("Wallpaper","טפט"),t("Playing album","אלבום מתנגן")}; }
    private String[] widths() { return new String[]{t("Regular","רגיל"),t("Fine","דק"),t("Bold","עבה")}; }

    void show() {
        if (!live()) return;
        LinearLayout main=panel(true);
        main.setBackground(shape(0xf7121f30,0,19));
        main.setPadding(dp(15),dp(13),dp(15),dp(15));
        main.addView(label(t("Colors and focus","צבעים ומיקוד"),21,true));
        TextView hint=label(t("Preview on Home. Text and focus adjust for contrast.",
                "תצוגה מקדימה בבית. הטקסט והמיקוד מותאמים לניגודיות."),12,false);
        hint.setPadding(0,dp(3),0,dp(5)); main.addView(hint);
        for (int i=0;i<rows.length;i++) {
            int index=i;
            rows[i]=button(main,"",false,()->{
                if (index<ThemeColors.HEX.length) swatches(index);
                else if (index==5) options(5,ThemeColors.MODE,ThemeColors.MODES,modes());
                else options(6,ThemeColors.WIDTH,ThemeColors.WIDTHS,widths());
            });
        }
        button(main,t("Reset colors and focus","איפוס צבעים ומיקוד"),false,()->{
            for (String key:ThemeColors.HEX) set(key,"");
            set(ThemeColors.MODE,"base"); set(ThemeColors.WIDTH,"normal");
            refresh();
        });
        LinearLayout actions=panel(false);
        button(actions,t("Cancel","ביטול"),true,()->dialog.dismiss());
        button(actions,t("Apply","החלה"),true,()->{
            try {
                JSONObject record=new JSONObject(profile.json());
                ThemeColors.copy(draft,record); profile.importJson(record.toString());
                if (profile.readOnly()) throw new JSONException("Read only");
                saved=true; dialog.dismiss();
            } catch (JSONException error) { toast(t("Could not save","לא ניתן לשמור")); }
        });
        main.addView(actions);
        ScrollView scroll=new ScrollView(activity); scroll.addView(main);
        dialog=new AlertDialog.Builder(activity).setView(scroll).create();
        dialog.setOnDismissListener(d->host.close(saved));
        dialog.show();
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        dialog.getWindow().setDimAmount(0);
        dialog.getWindow().setGravity((he?Gravity.RIGHT:Gravity.LEFT)|Gravity.CENTER_VERTICAL);
        dialog.getWindow().setLayout(dp(305),dp(Math.min(480,activity.getResources().getConfiguration().screenHeightDp-28)));
        rows[0].requestFocus(); refresh();
    }

    private void set(String key,String value) {
        try { draft.put(key,value); } catch (JSONException impossible) { throw new IllegalArgumentException(impossible); }
    }
    private void toast(String message) { Toast.makeText(activity,message,Toast.LENGTH_LONG).show(); }
    private void refresh() {
        if (!live()) return;
        for (int index=0;index<ThemeColors.HEX.length;index++) {
            String value=draft.optString(ThemeColors.HEX[index]);
            rows[index].setText(names[index]+"   ·   "+(value.isEmpty()?t("Auto","אוטומטי"):"\u200e"+value));
            GradientDrawable swatch=null;
            if (ThemePalette.validHex(value)) {
                swatch=shape(ThemePalette.parse(value),0x99ffffff,9);
                swatch.setBounds(0,0,dp(18),dp(18));
            }
            rows[index].setCompoundDrawablesRelative(null,null,swatch,null);
        }
        rows[5].setText(names[5]+"   ·   "+modes()[java.util.Arrays.asList(ThemeColors.MODES).indexOf(draft.optString(ThemeColors.MODE))]);
        rows[6].setText(names[6]+"   ·   "+widths()[java.util.Arrays.asList(ThemeColors.WIDTHS).indexOf(draft.optString(ThemeColors.WIDTH))]);
        host.preview(draft);
    }
    private void options(int index,String key,String[] values,String[] labels) {
        AlertDialog choice=new AlertDialog.Builder(activity).setTitle(names[index]).setItems(labels,(d,i)->{
            if (!live()) return;
            if ("custom".equals(values[i]) && draft.optString("accentHex").isEmpty()) {swatches(0);return;}
            if ("album".equals(values[i])) toast(t("Uses the theme accent when playback, artwork or access is unavailable.",
                    "צבע הערכה ישמש כשאין ניגון, עטיפה או הרשאה מתאימה."));
            set(key,values[i]);refresh();
        }).show();
        host.style(choice);
    }
    private void applyColor(int index,String value) {
        if (!live()) return;
        if (!value.isEmpty() && !ThemePalette.validHex(value)) {
            toast(t("Enter a color like #89CDEA","הזינו צבע לדוגמה ‎#89CDEA"));return;
        }
        set(ThemeColors.HEX[index],value.toUpperCase(java.util.Locale.ROOT));
        if (index==0) set(ThemeColors.MODE,value.isEmpty()?"base":"custom");
        refresh();
    }
    private void swatches(int index) {
        LinearLayout choices=panel(true);
        choices.setPadding(dp(16),dp(14),dp(16),dp(16));
        choices.setBackground(shape(0xff152236,0,19));
        choices.addView(label(names[index],20,true));
        AlertDialog picker=new AlertDialog.Builder(activity).setView(choices).create();
        LinearLayout line=null;
        TextView selected=null;
        for (int i=0;i<SWATCHES.length;i++) {
            if (i%6==0) {line=panel(false);choices.addView(line);}
            String hex=SWATCHES[i];
            int color=ThemePalette.parse(hex);
            TextView item=label("",18,true);
            item.setContentDescription(names[index]+" "+hex);
            item.setGravity(Gravity.CENTER);item.setFocusable(true);
            StateListDrawable fill=new StateListDrawable();
            fill.addState(new int[]{android.R.attr.state_focused},shape(color,0xffffffff,11));
            fill.addState(new int[0],shape(color,0,11));
            item.setTextColor(ThemePalette.readable(0xffffffff,color,4.5));
            item.setBackground(fill);
            item.setOnFocusChangeListener((v,focused)->item.setText(focused?"◆":""));
            item.setOnClickListener(v->{picker.dismiss();applyColor(index,hex);});
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(50),1);
            size.setMargins(dp(3),dp(4),dp(3),dp(3));line.addView(item,size);
            if (selected==null || hex.equalsIgnoreCase(draft.optString(ThemeColors.HEX[index]))) selected=item;
        }
        button(choices,t("Enter #RRGGBB","הזנת ‎#RRGGBB"),false,()->{
            picker.dismiss();
            host.prompt(draft.optString(ThemeColors.HEX[index]),value->applyColor(index,value));
        });
        button(choices,t("Automatic color","צבע אוטומטי"),false,()->{picker.dismiss();applyColor(index,"");});
        picker.show();
        picker.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        picker.getWindow().setLayout(dp(412),-2);
        if (selected!=null) selected.requestFocus();
    }
}
