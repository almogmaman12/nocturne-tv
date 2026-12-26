package com.almog.nocturnetv;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Opens an in-memory catalog of launcher actions and persists only pinned command IDs. */
final class CommandPalette {
    static final class Item {
        final String id, category, label, index;
        final Runnable action;

        Item(String id, String category, String label, Runnable action) {
            this(id,category,label,"",action);
        }

        Item(String id,String category,String label,String aliases,Runnable action) {
            this.id = id;
            this.category = category;
            this.label = label;
            index = CommandSearch.fold(label + " " + category + " " + aliases);
            this.action = action;
        }
    }

    private static final int INK = 0xff121c2c;
    private static final int TEXT = 0xfff5f8fe;
    private static final int MUTED = 0xffb6c5d9;
    private static final String PINS = "pinned";
    private final Activity activity;
    private final boolean rtl;
    private final int accent;
    private final List<Item> commands;
    private final SharedPreferences preferences;
    private final Set<String> pinned;
    private final Dialog dialog;
    private final LinearLayout results;
    private final EditText search;
    private final ScrollView scroll;
    private final Map<String, View> controls = new LinkedHashMap<>();

    static void show(Activity activity, boolean rtl, int accent, List<Item> commands) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        new CommandPalette(activity, rtl, accent, commands).show();
    }

    private CommandPalette(Activity activity, boolean rtl, int accent, List<Item> commands) {
        this.activity = activity;
        this.rtl = rtl;
        this.accent = accent | 0xff000000;
        this.commands = new ArrayList<>(commands);
        preferences = activity.getSharedPreferences("lucent_commands" + LocalProfiles.suffix(activity),
                Context.MODE_PRIVATE);
        Set<String> stored;
        try { stored = preferences.getStringSet(PINS, null); }
        catch (ClassCastException invalid) { stored = null; }
        pinned = stored == null ? new HashSet<>() : new HashSet<>(stored);

        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout panel = vertical();
        panel.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        panel.setPadding(dp(24), dp(18), dp(24), dp(18));
        GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff22334b, INK, 0xff142234});
        surface.setCornerRadius(dp(28));
        surface.setStroke(dp(1), blend(accent, INK, .45f));
        panel.setBackground(surface);

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(t("Command palette","לוח פקודות"), 26, TEXT);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = button(t("Close","סגירה"));
        close.setOnClickListener(v -> dialog.dismiss());
        header.addView(close, new LinearLayout.LayoutParams(-2, dp(44)));
        panel.addView(header, new LinearLayout.LayoutParams(-1, -2));

        search = new EditText(activity);
        search.setSingleLine(true);
        search.setHint(t("Find a command, widget, setting or routine","חיפוש פקודות, רכיבים, הגדרות ושגרות"));
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setTextSize(16);
        search.setPaddingRelative(dp(14), 0, dp(14), 0);
        StateListDrawable searchPlate = new StateListDrawable();
        searchPlate.addState(new int[]{android.R.attr.state_focused}, shape(INK, accent));
        searchPlate.addState(new int[]{}, shape(0xff24354b, 0xff42526a));
        search.setBackground(searchPlate);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            android.view.inputmethod.InputMethodManager ime = activity.getSystemService(
                    android.view.inputmethod.InputMethodManager.class);
            if (ime != null) ime.hideSoftInputFromWindow(search.getWindowToken(), 0);
            firstResult();
            return true;
        });
        LinearLayout.LayoutParams searchSize = new LinearLayout.LayoutParams(-1, dp(44));
        searchSize.topMargin = dp(12);
        searchSize.bottomMargin = dp(10);
        panel.addView(search, searchSize);

        scroll = new ScrollView(activity);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, dp(2), 0, dp(4));
        results = vertical();
        scroll.addView(results, new ScrollView.LayoutParams(-1, -2));
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        dialog.setContentView(panel);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(.53f);
        }
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { rebuild(null); }
            @Override public void afterTextChanged(android.text.Editable value) { }
        });
    }

    private void show() {
        rebuild(null);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            android.util.DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
            window.setLayout(Math.min(metrics.widthPixels - dp(36), dp(760)),
                    Math.min(metrics.heightPixels - dp(36), dp(560)));
        }
        firstResult();
    }

    private void firstResult() {
        if (controls.isEmpty()) search.requestFocus();
        else controls.values().iterator().next().requestFocus();
    }

    private void rebuild(String focusId) {
        results.removeAllViews();
        controls.clear();
        String query = CommandSearch.fold(search.getText().toString());
        String[] words = query.split(" ");
        Map<String, List<Item>> groups = new LinkedHashMap<>();
        List<Item> favorites = new ArrayList<>();
        for (Item item : commands) {
            if (query.isEmpty() && (item.id.startsWith("setting/") || item.id.startsWith("extension/")) && !pinned.contains(item.id)) continue;
            if (!CommandSearch.matches(item.index, words)) continue;
            if (pinned.contains(item.id)) favorites.add(item);
            else groups.computeIfAbsent(item.category, key -> new ArrayList<>()).add(item);
        }
        if (!favorites.isEmpty()) section(t("Pinned","מוצמדות"), favorites);
        for (Map.Entry<String,List<Item>> group : groups.entrySet()) section(group.getKey(), group.getValue());
        if (controls.isEmpty()) {
            String message = query.isEmpty() ? t("No commands available","אין פקודות זמינות")
                    : t("No matching commands","אין פקודות תואמות");
            TextView empty = label(message, 19, MUTED);
            empty.setGravity(Gravity.CENTER);
            results.addView(empty, new LinearLayout.LayoutParams(-1, dp(92)));
        }
        if (focusId == null) scroll.scrollTo(0, 0);
        View target = controls.get(focusId);
        if (target != null) target.requestFocus();
    }

    private void section(String category, List<Item> items) {
        TextView heading = label(category, 13, MUTED);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setPaddingRelative(dp(10), dp(6), dp(8), dp(5));
        results.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        for (Item item : items) addRow(item);
    }

    private void addRow(Item item) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        boolean saved = pinned.contains(item.id);
        TextView action = button(item.label);
        action.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        action.setOnClickListener(v -> {
            dialog.dismiss();
            item.action.run();
        });
        action.setOnLongClickListener(v -> { toggle(item); return true; });
        action.setOnKeyListener((v, key, event) -> {
            if (key != android.view.KeyEvent.KEYCODE_MENU || event.getAction() != android.view.KeyEvent.ACTION_UP)
                return false;
            toggle(item);
            return true;
        });
        action.setContentDescription(saved ? item.label + " · " + t("Pinned","מוצמדת") : item.label);
        controls.put(item.id, action);
        row.addView(action, new LinearLayout.LayoutParams(0, dp(45), 1));
        TextView pin = button(saved ? "★" : "☆");
        pin.setContentDescription((saved ? t("Unpin","ביטול הצמדה") : t("Pin","הצמדה")) + " · " + item.label);
        pin.setOnClickListener(v -> toggle(item));
        LinearLayout.LayoutParams pinSize = new LinearLayout.LayoutParams(dp(48), dp(45));
        pinSize.setMarginStart(dp(7));
        row.addView(pin, pinSize);
        LinearLayout.LayoutParams rowSize = new LinearLayout.LayoutParams(-1, -2);
        rowSize.bottomMargin = dp(5);
        results.addView(row, rowSize);
    }

    private void toggle(Item item) {
        if (!pinned.remove(item.id)) pinned.add(item.id);
        preferences.edit().putStringSet(PINS, new HashSet<>(pinned)).apply();
        rebuild(item.id);
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        view.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        return view;
    }

    private TextView button(String value) {
        TextView view = label(value, 17, TEXT);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setFocusable(true);
        view.setClickable(true);
        view.setPaddingRelative(dp(13), 0, dp(13), 0);
        view.setBackground(plate());
        view.setTextColor(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_focused}, new int[]{}}, new int[]{INK, TEXT}));
        return view;
    }

    private StateListDrawable plate() {
        StateListDrawable plate = new StateListDrawable();
        plate.addState(new int[]{android.R.attr.state_focused}, shape(blend(accent, TEXT, .65f), accent));
        plate.addState(new int[]{}, shape(0xff24354b, 0xff42526a));
        return plate;
    }

    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(13));
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private static int blend(int from, int to, float amount) {
        return Color.rgb(Math.round(Color.red(from) * (1 - amount) + Color.red(to) * amount),
                Math.round(Color.green(from) * (1 - amount) + Color.green(to) * amount),
                Math.round(Color.blue(from) * (1 - amount) + Color.blue(to) * amount));
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private int dp(int size) { return Math.round(activity.getResources().getDisplayMetrics().density * size); }
    private String t(String english, String hebrew) { return rtl ? hebrew : english; }
}
