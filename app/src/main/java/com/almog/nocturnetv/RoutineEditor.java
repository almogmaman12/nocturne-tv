package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.text.InputFilter;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** D-pad-operated routine editor. The host supplies real, currently available action targets. */
final class RoutineEditor {
    interface Host {
        RoutineEngine.Snapshot snapshot();
        boolean apply(RoutineEngine.Action action, String value);
        default boolean canApply(RoutineEngine.Action action, String value) {
            return options(action).containsKey(value);
        }
        default Map<String,String> apps() { return java.util.Collections.emptyMap(); }
        default boolean canOpenApp(String packageId) { return false; }
        default boolean openConfirmedApp(String packageId) { return false; }
        void style(AlertDialog dialog);
        Map<String, String> options(RoutineEngine.Action action);
        Map<String, String> spaces();
    }

    private final Activity activity;
    private final boolean hebrew;
    private final RoutineEngine engine;
    private final Host host;
    private final DateTimeFormatter dates;
    private String templateId;
    private java.util.function.BooleanSupplier templateAvailable=()->true;

    static void show(Activity activity, boolean hebrew, RoutineEngine engine, Host host) {
        new RoutineEditor(activity, hebrew, engine, host).browse();
    }

    static void openRule(Activity activity, boolean hebrew, RoutineEngine engine, Host host, String id) {
        RoutineEditor editor = new RoutineEditor(activity, hebrew, engine, host);
        if (engine.available()) for (RoutineEngine.Rule rule : engine.rules()) {
            if (rule.id.equals(id)) { editor.actions(rule); return; }
        }
        editor.browse();
    }

    static void openTemplate(Activity activity, boolean hebrew, RoutineEngine engine, Host host, RoutineEngine.Rule rule) {
        openTemplate(activity,hebrew,engine,host,rule,()->true);
    }

    static void openTemplate(Activity activity,boolean hebrew,RoutineEngine engine,Host host,RoutineEngine.Rule rule,
                             java.util.function.BooleanSupplier available) {
        RoutineEditor editor = new RoutineEditor(activity,hebrew,engine,host);
        editor.templateAvailable=available;
        if (engine.available() && engine.rules().size() < RoutineEngine.MAX_RULES) {
            rule.enabled = false;
            editor.templateId = rule.id;
            editor.edit(rule,false);
        } else editor.failure();
    }

    private RoutineEditor(Activity activity, boolean hebrew, RoutineEngine engine, Host host) {
        this.activity = activity;
        this.hebrew = hebrew;
        this.engine = engine;
        this.host = host;
        dates = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(hebrew ? new Locale("he") : Locale.ENGLISH);
    }

    private String t(String english, String hebrewText) { return hebrew ? hebrewText : english; }

    private void browse() {
        if (!engine.available()) {
            message(t("Routine storage unavailable", "אחסון השגרות אינו זמין"));
            return;
        }
        List<RoutineEngine.Rule> rules = engine.rules();
        Menu menu = new Menu();
        if (rules.size() < RoutineEngine.MAX_RULES) {
            menu.add(t("Create routine", "יצירת שגרה"), () -> {
                RoutineEngine.Rule rule = new RoutineEngine.Rule();
                rule.name = t("New routine", "שגרה חדשה");
                for (RoutineEngine.Action action : RoutineEngine.Action.values()) {
                    Map<String, String> options = host.options(action);
                    if (options.isEmpty()) continue;
                    rule.action = action;
                    rule.value = options.keySet().iterator().next();
                    break;
                }
                edit(rule, false);
            });
        }
        for (RoutineEngine.Rule rule : rules) {
            menu.add(rule.name + " · " + onOff(rule.enabled) + " · " + sceneLabel(rule),
                    () -> actions(rule));
        }
        menu.add(t("Run history", "היסטוריית הפעלות"), this::history);
        menu.show(t("Local routines", "שגרות מקומיות"), null);
    }

    private void actions(RoutineEngine.Rule rule) {
        Menu menu = new Menu();
        menu.add(t("Edit conditions and actions", "עריכת תנאים ופעולות"), () -> edit(rule, true));
        menu.add(rule.enabled ? t("Disable", "השבתה") : t("Enable", "הפעלה"), () -> {
            rule.enabled = !rule.enabled;
            if (!engine.save(rule)) failure();
            browse();
        });
        if (rule.enabled && rule.action == RoutineEngine.Action.OPEN_APP) {
            String name = host.options(rule.action).get(rule.value);
            if (name != null) menu.add(t("Open app…", "פתיחת אפליקציה…"), () -> {
                AlertDialog confirm = show(new AlertDialog.Builder(activity)
                        .setTitle(t("Open this app from Home?", "לפתוח את האפליקציה ממסך הבית?"))
                        .setMessage(name)
                        .setPositiveButton(t("Open","פתיחה"), (d,w) ->
                                ((AlertDialog)d).setOnDismissListener(ignored -> openAfterFocus(rule)))
                        .setNegativeButton(t("Cancel","ביטול"), (d,w) -> actions(rule))
                        .setOnCancelListener(d -> actions(rule)));
                if (confirm != null) confirm.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
            });
        } else if (rule.enabled) {
            menu.add(t("Run now · skip the schedule", "הפעלה עכשיו · ללא לוח זמנים"), () -> {
                RoutineEngine.Result result = engine.run(rule.id, host.snapshot(), host::apply, host::canApply);
                message(resultLabel(result));
                if (result != RoutineEngine.Result.APPLIED && result != RoutineEngine.Result.PARTIAL) actions(rule);
            });
        }
        menu.add(t("Delete routine", "מחיקת שגרה"), () -> confirm(t("Delete this routine?", "למחוק את השגרה?"),
                () -> { if (!engine.remove(rule.id)) failure(); browse(); }, () -> actions(rule)));
        menu.add(t("Back to routines", "חזרה לשגרות"), this::browse);
        menu.show(rule.name, this::browse);
    }

    private void openAfterFocus(RoutineEngine.Rule rule) {
        View decor = activity.getWindow().getDecorView();
        android.view.ViewTreeObserver observer = decor.getViewTreeObserver();
        class ConfirmedOpen implements android.view.ViewTreeObserver.OnWindowFocusChangeListener, Runnable {
            boolean pending = true;

            private void stop() {
                pending = false;
                if (observer.isAlive()) observer.removeOnWindowFocusChangeListener(this);
                decor.removeCallbacks(this);
            }

            @Override public void onWindowFocusChanged(boolean focused) {
                if (!focused || !pending) return;
                stop();
                if (activity.isFinishing() || activity.isDestroyed()) return;
                message(resultLabel(engine.runConfirmedApp(rule.id,rule.value,host.snapshot(),
                        host::openConfirmedApp,host::canOpenApp)));
            }

            @Override public void run() {
                if (!pending) return;
                stop();
                if (!activity.isFinishing() && !activity.isDestroyed()) message(resultLabel(RoutineEngine.Result.BLOCKED));
            }
        }
        ConfirmedOpen request = new ConfirmedOpen();
        observer.addOnWindowFocusChangeListener(request);
        decor.postDelayed(request,800);
        request.onWindowFocusChanged(decor.hasWindowFocus());
    }

    private void edit(RoutineEngine.Rule rule, boolean existing) {
        Runnable redraw = () -> edit(rule, existing);
        Runnable cancel = () -> {
            if (existing) openRule(activity,hebrew,engine,host,rule.id);
            else browse();
        };
        Menu menu = new Menu();
        menu.add(t("Name", "שם") + " · " + rule.name, () -> name(rule, redraw));
        if (!rule.id.equals(templateId)) menu.add(t("Enabled", "פעילה") + " · " + onOff(rule.enabled),
                () -> { rule.enabled = !rule.enabled; redraw.run(); });
        menu.add(t("Trigger", "סוג הפעלה") + " · " + triggerLabel(rule), () -> trigger(rule,redraw));
        if (!rule.manual) {
            menu.add(t("Priority","עדיפות") + " · " + priorityLabel(rule.priority), () -> {
                rule.priority = (rule.priority + 1) % (RoutineEngine.MAX_PRIORITY + 1);
                redraw.run();
            });
            menu.add(t("Days", "ימים") + " · " + daysLabel(rule.days), () -> days(rule, redraw));
            menu.add(t("Time window", "חלון זמן") + " · " + windowLabel(rule), () -> window(rule, redraw));
            menu.add(t("Schedule preview", "תצוגה מקדימה של לוח הזמנים"), () -> preview(rule, redraw));
        }
        Map<String, String> spaces = new LinkedHashMap<>();
        spaces.put("-1", t("Any Space", "כל מרחב"));
        spaces.putAll(host.spaces());
        String currentSpace = Integer.toString(rule.spaceId);
        menu.add(t("Active Space", "מרחב פעיל") + " · "
                + spaces.getOrDefault(currentSpace, t("Unavailable", "לא זמין")),
                () -> choose(t("Active Space", "מרחב פעיל"), spaces, value -> {
                    rule.spaceId = Integer.parseInt(value); redraw.run();
                }, redraw));
        menu.add(t("Media playback", "ניגון מדיה") + " · " + playbackLabel(rule.playback),
                () -> { rule.playback = (rule.playback + 1) % 3; redraw.run(); });
        menu.add(t("Network", "רשת") + " · " + networkLabel(rule.network),
                () -> { rule.network = (rule.network + 1) % 3; redraw.run(); });
        menu.add(t("Actions","פעולות") + " · " + sceneLabel(rule), () -> steps(rule,redraw));
        menu.add(rule.id.equals(templateId) ? t("Save disabled routine", "שמירת שגרה מושבתת")
                : t("Save routine", "שמירת שגרה"), () -> {
            for (RoutineEngine.Step step : rule.steps()) {
                if (!host.options(step.action).containsKey(step.value)) { failure(); redraw.run(); return; }
            }
            if (!rule.returnedFrom.isEmpty() && !host.apps().containsKey(rule.returnedFrom)) {
                failure(); redraw.run(); return;
            }
            if (rule.id.equals(templateId)) {
                if (!templateAvailable.getAsBoolean()) return;
                rule.enabled = false;
            }
            if (engine.save(rule)) { templateId = null; browse(); }
            else { failure(); redraw.run(); }
        });
        menu.add(t("Discard changes", "ביטול השינויים"), cancel);
        menu.show(existing ? t("Edit routine", "עריכת שגרה") : t("Create routine", "יצירת שגרה"), cancel);
    }

    private String sceneLabel(RoutineEngine.Rule rule) {
        return rule.additionalSteps.isEmpty() ? actionLabel(rule.action)
                : t("Scene","סצנה") + " · " + rule.steps().size();
    }

    private String triggerLabel(RoutineEngine.Rule rule) {
        if (rule.manual) return t("Manual","ידנית");
        if (rule.returnedFrom.isEmpty()) return t("Home schedule","לוח זמנים במסך הבית");
        return t("Return from app","חזרה מאפליקציה") + " · "
                + host.apps().getOrDefault(rule.returnedFrom,t("Unavailable","לא זמין"));
    }

    private String priorityLabel(int priority) {
        if (priority == 2) return t("High","גבוהה");
        if (priority == 1) return t("Elevated","מוגברת");
        return t("Normal","רגילה");
    }

    private void trigger(RoutineEngine.Rule rule, Runnable back) {
        Menu menu = new Menu();
        menu.add(t("Manual","ידנית"), () -> {
            rule.manual = true; rule.returnedFrom = ""; back.run();
        });
        if (rule.action != RoutineEngine.Action.OPEN_APP) menu.add(t("Home schedule","לוח זמנים במסך הבית"), () -> {
            rule.manual = false; rule.returnedFrom = ""; back.run();
        });
        Map<String,String> apps = host.apps();
        if (rule.action != RoutineEngine.Action.OPEN_APP && !apps.isEmpty()) menu.add(t("Return from app","חזרה מאפליקציה"), () ->
                choose(t("After returning to Home from this app","לאחר חזרה למסך הבית מהאפליקציה"),apps,id -> {
                    rule.manual = false; rule.returnedFrom = id; back.run();
                },back));
        menu.show(t("Trigger","סוג הפעלה"),back);
    }

    private void steps(RoutineEngine.Rule rule, Runnable back) {
        List<RoutineEngine.Step> steps = rule.steps();
        Runnable redraw = () -> steps(rule,back);
        Menu menu = new Menu();
        for (int i = 0; i < steps.size(); i++) {
            int index = i;
            RoutineEngine.Step step = steps.get(i);
            String title = (i + 1) + ". " + actionLabel(step.action) + " · "
                    + host.options(step.action).getOrDefault(step.value,t("Unavailable","לא זמין"));
            menu.add(title, () -> editStep(rule,index,title,redraw));
        }
        if (steps.size() < RoutineEngine.MAX_STEPS && rule.action != RoutineEngine.Action.SPACE
                && rule.action != RoutineEngine.Action.OPEN_APP)
            menu.add(t("Add action","הוספת פעולה"), () -> pickStep(rule,steps.size(),redraw));
        menu.add(t("Back","חזרה"),back);
        menu.show(t("Scene actions in execution order","פעולות הסצנה לפי סדר הביצוע"),back);
    }

    private void editStep(RoutineEngine.Rule rule, int index, String title, Runnable back) {
        List<RoutineEngine.Step> list = rule.steps();
        Menu menu = new Menu();
        menu.add(t("Change action or target","שינוי פעולה או יעד"), () -> pickStep(rule,index,back));
        if (index > 0) menu.add(t("Move earlier","הקדמה"), () -> {
            java.util.Collections.swap(list,index,index - 1); rule.setSteps(list); back.run();
        });
        if (index + 1 < list.size()) menu.add(t("Move later","העברה לאחור"), () -> {
            java.util.Collections.swap(list,index,index + 1); rule.setSteps(list); back.run();
        });
        if (list.size() > 1) menu.add(t("Remove action","הסרת פעולה"), () -> {
            list.remove(index); rule.setSteps(list); back.run();
        });
        menu.add(t("Back","חזרה"),back);
        menu.show(title,back);
    }

    private void pickStep(RoutineEngine.Rule rule, int index, Runnable back) {
        List<RoutineEngine.Step> list = rule.steps();
        Map<String,String> choices = new LinkedHashMap<>();
        for (RoutineEngine.Action action : RoutineEngine.Action.values()) {
            if ((action == RoutineEngine.Action.SPACE || action == RoutineEngine.Action.OPEN_APP)
                    && (list.size() > 1 || index == list.size())) continue;
            if (action == RoutineEngine.Action.OPEN_APP && !rule.manual) continue;
            boolean inList = false;
            for (int i = 0; i < list.size(); i++) if (i != index && list.get(i).action == action) inList = true;
            if (!inList && !host.options(action).isEmpty()) choices.put(action.name(),actionLabel(action));
        }
        choose(t("Action","פעולה"),choices,value -> {
            RoutineEngine.Action next = RoutineEngine.Action.valueOf(value);
            choose(t("Action target","יעד הפעולה"),host.options(next),target -> {
                RoutineEngine.Step step = new RoutineEngine.Step(next,target);
                if (index == list.size()) list.add(step); else list.set(index,step);
                rule.setSteps(list);
                back.run();
            },back);
        },back);
    }

    private void name(RoutineEngine.Rule rule, Runnable done) {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(42)});
        input.setText(rule.name);
        input.selectAll();
        input.setContentDescription(t("Routine name", "שם השגרה"));
        show(new AlertDialog.Builder(activity).setTitle(t("Routine name", "שם השגרה")).setView(input)
                .setPositiveButton(t("Apply", "אישור"), (dialog, which) -> {
                    String typed = input.getText().toString().trim();
                    if (!typed.isEmpty()) rule.name = typed;
                    done.run();
                }).setNegativeButton(t("Cancel", "ביטול"), (d, w) -> done.run())
                .setOnCancelListener(d -> done.run()));
    }

    private void days(RoutineEngine.Rule rule, Runnable done) {
        String[] labels = dayNames();
        boolean[] selected = new boolean[7];
        for (int i = 0; i < selected.length; i++) selected[i] = (rule.days & (1 << i)) != 0;
        show(new AlertDialog.Builder(activity).setTitle(t("Active days", "ימים פעילים"))
                .setMultiChoiceItems(labels, selected, (dialog, index, checked) -> selected[index] = checked)
                .setPositiveButton(t("Apply", "אישור"), (d, w) -> {
                    int mask = 0;
                    for (int i = 0; i < selected.length; i++) if (selected[i]) mask |= 1 << i;
                    if (mask != 0) rule.days = mask;
                    else message(t("Choose at least one day", "בחרו לפחות יום אחד"));
                    done.run();
                }).setNegativeButton(t("Cancel", "ביטול"), (d, w) -> done.run())
                .setOnCancelListener(d -> done.run()));
    }

    private void window(RoutineEngine.Rule rule, Runnable done) {
        Menu menu = new Menu();
        menu.add(t("All day", "כל היום"), () -> { rule.start = rule.end = -1; done.run(); });
        menu.add(t("Set start and end time", "הגדרת שעת התחלה וסיום"),
                () -> time(t("Start", "התחלה"), rule.hasWindow() ? rule.start : 18 * 60, start ->
                        time(t("End", "סיום"), rule.hasWindow() ? rule.end : (start + 60) % 1440, end -> {
                            if (start != end) { rule.start = start; rule.end = end; }
                            else message(t("Start and end must differ", "שעת ההתחלה והסיום חייבות להיות שונות"));
                            done.run();
                        }, done), done));
        menu.show(t("Time window", "חלון זמן"), done);
    }

    private void time(String title, int minute, Consumer<Integer> accept, Runnable cancel) {
        TimePickerDialog dialog = new TimePickerDialog(activity,
                (view, hour, min) -> accept.accept(hour * 60 + min), minute / 60, minute % 60, true);
        dialog.setTitle(title);
        dialog.setOnCancelListener(d -> cancel.run());
        dialog.show();
    }

    private void preview(RoutineEngine.Rule rule, Runnable done) {
        RoutineEngine.Snapshot current = host.snapshot();
        ZonedDateTime next = rule.nextStart(current.now);
        String text = t("Days", "ימים") + " · " + daysLabel(rule.days) + "\n"
                + t("Time window", "חלון זמן") + " · " + windowLabel(rule) + "\n"
                + (rule.windowOpen(current.now) ? t("Current window is open","חלון הזמן הנוכחי פתוח") + "\n" : "")
                + t("Next window starts", "תחילת חלון הזמן הבא") + " · "
                + (next == null ? t("Unavailable", "לא זמין") : dates.format(next)) + "\n\n"
                + t("Automatic routines run once per selected day when all conditions match and Nocturne is on Home. For an overnight window, the selected day is the start day.",
                    "שגרה אוטומטית מופעלת פעם אחת ביום שנבחר, כאשר כל התנאים מתקיימים ומסך הבית של Nocturne פתוח. בחלון שחוצה חצות, היום שנבחר הוא יום ההתחלה.");
        text += "\n\n" + t("If routines compete for a setting, higher priority wins. Ties use creation order.",
                "כששגרות מתחרות על אותה הגדרה, העדיפות הגבוהה קובעת. בעדיפות זהה קובע סדר היצירה.");
        if (!rule.returnedFrom.isEmpty()) text += "\n\n" + t("Returning to Home from the selected app is also required.",
                "נדרשת גם חזרה למסך הבית מהאפליקציה שנבחרה.");
        if (rule.playback != 0 && !current.mediaKnown) text += "\n\n" + t("Playback cannot be checked without Android notification access.", "בדיקת ניגון דורשת גישה להתראות Android.");
        if (rule.network != 0 && !current.networkKnown) text += "\n\n"
                + t("Network state is currently unavailable.","מצב הרשת אינו זמין כעת.");
        if (rule.windowOpen(current.now) && rule.matchingDate(current) == null) text += "\n\n"
                + t("Current conditions do not match.","התנאים הנוכחיים אינם תואמים.");
        if (!rule.enabled) text += "\n\n" + t("This routine is disabled.", "השגרה הזו מושבתת.");
        show(new AlertDialog.Builder(activity).setTitle(t("Schedule preview", "תצוגה מקדימה של לוח הזמנים"))
                .setMessage(text).setPositiveButton(t("Back", "חזרה"), (d, w) -> done.run())
                .setOnCancelListener(d -> done.run()));
    }

    private void history() {
        Menu menu = new Menu();
        List<RoutineEngine.Event> events = engine.history();
        for (RoutineEngine.Event event : events) {
            menu.add(dates.format(event.time) + "\n" + event.name + " · " + resultLabel(event.result),
                    () -> show(new AlertDialog.Builder(activity).setTitle(event.name)
                        .setMessage(actionLabel(event.action) + " · "
                                + (event.manual ? t("Manual", "ידנית") : t("Automatic", "אוטומטית"))
                                + "\n" + resultLabel(event.result) + "\n"
                                + t("Actions applied","פעולות שהוחלו") + " · " + event.applied + "/" + event.total)
                        .setPositiveButton(t("Back", "חזרה"), (d, w) -> history())
                        .setOnCancelListener(d -> history())));
        }
        if (!events.isEmpty()) {
            menu.add(t("Clear history", "ניקוי היסטוריה"), () -> confirm(t("Clear routine history?", "לנקות את היסטוריית השגרות?"),
                    () -> { if (!engine.clearHistory()) failure(); history(); }, this::history));
        } else menu.add(t("No runs recorded", "טרם נרשמו הפעלות"), this::history);
        menu.add(t("Back to routines", "חזרה לשגרות"), this::browse);
        menu.show(t("Run history", "היסטוריית הפעלות"), this::browse);
    }

    private String onOff(boolean enabled) {
        return enabled ? t("Yes", "כן") : t("No", "לא");
    }

    private String playbackLabel(int setting) {
        if (setting == 1) return t("Playing", "מתנגן");
        if (setting == 2) return t("Inactive", "לא פעיל");
        return t("Any", "כל מצב");
    }

    private String networkLabel(int setting) {
        if (setting == 1) return t("Available", "זמינה");
        if (setting == 2) return t("Unavailable", "לא זמינה");
        return t("Any", "כל מצב");
    }

    private String[] dayNames() {
        return hebrew ? new String[]{"שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת", "ראשון"}
                : new String[]{"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
    }

    private String daysLabel(int mask) {
        if (mask == RoutineEngine.EVERY_DAY) return t("Daily", "כל יום");
        List<String> selected = new ArrayList<>();
        String[] all = dayNames();
        for (int i = 0; i < all.length; i++) if ((mask & (1 << i)) != 0) selected.add(all[i]);
        return String.join(", ", selected);
    }

    private String windowLabel(RoutineEngine.Rule rule) {
        if (!rule.hasWindow()) return t("All day", "כל היום");
        return "\u2066" + timeLabel(rule.start) + "–" + timeLabel(rule.end) + "\u2069"
                + (rule.end < rule.start ? t(" · overnight", " · חוצה חצות") : "");
    }

    private String timeLabel(int minute) {
        return String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60);
    }

    private String actionLabel(RoutineEngine.Action action) {
        switch (action) {
            case LAYOUT: return t("Activate layout", "הפעלת פריסה");
            case THEME: return t("Apply theme", "החלת ערכת נושא");
            case WALLPAPER: return t("Change wallpaper", "החלפת טפט");
            case SPACE: return t("Switch Space", "מעבר מרחב");
            case AMBIENT: return t("Change Ambient style", "שינוי סגנון תצוגת אווירה");
            case CONTROL_SHORTCUT: return t("Prioritize a Control Center app shortcut", "הקדמת קיצור לאפליקציה במרכז הבקרה");
            case OPEN_APP: return t("Open app with confirmation", "פתיחת אפליקציה באישור");
            default: throw new AssertionError(action);
        }
    }

    private String resultLabel(RoutineEngine.Result result) {
        switch (result) {
            case APPLIED: return t("Applied", "הפעולה הוחלה");
            case FAILED: return t("Action unavailable or could not apply", "הפעולה אינה זמינה או שלא ניתן היה להחיל אותה");
            case BLOCKED: return t("Routine disabled, conditions unmet, or storage unavailable",
                    "השגרה מושבתת, התנאים אינם מתקיימים או שהאחסון אינו זמין");
            case PARTIAL: return t("Some actions applied. Remaining actions stopped.", "חלק מהפעולות הוחלו. שאר הפעולות נעצרו.");
            case CONFLICT: return t("Skipped because another routine had precedence", "דולגה כי לשגרה אחרת הייתה עדיפות");
            case INTERRUPTED: return t("Interrupted before confirmation", "הפעולה נקטעה לפני אישור");
            default: return t("No action", "לא בוצעה פעולה");
        }
    }

    private void choose(String title, Map<String, String> options, Consumer<String> choose, Runnable cancel) {
        if (options.isEmpty()) { message(t("No targets available", "אין יעדים זמינים")); cancel.run(); return; }
        Menu menu = new Menu();
        for (Map.Entry<String, String> option : options.entrySet()) {
            menu.add(option.getValue(), () -> choose.accept(option.getKey()));
        }
        menu.show(title, cancel);
    }

    private void confirm(String title, Runnable accept, Runnable cancel) {
        show(new AlertDialog.Builder(activity).setTitle(title)
                .setPositiveButton(t("Confirm", "אישור"), (d, w) -> accept.run())
                .setNegativeButton(t("Cancel", "ביטול"), (d, w) -> cancel.run())
                .setOnCancelListener(d -> cancel.run()));
    }

    private void failure() { message(t("Routine changes could not be saved", "לא ניתן לשמור את השינויים בשגרה")); }
    private void message(String text) { Toast.makeText(activity, text, Toast.LENGTH_SHORT).show(); }

    private AlertDialog show(AlertDialog.Builder builder) {
        if (activity.isFinishing() || activity.isDestroyed()) return null;
        AlertDialog dialog = builder.show();
        host.style(dialog);
        if (dialog.getWindow() != null) {
            dialog.getWindow().getDecorView().setLayoutDirection(hebrew ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        }
        if (dialog.getListView() != null) dialog.getListView().requestFocus();
        return dialog;
    }

    private final class Menu {
        private final List<String> labels = new ArrayList<>();
        private final List<Runnable> handlers = new ArrayList<>();
        void add(String label, Runnable action) { labels.add(label); handlers.add(action); }
        void show(String title, Runnable cancel) {
            AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle(title)
                    .setItems(labels.toArray(new String[0]), (d, index) -> handlers.get(index).run());
            if (cancel != null) builder.setOnCancelListener(d -> cancel.run());
            RoutineEditor.this.show(builder);
        }
    }
}
