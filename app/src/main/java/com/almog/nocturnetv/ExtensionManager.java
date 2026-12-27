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
    private final ExtensionOptions options;
    private final Runnable importFile;
    private final Consumer<ExtensionRegistry.Package> apply;
    private final Consumer<AlertDialog> style;

    private ExtensionManager(Activity activity, boolean hebrew, Runnable importFile,
                             Consumer<ExtensionRegistry.Package> apply, Consumer<AlertDialog> style) {
        this(activity,hebrew,importFile,apply,style,activity);
    }

    ExtensionManager(Activity activity,boolean hebrew,Runnable importFile,Consumer<ExtensionRegistry.Package> apply,
                     Consumer<AlertDialog> style,android.content.Context storage) {
        this.activity=activity;
        this.hebrew=hebrew;
        this.registry=new ExtensionRegistry(storage);
        this.options=new ExtensionOptions(storage);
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
        try {
            if (ExtensionDocument.isCatalog(json)) {
                manager.catalog(ExtensionDocument.catalog(json),onChanged,"","");
            } else manager.review(ExtensionRegistry.parse(json),onChanged);
        } catch (JSONException invalid) {
            String reason=invalid.getMessage()==null?"":invalid.getMessage();
            String detail=reason.contains("Compatibility")
                    ? manager.t("The manifest version or minimum launcher build is incompatible. Current build · ",
                            "גרסת המפרט או גרסת המשגר הנדרשת אינן תואמות. גרסה נוכחית · ")+ExtensionRegistry.ADAPTER_BUILD
                    : reason.contains("apability")
                    ? manager.t("This capability does not match a supported adapter.","ההרשאה המבוקשת אינה מתאימה למתאם נתמך.")
                    : reason.contains("Duplicate package")
                    ? manager.t("The catalog contains the same package twice.","הקטלוג כולל את אותה הרחבה פעמיים.")
                    : manager.t("Choose a valid Horizon JSON package or catalog up to 16 KiB.",
                            "בחרו הרחבה או קטלוג תקינים בפורמט JSON של Horizon בגודל עד 16 ק״ב.");
            manager.message(manager.t("Unable to read extension","לא ניתן לקרוא את ההרחבה"),detail);
        }
    }

    private String t(String english, String hebrewText) { return hebrew ? hebrewText : english; }

    void showInstalled(String filter) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        try {
            for (ExtensionRegistry.Package item : options.sorted(registry.list())) {
                String title = options.title(item,hebrew);
                String query = (title + " " +item.name+" "+item.nameHe+" "+ category(item.type) + " " + item.id).toLowerCase(Locale.ROOT);
                if (!query.contains(filter.toLowerCase(Locale.ROOT))) continue;
                labels.add((options.pinned(item.id)?"★  ":"")+title + "   ·   " + category(item.type) + "   ·   "
                        + (!options.allowed(item.id)?t("Blocked here","חסומה כאן"):item.enabled ? t("Enabled", "פעילה") : t("Disabled", "מושבתת")));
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
        menu.add(t("Check for updates","בדיקת עדכונים"));
        menu.addAll(labels);
        show(new AlertDialog.Builder(activity)
                .setTitle(t("Horizon extensions", "הרחבות Horizon"))
                .setItems(menu.toArray(new String[0]), (dialog, index) -> {
                    switch (index) {
                        case 0: browse(); break;
                        case 1: importFile.run(); break;
                        case 2: if (filter.isEmpty()) search(); else showInstalled(""); break;
                        case 3: diagnostics(false); break;
                        case 4: checkUpdates(); break;
                        default: actions.get(index - 5).run();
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
        try { catalog(ExtensionExamples.all(),()->showInstalled(""),"",""); }
        catch (JSONException invalid) { writeError(); }
    }

    private void catalog(List<ExtensionRegistry.Package> packages,Runnable done,String query,String type) {
        if (!options.live()) return;
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        java.util.Map<String,ExtensionRegistry.Package> installed=new java.util.HashMap<>();
        try { for (ExtensionRegistry.Package item:registry.list()) installed.put(item.id,item); }
        catch (JSONException invalid) { diagnostics(true);return; }
        labels.add(query.isEmpty()?t("Search catalog","חיפוש בקטלוג"):t("Clear search","ניקוי החיפוש")+"  ·  "+query);
        actions.add(()->{
            if (!query.isEmpty()) {catalog(packages,done,"",type);return;}
            EditText input=new EditText(activity);
            input.setSingleLine(true);input.setHint(t("Name, category or ID","שם, קטגוריה או מזהה"));
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(64)});
            show(new AlertDialog.Builder(activity).setTitle(t("Search catalog","חיפוש בקטלוג")).setView(input)
                    .setPositiveButton(t("Search","חיפוש"),(d,w)->catalog(packages,done,input.getText().toString().trim(),type))
                    .setNegativeButton(t("Cancel","ביטול"),(d,w)->catalog(packages,done,query,type)));
        });
        labels.add(t("Category","קטגוריה")+"  ·  "+(type.isEmpty()?t("All","הכול"):category(type)));
        actions.add(()->{
            List<String> types=new ArrayList<>(),names=new ArrayList<>();
            types.add("");names.add(t("All categories","כל הקטגוריות"));
            for (ExtensionRegistry.Package item:packages) if (!types.contains(item.type)) {
                types.add(item.type);names.add(category(item.type));
            }
            show(new AlertDialog.Builder(activity).setTitle(t("Categories","קטגוריות"))
                    .setItems(names.toArray(new String[0]),(d,i)->catalog(packages,done,query,types.get(i)))
                    .setNegativeButton(t("Back","חזרה"),(d,w)->catalog(packages,done,query,type)));
        });
        for (ExtensionRegistry.Package item:packages) {
            if (!type.isEmpty() && !type.equals(item.type)) continue;
            if (!query.isEmpty() && !CommandSearch.matches(CommandSearch.fold(item.id+" "+item.name+" "+item.nameHe+" "+category(item.type)
                    +" "+item.description(hebrew)),CommandSearch.fold(query).split(" "))) continue;
            ExtensionRegistry.Package prior=installed.get(item.id);
            boolean newer=prior!=null && prior.type.equals(item.type) && prior.version<item.version;
            String state=prior==null?"":newer?t("Update","עדכון"):prior.type.equals(item.type)?
                    t("Installed","מותקנת"):t("ID conflict","מזהה תפוס");
            labels.add(item.title(hebrew)+"   ·   "+category(item.type)+(state.isEmpty()?"":"   ·   "+state));
            actions.add(()->{
                if (prior==null || newer) review(item,()->catalog(packages,done,query,type));
                else show(new AlertDialog.Builder(activity).setTitle(item.title(hebrew))
                        .setView(detailsView(item,details(item)+"\n\n"+state+"   ·   v"+prior.version))
                        .setNegativeButton(t("Back","חזרה"),(d,w)->catalog(packages,done,query,type)));
            });
        }
        String title=t("Offline catalog","קטלוג מקומי")+"   ·   "+(actions.size()-2)+" / "+packages.size();
        show(new AlertDialog.Builder(activity).setTitle(title).setItems(labels.toArray(new String[0]),
                (dialog,index)->actions.get(index).run()).setNegativeButton(t("Installed","מותקנות"),(d,w)->done.run()));
    }

    private void checkUpdates() {
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        try {
            for (ExtensionRegistry.Package item:registry.list()) {
                ExtensionRegistry.Package next=ExtensionExamples.updateFor(item);
                if (next==null) continue;
                labels.add(item.title(hebrew)+"    v"+item.version+" → v"+next.version);
                actions.add(()->review(next,this::checkUpdates));
            }
        } catch (JSONException invalid) { writeError(); return; }
        labels.add(t("Check a package or catalog file","בדיקת קובץ הרחבה או קטלוג"));
        actions.add(importFile);
        show(new AlertDialog.Builder(activity).setTitle(t("Included updates","עדכונים כלולים")+"   ·   "+(actions.size()-1))
                .setItems(labels.toArray(new String[0]),(d,i)->actions.get(i).run())
                .setNegativeButton(t("Back","חזרה"),(d,w)->showInstalled("")));
    }

    private void settings(ExtensionRegistry.Package item) {
        if (ExtensionDocument.current(registry,item)==null || !options.live()) { writeError(); return; }
        boolean pinned=options.pinned(item.id),allowed=options.allowed(item.id);
        String[] labels={
            pinned?t("Unpin from top","ביטול הצמדה"):t("Pin to top","הצמדה לראש הרשימה"),
            allowed?t("Block actions in this Space","חסימת פעולות במרחב הזה"):t("Allow actions in this Space","מתן אפשרות לפעול במרחב הזה"),
            t("Local display name","שם תצוגה מקומי")
        };
        show(new AlertDialog.Builder(activity).setTitle(options.title(item,hebrew)).setItems(labels,(d,i)->{
            if (i==2) {
                EditText name=new EditText(activity);
                name.setSingleLine(true);
                name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
                name.setHint(t("Leave empty for original","השאירו ריק לשם המקורי"));
                String current=options.title(item,hebrew);
                if (!current.equals(item.title(hebrew))) name.setText(current);
                show(new AlertDialog.Builder(activity).setTitle(labels[i]).setView(name)
                        .setPositiveButton(t("Save","שמירה"),(a,w)->configure(item,"name",name.getText().toString()))
                        .setNegativeButton(t("Cancel","ביטול"),(a,w)->settings(item)));
            } else configure(item,i==0?"pin":"block",(i==0?!pinned:allowed)?"on":"off");
        }).setNegativeButton(t("Back","חזרה"),(d,w)->manage(item)));
    }

    private void configure(ExtensionRegistry.Package item,String key,String value) {
        if (options.configure(registry,item,key,value)) showInstalled(""); else writeError();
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
                        if (options.live() && registry.install(item)) {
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
        if (!options.allowed(item.id))
            builder.setPositiveButton(t("Space settings","הגדרות מרחב"),(d,w)->settings(item));
        else if (!item.enabled)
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
        labels.add(t("Extension settings","הגדרות ההרחבה"));
        actions.add(()->settings(item));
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
                        if (options.live() && ExtensionDocument.current(registry,item)!=null && registry.rollback(item.id, item.version)) showInstalled("");
                        else writeError();
                    } catch (JSONException invalid) { writeError(); }
                }).show();
        style.accept(confirmation);
        confirmation.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void diagnostics(boolean unreadable) {
        ExtensionRegistry.Diagnostics report=registry.diagnostics();
        int available = report.snapshotCount;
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
        if (unreadable && report.repairAvailable) {
            builder.setPositiveButton(t("Review repair","בדיקת תיקון"),(dialog,which)->confirmRecovery(report));
        } else if (unreadable) {
            builder.setMessage(details+"\n\n"+(report.archiveLimitReached
                    ? t("The four retained copies are full. The current list was left intact.",
                        "כל ארבעת מקומות השמירה מלאים. הרשימה הקיימת נשמרה ללא שינוי.")
                    : report.originalTooLarge?t("This list exceeds the safe archive limit. The original is unchanged.",
                        "הרשימה חורגת ממגבלת הגיבוי הבטוח. המקור לא שונה.")
                    : t("No safe repair is available. The original is unchanged.",
                        "אין אפשרות לתיקון בטוח. המקור לא שונה.")));
        }
        show(builder);
    }

    private void confirmRecovery(ExtensionRegistry.Diagnostics report) {
        String explanation=report.usesSnapshot
                ? t("Recover the previous readable list. Restored extensions will be disabled.",
                    "שחזור הרשימה הקריאה הקודמת. ההרחבות המשוחזרות יושבתו.")
                : t("Keep valid packages and their current states. Omit unreadable packages and damaged rollback data.",
                    "שמירת הרחבות תקינות ומצבן הנוכחי. הרחבות לא קריאות ונתוני גרסה פגומים יושמטו.");
        String summary=explanation+"\n\n"+t("Packages after repair · ","הרחבות לאחר התיקון · ")+report.retainedCount
                +"\n"+t("Unreadable entries · ","רשומות לא קריאות · ")+report.invalidRows
                +"\n"+t("Damaged previous versions · ","גרסאות קודמות פגומות · ")+report.invalidRollbacks
                +"\n\n"+t("Keep the original list in private storage. Home settings are unchanged.",
                        "הרשימה המקורית תישמר באחסון הפרטי. הגדרות הבית יישארו ללא שינוי.");
        AlertDialog confirmation=new AlertDialog.Builder(activity)
                .setTitle(t("Repair the extension list?","לתקן את רשימת ההרחבות?")).setMessage(summary)
                .setNegativeButton(t("Cancel","ביטול"),(dialog,which)->diagnostics(true))
                .setPositiveButton(t("Repair","תיקון"),(dialog,which)->{
                    try {
                        if (options.live() && registry.repair(report)) {
                            if (apply!=null) showInstalled("");
                            else message(t("Repair complete","התיקון הסתיים"),t("Reopen Extensions to review the list.",
                                    "פתחו שוב את ההרחבות כדי לעיין ברשימה."));
                        } else writeError();
                    } catch (JSONException invalid) { writeError(); }
                }).show();
        style.accept(confirmation);
        confirmation.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void changeEnabled(ExtensionRegistry.Package item, boolean enabled) {
        try {
            if (options.live() && ExtensionDocument.current(registry,item)!=null && registry.enable(item.id, enabled)) showInstalled("");
            else writeError();
        } catch (JSONException invalid) { writeError(); }
    }

    private void confirmRemoval(ExtensionRegistry.Package item) {
        show(new AlertDialog.Builder(activity)
                .setTitle(t("Remove extension?", "להסיר את ההרחבה?")).setMessage(item.title(hebrew))
                .setNegativeButton(t("Cancel", "ביטול"), (dialog, which) -> installedDetails(item))
                .setPositiveButton(t("Remove", "הסרה"), (dialog, which) -> {
                    try {
                        if (options.live() && ExtensionDocument.current(registry,item)!=null && registry.remove(item.id)) {options.removed(item.id);showInstalled("");}
                        else writeError();
                    } catch (JSONException invalid) { writeError(); }
                }));
    }

    private String category(String type) {
        if ("artwork".equals(type)) return t("Icons and banners","סמלים וכרזות");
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
        try {
            PackScreenshot screen=item.screenshot();
            if (screen!=null) {
                android.widget.ImageView shot=new android.widget.ImageView(activity);
                shot.setImageBitmap(android.graphics.Bitmap.createBitmap(screen.pixels(),screen.width,screen.height,
                        android.graphics.Bitmap.Config.ARGB_8888));
                shot.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                shot.setContentDescription(t("Author screenshot","צילום מסך שסופק על ידי היוצר"));
                content.addView(shot,new LinearLayout.LayoutParams(-1,dp(144)));
                TextView label=new TextView(activity); label.setText(shot.getContentDescription());
                label.setGravity(android.view.Gravity.CENTER); label.setTextSize(12);content.addView(label);
            }
            if ("artwork".equals(item.type)) {
                PackDesign design=PackDesign.read(item.payload);
                LinearLayout strip=new LinearLayout(activity);strip.setGravity(android.view.Gravity.CENTER);
                for (boolean banner:new boolean[]{false,true}) {
                    if (banner?!design.banners:!design.icons) continue;
                    android.widget.ImageView art=new android.widget.ImageView(activity);
                    art.setImageDrawable(PackArt.draw(activity.getResources(),design,"",item.title(hebrew),null,banner));
                    art.setPadding(dp(6),dp(6),dp(6),dp(6));
                    strip.addView(art,new LinearLayout.LayoutParams(dp(banner?180:104),dp(104)));
                }
                content.addView(strip);
            }
        } catch (JSONException invalid) { /* Details stay readable if an image is unavailable. */ }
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
            case "artwork": change=t("Apply a tile design in this Space. Private banners stay in place. Restore original artwork in Appearance.","החלת עיצוב אריחים במרחב הזה. כרזות אישיות נשמרות. אפשר לחזור לעיצוב המקורי בהגדרות המראה."); break;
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
                + "\n" + t("Compatible · current build ", "תואם · גרסה נוכחית ") + ExtensionRegistry.ADAPTER_BUILD + t(" · minimum ", " · נדרשת לפחות ") + item.minLauncherBuild + "\n\n"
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
            case "gallery": return t("Wallpaper gallery","גלריית טפטים");
            case "dashboard": return t("Personal dashboard","לוח אישי");
            case "music": return t("Music and light","מוזיקה ואור");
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
