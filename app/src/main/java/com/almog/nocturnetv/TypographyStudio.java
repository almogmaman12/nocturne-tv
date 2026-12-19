package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.Consumer;
import org.json.JSONException;
import org.json.JSONObject;

/** Profile-local text settings with a preview that stays separate until Apply. */
final class TypographyStudio {
    private static final String FAMILY = "lucentType";
    private static final String SCALE = "lucentTextScale";
    private static final String WEIGHT = "lucentTextWeight";
    private static final String CONTRAST = "lucentHighContrast";
    private static final String[] FAMILIES = {"system", "compact", "serif"};
    private static final String[] WEIGHTS = {"default", "medium", "bold"};
    private static final int[] SCALES = {90, 100, 110, 120};

    private final Activity activity;
    private final boolean rtl, light;
    private final int accent;
    private final Profile profile;
    private final Consumer<AlertDialog> style;
    private final Runnable applied;
    private final TextView sampleHeading, sampleDetail, fontRow, scaleRow, weightRow, contrastRow;
    private int familyIndex, scaleIndex, weightIndex;
    private boolean contrast;

    static void show(Activity activity, boolean rtl, boolean light, int accent, Profile profile,
                     Consumer<AlertDialog> style, Runnable applied) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        new TypographyStudio(activity, rtl, light, accent, profile, style, applied).open();
    }

    static boolean highContrast(Profile profile) {
        return profile != null && profile.enabled(CONTRAST, false);
    }

    static int contrastColor(boolean light) {
        return light ? 0xff101820 : 0xffffffff;
    }

    static void apply(TextView view, Profile profile, int sp, boolean prominent) {
        applyStyle(view, sp, prominent,
                profile.get(FAMILY, "system"), parseScale(profile), profile.get(WEIGHT, "default"));
    }

    static void applyWidget(TextView view, Profile profile, int sp, boolean prominent) {
        if (profile == null) {
            applyStyle(view, sp, prominent, "system", 100, "default");
            return;
        }
        // Widget text sits inside a fixed grid cell. Limit scaling to retain its content hierarchy.
        applyStyle(view, sp, prominent,
                profile.get(FAMILY, "system"), Math.min(110, parseScale(profile)), profile.get(WEIGHT, "default"));
    }

    private static void applyStyle(TextView view, int sp, boolean prominent, String family, int scale, String weight) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * scale / 100f);
        String androidFamily;
        if ("compact".equals(family)) androidFamily = "sans-serif-condensed";
        else if ("serif".equals(family) && sp >= 17) androidFamily = "serif";
        else if ("default".equals(weight)) androidFamily = prominent ? "sans-serif-medium" : "sans-serif";
        else androidFamily = "sans-serif";
        if ("medium".equals(weight) || "bold".equals(weight)) {
            int value = "bold".equals(weight) ? (prominent ? 750 : 650) : (prominent ? 650 : 500);
            view.setTypeface(Typeface.create(Typeface.create(androidFamily, Typeface.NORMAL), value, false));
        } else {
            boolean alternateFamily = "serif".equals(androidFamily) || "sans-serif-condensed".equals(androidFamily);
            view.setTypeface(Typeface.create(androidFamily, alternateFamily && prominent ? Typeface.BOLD : Typeface.NORMAL));
        }
    }

    private static int parseScale(Profile profile) {
        String value = profile.get(SCALE, "100");
        for (int percent : SCALES) if (Integer.toString(percent).equals(value)) return percent;
        return 100;
    }

    private static int indexOf(String[] options, String value) {
        for (int i = 0; i < options.length; i++) if (options[i].equals(value)) return i;
        return 0;
    }

    private TypographyStudio(Activity activity, boolean rtl, boolean light, int accent, Profile profile,
                             Consumer<AlertDialog> style, Runnable applied) {
        this.activity = activity;
        this.rtl = rtl;
        this.light = light;
        this.accent = accent;
        this.profile = profile;
        this.style = style;
        this.applied = applied;
        familyIndex = indexOf(FAMILIES, profile.get(FAMILY, "system"));
        weightIndex = indexOf(WEIGHTS, profile.get(WEIGHT, "default"));
        for (int i = 0; i < SCALES.length; i++) if (SCALES[i] == parseScale(profile)) scaleIndex = i;
        contrast = highContrast(profile);
        sampleHeading = label(t("Good evening", "ערב טוב"));
        sampleDetail = label(t("Here’s what’s on your home screen.", "מה מופיע במסך הבית שלכם."));
        fontRow = control(() -> familyIndex = next(familyIndex, FAMILIES.length));
        scaleRow = control(() -> scaleIndex = next(scaleIndex, SCALES.length));
        weightRow = control(() -> weightIndex = next(weightIndex, WEIGHTS.length));
        contrastRow = control(() -> contrast = !contrast);
    }

    private void open() {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        column.setPadding(dp(20), dp(10), dp(20), dp(4));
        LinearLayout preview = new LinearLayout(activity);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(dp(16), dp(8), dp(16), dp(9));
        preview.setBackground(shape(light ? 0xffe2eaf0 : 0xff202b3e, 16));
        preview.addView(sampleHeading);
        preview.addView(sampleDetail);
        column.addView(preview);
        for (TextView row : new TextView[]{fontRow, scaleRow, weightRow, contrastRow}) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(5);
            column.addView(row, params);
        }
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(column);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(t("Typography Studio", "סטודיו לטיפוגרפיה"))
                .setView(scroll)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("Apply", "החלה"), null).show();
        style.accept(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (save()) {
                dialog.dismiss();
                applied.run();
            }
        });
        update();
        fontRow.requestFocus();
    }

    private boolean save() {
        try {
            JSONObject current = new JSONObject(profile.json());
            current.put(FAMILY, FAMILIES[familyIndex]);
            current.put(SCALE, Integer.toString(SCALES[scaleIndex]));
            current.put(WEIGHT, WEIGHTS[weightIndex]);
            current.put(CONTRAST, contrast);
            profile.importJson(current.toString());
            return true;
        } catch (JSONException invalid) {
            Toast.makeText(activity, t("Unable to save text settings", "לא ניתן לשמור את הגדרות הטקסט"),
                    Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    private void update() {
        String[] families = {t("System", "מערכת"), t("Condensed", "צר"), t("Serif headings", "כותרות עם עיטורים")};
        String[] weights = {t("Standard", "רגיל"), t("Medium", "בינוני"), t("Bold", "מודגש")};
        fontRow.setText(t("Font", "גופן") + "  ·  " + families[familyIndex]);
        scaleRow.setText(t("Text size", "גודל טקסט") + "  ·  " + SCALES[scaleIndex] + "%");
        weightRow.setText(t("Weight", "משקל") + "  ·  " + weights[weightIndex]);
        contrastRow.setText(t("High contrast", "ניגודיות גבוהה") + "  ·  " + (contrast ? t("On", "פעיל") : t("Off", "כבוי")));
        applyStyle(sampleHeading, 24, true, FAMILIES[familyIndex], SCALES[scaleIndex], WEIGHTS[weightIndex]);
        applyStyle(sampleDetail, 15, false, FAMILIES[familyIndex], SCALES[scaleIndex], WEIGHTS[weightIndex]);
        sampleHeading.setTextColor(contrast ? contrastColor(light) : (light ? 0xff182730 : 0xffe7eef7));
        sampleDetail.setTextColor(contrast ? contrastColor(light) : (light ? 0xff50616d : 0xffadbed3));
    }

    private TextView label(String value) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        view.setMaxLines(2);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private TextView control(Runnable change) {
        TextView view = label("");
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        view.setTextColor(light ? 0xff17252e : 0xfff4f8fc);
        view.setMinHeight(dp(44));
        view.setPadding(dp(12), dp(5), dp(12), dp(5));
        StateListDrawable background = new StateListDrawable();
        GradientDrawable focus = shape(light ? 0xffcedde9 : 0xff314559, 10);
        focus.setStroke(dp(2), accent);
        background.addState(new int[]{android.R.attr.state_focused}, focus);
        background.addState(new int[0], shape(light ? 0xffeceff3 : 0xff233247, 10));
        view.setBackground(background);
        view.setFocusable(true);
        view.setOnClickListener(v -> {
            change.run();
            update();
        });
        return view;
    }

    private GradientDrawable shape(int fill, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private static int next(int current, int length) { return (current + 1) % length; }
    private int dp(int size) { return Math.round(size * activity.getResources().getDisplayMetrics().density); }
    private String t(String english, String hebrew) { return rtl ? hebrew : english; }
}
