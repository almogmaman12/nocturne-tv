package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Local installation and review screens. Applying a package always takes a separate action. */
final class ExtensionManager {
    private final Activity activity;
    private final boolean hebrew;
    private final ExtensionRegistry registry;
    private final Runnable importFile;
    private final Consumer<ExtensionRegistry.Package> apply;
    private final Consumer<AlertDialog> style;

    private ExtensionManager(Activity activity, boolean hebrew, Runnable importFile,
                             Consumer<ExtensionRegistry.Package> apply, Consumer<AlertDialog> style) {
        this.activity = activity;
        this.hebrew = hebrew;
        this.registry = new ExtensionRegistry(activity);
        this.importFile = importFile;
        this.apply = apply;
        this.style = style;
    }

    static void show(Activity a, boolean rtl, Runnable importFile, Consumer<ExtensionRegistry.Package> apply,
                     Consumer<AlertDialog> style) {
        new ExtensionManager(a, rtl, importFile, apply, style).showInstalled("");
    }

    static void importPackage(Activity a, boolean rtl, String json, Runnable onChanged, Consumer<AlertDialog> style) {
        ExtensionManager manager = new ExtensionManager(a, rtl, null, null, style);
        try { manager.review(ExtensionRegistry.parse(json), onChanged); }
        catch (JSONException invalid) {
            manager.message(manager.t("Unable to read extension",
                    "לא ניתן לקרוא את ההרחבה"), manager.t("Use a valid and compatible Horizon JSON package.",
                    "יש לבחור קובץ JSON תקין ותואם ל־Horizon."));
        }
    }

    private String t(String english, String hebrewText) { return hebrew ? hebrewText : english; }

    private void showInstalled(String filter) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        try {
            for (ExtensionRegistry.Package item : registry.list()) {
                String title = item.title(hebrew);
                String query = (title + " " + category(item.type) + " " + item.id).toLowerCase(Locale.ROOT);
                if (!query.contains(filter.toLowerCase(Locale.ROOT))) continue;
                labels.add(title + "   ·   " + category(item.type) + "   ·   "
                        + (item.enabled ? t("Enabled", "פעילה") : t("Disabled", "מושבתת")));
                actions.add(() -> installedDetails(item));
            }
        } catch (JSONException invalid) {
            diagnostics(true);
            return;
        }
        List<String> menu = new ArrayList<>();
        menu.add(t("Browse included examples", "עיון בדוגמאות הכלולות"));
        menu.add(t("Import or update from file", "ייבוא או עדכון מקובץ"));
        menu.add(filter.isEmpty() ? t("Search installed extensions", "חיפוש בהרחבות מותקנות")
                : t("Clear search", "ניקוי החיפוש"));
        menu.add(t("Extension diagnostics", "אבחון הרחבות"));
        menu.addAll(labels);
        show(new AlertDialog.Builder(activity)
                .setTitle(t("Horizon extensions", "הרחבות Horizon"))
                .setItems(menu.toArray(new String[0]), (dialog, index) -> {
                    switch (index) {
                        case 0: browse(); break;
                        case 1: importFile.run(); break;
                        case 2: if (filter.isEmpty()) search(); else showInstalled(""); break;
                        case 3: diagnostics(false); break;
                        default: actions.get(index - 4).run();
                    }
                }).setNegativeButton(t("Close", "סגירה"), null));
    }

    private void search() {
        EditText input = new EditText(activity);
        input.setLayoutDirection(hebrew ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        input.setSingleLine(true);
        input.setHint(t("Name, category or ID", "שם, קטגוריה או מזהה"));
        show(new AlertDialog.Builder(activity).setTitle(t("Find extension", "חיפוש הרחבה")).setView(input)
                .setPositiveButton(t("Search", "חיפוש"), (dialog, which) -> showInstalled(input.getText().toString().trim()))
                .setNegativeButton(t("Back", "חזרה"), (dialog, which) -> showInstalled("")));
    }

    private void browse() {
        final List<ExtensionRegistry.Package> samples;
        try { samples = ExtensionExamples.all(); }
        catch (JSONException invalid) {
            message(t("Examples unavailable", "הדוגמאות אינן זמינות"), t("Try importing from a file.", "אפשר לייבא הרחבה מקובץ."));
            return;
        }
        List<String> labels = new ArrayList<>();
        for (ExtensionRegistry.Package item : samples) labels.add(item.title(hebrew) + "   ·   " + category(item.type));
        show(new AlertDialog.Builder(activity).setTitle(t("Included examples", "דוגמאות כלולות"))
                .setItems(labels.toArray(new String[0]), (dialog, index) -> review(samples.get(index), () -> showInstalled("")))
                .setNegativeButton(t("Back", "חזרה"), (dialog, which) -> showInstalled("")));
    }

    private void review(ExtensionRegistry.Package item, Runnable onChanged) {
        String next = "search".equals(item.type)
                ? t("Enable it from the installed list to add its search phrases.",
                        "כדי להוסיף את ביטויי החיפוש, הפעילו את ההרחבה מרשימת המותקנות.")
                : t("Enable it from the installed list to use it.",
                        "כדי להשתמש בהרחבה, הפעילו אותה מרשימת המותקנות.");
        show(new AlertDialog.Builder(activity).setTitle(item.title(hebrew))
                .setView(detailsView(item, details(item) + "\n\n"
                        + t("Install or update this package?", "להתקין או לעדכן את ההרחבה?") + " " + next))
                .setPositiveButton(t("Install or update", "התקנה או עדכון"), (dialog, which) -> {
                    try {
                        if (registry.install(item)) {
                            Toast.makeText(activity, t("Extension saved", "ההרחבה נשמרה"), Toast.LENGTH_SHORT).show();
                            onChanged.run();
                        } else message(t("Extension could not be saved", "לא ניתן לשמור את ההרחבה"),
                                t("An equal or newer version may be installed, the type differs, or the list is full.",
                                        "ייתכן שכבר מותקנת גרסה שווה או חדשה יותר, שסוג ההרחבה שונה או שהרשימה מלאה."));
                    } catch (JSONException invalid) { writeError(); }
                }).setNegativeButton(t("Cancel", "ביטול"), null));
    }

    private void installedDetails(ExtensionRegistry.Package item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle(item.title(hebrew))
                .setView(detailsView(item, details(item)))
                .setNeutralButton(t("Manage", "ניהול"), (dialog, which) -> manage(item))
                .setNegativeButton(t("Back", "חזרה"), (dialog, which) -> showInstalled(""));
        if (!item.enabled)
            builder.setPositiveButton(t("Enable", "הפעלה"), (dialog, which) -> changeEnabled(item, true));
        else if ("integrations".equals(item.type))
            builder.setPositiveButton(t("Review shortcuts", "בדיקת קיצורים"), (dialog, which) -> apply.accept(item));
        else if (!"search".equals(item.type))
            builder.setPositiveButton(t("Apply", "החלה"), (dialog, which) -> apply.accept(item));
        show(builder);
    }

    private void manage(ExtensionRegistry.Package item) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (item.enabled) {
            labels.add(t("Disable", "השבתה"));
            actions.add(() -> changeEnabled(item, false));
        }
        try {
            ExtensionRegistry.Package update = ExtensionExamples.updateFor(item);
            if (update != null) {
                labels.add(t("Review included update · ", "בדיקת עדכון כלול · ") + update.version);
                actions.add(() -> review(update, () -> showInstalled("")));
            }
        } catch (JSONException invalid) { writeError(); return; }
        if (item.previousVersion() > 0) {
            labels.add(t("Roll back to version ", "חזרה לגרסה ") + item.previousVersion());
            actions.add(() -> confirmRollback(item));
        }
        labels.add(t("Remove", "הסרה"));
        actions.add(() -> confirmRemoval(item));
        show(new AlertDialog.Builder(activity).setTitle(item.title(hebrew))
                .setItems(labels.toArray(new String[0]), (dialog, index) -> actions.get(index).run())
                .setNegativeButton(t("Back", "חזרה"), (dialog, which) -> installedDetails(item)));
    }

    private void confirmRollback(ExtensionRegistry.Package item) {
        AlertDialog confirmation = new AlertDialog.Builder(activity)
                .setTitle(t("Restore package version ", "לשחזר את גרסת ההרחבה ") + item.previousVersion() + "?")
                .setMessage(t("This replaces the installed package. Home settings you already applied stay in place.",
                        "פעולה זו מחליפה את ההרחבה המותקנת. הגדרות שכבר הוחלו במסך הבית נשארות כפי שהן."))
                .setNegativeButton(t("Cancel", "ביטול"), (dialog, which) -> manage(item))
                .setPositiveButton(t("Restore", "שחזור"), (dialog, which) -> {
                    try {
                        if (registry.rollback(item.id, item.version)) showInstalled("");
                        else writeError();
                    } catch (JSONException invalid) { writeError(); }
                }).show();
        style.accept(confirmation);
        confirmation.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void diagnostics(boolean unreadable) {
        int available = registry.recoveryCount();
        String details;
        if (unreadable) {
            details = t("The installed extension list could not be read.", "לא ניתן לקרוא את רשימת ההרחבות המותקנות.");
        } else {
            try {
                List<ExtensionRegistry.Package> installed = registry.list();
                int enabled = 0, updates = 0, rollbacks = 0;
                for (ExtensionRegistry.Package item : installed) {
                    if (item.enabled) enabled++;
                    if (item.previousVersion() > 0) rollbacks++;
                    if (ExtensionExamples.updateFor(item) != null) updates++;
                }
                details = t("Installed · ", "מותקנות · ") + installed.size() + " / " + ExtensionRegistry.MAX_PACKAGES
                        + "\n" + t("Enabled · ", "פעילות · ") + enabled
                        + "\n" + t("Included updates available · ", "עדכונים כלולים זמינים · ") + updates
                        + "\n" + t("Packages with a previous version · ", "הרחבות עם גרסה קודמת · ") + rollbacks;
            } catch (JSONException invalid) { diagnostics(true); return; }
        }
        details += "\n\n" + (available < 0 ? t("No readable recovery copy", "אין עותק שחזור קריא")
                : t("Packages in the recovery copy · ", "הרחבות בעותק השחזור · ") + available);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(t("Extension diagnostics", "אבחון הרחבות")).setMessage(details)
                .setNegativeButton(t("Back", "חזרה"), unreadable ? null : (dialog, which) -> showInstalled(""));
        if (unreadable && available >= 0) builder.setPositiveButton(t("Review restore", "בדיקת שחזור"),
                (dialog, which) -> confirmRecovery(available));
        show(builder);
    }

    private void confirmRecovery(int count) {
        AlertDialog confirmation = new AlertDialog.Builder(activity)
                .setTitle(t("Restore the extension list?", "לשחזר את רשימת ההרחבות?"))
                .setMessage(t("Recover packages from the last readable list. Existing Home settings stay in place. Packages to restore · ",
                        "ההרחבות ישוחזרו מהרשימה הקריאה האחרונה. הגדרות מסך הבית נשארות כפי שהן. הרחבות לשחזור · ") + count)
                .setNegativeButton(t("Cancel", "ביטול"), (dialog, which) -> diagnostics(true))
                .setPositiveButton(t("Restore", "שחזור"), (dialog, which) -> {
                    try {
                        if (registry.recover()) showInstalled("");
                        else writeError();
                    } catch (JSONException invalid) { writeError(); }
                }).show();
        style.accept(confirmation);
        confirmation.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void changeEnabled(ExtensionRegistry.Package item, boolean enabled) {
        try {
            if (registry.enable(item.id, enabled)) showInstalled("");
            else writeError();
        } catch (JSONException invalid) { writeError(); }
    }

    private void confirmRemoval(ExtensionRegistry.Package item) {
        show(new AlertDialog.Builder(activity)
                .setTitle(t("Remove extension?", "להסיר את ההרחבה?")).setMessage(item.title(hebrew))
                .setNegativeButton(t("Cancel", "ביטול"), (dialog, which) -> installedDetails(item))
                .setPositiveButton(t("Remove", "הסרה"), (dialog, which) -> {
                    try {
                        if (registry.remove(item.id)) showInstalled("");
                        else writeError();
                    } catch (JSONException invalid) { writeError(); }
                }));
    }

    private String category(String type) {
        if ("theme".equals(type)) return t("Theme", "ערכת עיצוב");
        if ("ambient".equals(type)) return t("Ambient", "תצוגת אווירה");
        if ("space".equals(type)) return t("Space preset", "תבנית מרחב");
        if ("wallpapers".equals(type)) return t("Wallpaper collection", "אוסף טפטים");
        if ("controls".equals(type)) return t("Control Center preset", "תבנית מרכז הבקרה");
        if ("routine".equals(type)) return t("Routine template", "תבנית שגרה");
        if ("search".equals(type)) return t("Search provider", "ספק חיפוש");
        if ("integrations".equals(type)) return t("Integration shortcuts", "קיצורי שילובים");
        return t("Widget arrangement", "סידור רכיבים");
    }

    private View detailsView(ExtensionRegistry.Package item, String detail) {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPaddingRelative(dp(24), dp(8), dp(24), dp(8));
        if ("widgets".equals(item.type)) {
            View chart = new WidgetPreview(item);
            chart.setContentDescription(t("Widget positions in the Home grid", "מיקום הרכיבים ברשת מסך הבית"));
            content.addView(chart, new LinearLayout.LayoutParams(-1, dp(90)));
        }
        TextView text = new TextView(activity);
        text.setTextSize(16);
        text.setText(detail);
        text.setPadding(0, dp(10), 0, 0);
        content.addView(text, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(content);
        return scroll;
    }

    private int dp(int size) {
        return Math.round(size * activity.getResources().getDisplayMetrics().density);
    }

    private final class WidgetPreview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<HomeGrid.Cell> positions;
        private final int rows;

        WidgetPreview(ExtensionRegistry.Package item) {
            super(activity);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            JSONObject cells = item.payload.optJSONObject("cells");
            java.util.Map<String,HomeGrid.Cell> model = new java.util.LinkedHashMap<>();
            if (cells != null) for (java.util.Iterator<String> keys = cells.keys(); keys.hasNext();) {
                String key = keys.next();
                HomeGrid.Cell cell = HomeGrid.Cell.parse(cells.optString(key));
                if (cell != null) model.put(key, cell);
            }
            positions = new ArrayList<>(model.values());
            rows = HomeGrid.rows(model);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float unitX = getWidth() / (float) HomeGrid.COLUMNS;
            float unitY = getHeight() / (float) rows;
            paint.setColor(0xff222e42);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), dp(12), dp(12), paint);
            int gap = dp(2);
            for (HomeGrid.Cell cell : positions) {
                float x = (hebrew ? HomeGrid.COLUMNS - cell.x - cell.width : cell.x) * unitX;
                float y = cell.y * unitY;
                float right = x + cell.width * unitX;
                float bottom = y + cell.height * unitY;
                if (right - x <= gap * 2 || bottom - y <= gap * 2) continue;
                paint.setColor(0xff52738a);
                canvas.drawRoundRect(x + gap, y + gap, right - gap, bottom - gap, dp(6), dp(6), paint);
            }
        }
    }

    private String details(ExtensionRegistry.Package item) {
        String change;
        String capability = t("Capability on Apply", "הרשאה בעת החלה");
        switch (item.type) {
            case "theme": change = t("Change appearance in the current Space.", "שינוי העיצוב במרחב הנוכחי."); break;
            case "ambient": change = t("Change the Ambient style in the current Space.", "שינוי סגנון תצוגת האווירה במרחב הנוכחי."); break;
            case "space":
                SpacePreset preset = SpacePreset.valueOf(item.payload.optString("preset"));
                change = t("Create a new Space using the ", "יצירת מרחב חדש באמצעות התבנית ")
                        + t(preset.english, preset.hebrew) + ".";
                break;
            case "wallpapers":
                change = t("Choose a built-in wallpaper for the current Space.", "בחירת טפט מובנה למרחב הנוכחי.")
                        + "\n" + choices(item.payload.optJSONArray("wallpapers"), false)
                        + "\n" + t("Lighting · ", "תאורה · ") + wallpaperLabel(item.payload.optString("light"));
                break;
            case "controls":
                change = t("Replace the tile arrangement in the current Space. Only available tiles are applied.",
                        "החלפת סידור האריחים במרחב הנוכחי. יתווספו רק אריחים זמינים.")
                        + "\n" + choices(item.payload.optJSONArray("tiles"), true);
                break;
            case "routine":
                change = t("Review a new disabled manual routine in the editor before saving.",
                        "בדיקת שגרה ידנית חדשה ומושבתת בעורך לפני השמירה.")
                        + "\n" + routineLabels(item.payload.optJSONArray("steps"))
                        + conditionLabels(item.payload.optJSONObject("conditions"));
                break;
            case "search":
                capability = t("Capability when enabled", "הרשאה כשההרחבה פעילה");
                change = t("Add local search phrases for these launcher screens.",
                        "הוספת ביטויי חיפוש מקומיים למסכי המשגר הבאים.")
                        + "\n" + searchLabels(item);
                break;
            case "integrations":
                capability = t("Shortcuts available for review", "קיצורים זמינים לבדיקה");
                change = t("Review these built-in integration shortcuts and select one to continue.",
                        "בדקו את קיצורי השילובים המובנים ובחרו קיצור להמשך.")
                        + "\n" + integrationLabels(item);
                break;
            default: change = t("Add an arrangement of existing widgets to the layout library.",
                    "הוספת סידור של רכיבים קיימים לספריית הפריסות.");
        }
        return item.description(hebrew) + "\n\n" + category(item.type) + "   ·   "
                + t("Version ", "גרסה ") + item.version + "\n" + item.id
                + "\n" + t("Launcher build required · ", "גרסת משגר נדרשת · ") + item.minLauncherBuild + "\n\n"
                + capability + "\n" + change;
    }

    private String searchLabels(ExtensionRegistry.Package item) {
        List<String> labels = new ArrayList<>();
        try {
            for (ExtensionRegistry.SearchAlias alias : item.searchAliases())
                labels.add(alias.phrase(hebrew) + "  ·  " + alias.destination.title(hebrew));
        } catch (JSONException invalid) { return t("Preview unavailable", "תצוגה מקדימה אינה זמינה"); }
        return android.text.TextUtils.join("\n", labels);
    }

    private String integrationLabels(ExtensionRegistry.Package item) {
        List<String> labels = new ArrayList<>();
        try {
            for (ExtensionRegistry.IntegrationOperation operation : item.integrationOperations())
                labels.add(operation.title(hebrew));
        } catch (JSONException invalid) { return t("Preview unavailable", "תצוגה מקדימה אינה זמינה"); }
        return android.text.TextUtils.join("\n", labels);
    }

    private String conditionLabels(JSONObject conditions) {
        if (conditions == null) return "";
        List<String> labels = new ArrayList<>();
        if (conditions.has("network")) labels.add("available".equals(conditions.optString("network"))
                ? t("Network available", "הרשת זמינה") : t("Network unavailable", "הרשת אינה זמינה"));
        if (conditions.has("playback")) labels.add("playing".equals(conditions.optString("playback"))
                ? t("Media playing", "מדיה מתנגנת") : t("No media playing", "אין מדיה מתנגנת"));
        return "\n\n" + t("Conditions", "תנאים") + "\n" + android.text.TextUtils.join("\n", labels);
    }

    private String routineLabels(JSONArray steps) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < steps.length(); i++) {
            JSONObject step = steps.optJSONObject(i);
            String value = step.optString("value");
            labels.add("wallpaper".equals(step.optString("action"))
                    ? t("Wallpaper · ", "טפט · ") + wallpaperLabel(value)
                    : t("Ambient · ", "תצוגת אווירה · ") + ambientLabel(value));
        }
        return android.text.TextUtils.join("\n", labels);
    }

    private String ambientLabel(String value) {
        switch (value) {
            case "landscape": return t("Landscape", "נוף");
            case "black": return t("Night clock", "שעון לילה");
            case "glass": return t("Glass", "זכוכית");
            case "playing": return t("Now Playing", "מתנגן עכשיו");
            case "weather": return t("Weather", "מזג אוויר");
            case "calendar": return t("Calendar", "יומן");
            case "analog": return t("Analog clock", "שעון מחוגים");
            case "photos": return t("Space photo slideshow", "מצגת תמונות מהמרחבים");
            default: return value;
        }
    }

    private String choices(JSONArray values, boolean tiles) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < values.length(); i++) {
            String key = values.optString(i);
            labels.add(tiles ? tileLabel(key) : wallpaperLabel(key));
        }
        return android.text.TextUtils.join("  ·  ", labels);
    }

    private String wallpaperLabel(String key) {
        switch (key) {
            case "aurora": case "stillwater": return t("Stillwater", "אגם שקט");
            case "tideline": return t("Tideline", "קו גאות");
            case "obsidian": return t("Obsidian", "אובסידיאן");
            case "porcelain": return t("Porcelain", "חרסינה");
            case "dusk": return t("Dusk", "דמדומים");
            case "solid": return t("Solid", "אחיד");
            case "drift": return t("Drift", "זרימה");
            case "dawn": return t("Dawn", "שחר");
            case "moonlight": return t("Moonlight", "אור ירח");
            default: return t("Off", "כבויה");
        }
    }

    private String tileLabel(String key) {
        switch (key) {
            case "wifi": return t("Wi-Fi", "רשת אלחוטית");
            case "bluetooth": return t("Bluetooth", "בלוטות׳");
            case "display": return t("Display", "תצוגה");
            case "audio": return t("Audio", "שמע");
            case "network": return t("Network information", "מידע על הרשת");
            case "installed": return t("Installed apps", "אפליקציות מותקנות");
            case "ambient": return t("Ambient", "תצוגת אווירה");
            default: return key;
        }
    }

    private void writeError() {
        message(t("Unable to save extension", "לא ניתן לשמור את ההרחבה"),
                t("Check storage and try again.", "יש לבדוק את שטח האחסון ולנסות שוב."));
    }

    private void message(String title, String body) {
        show(new AlertDialog.Builder(activity).setTitle(title).setMessage(body)
                .setPositiveButton(t("Close", "סגירה"), null));
    }

    private void show(AlertDialog.Builder builder) { style.accept(builder.show()); }
}
