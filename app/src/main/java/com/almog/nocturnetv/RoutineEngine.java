package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Profile-local rule definitions and bounded execution history. Call on the UI thread. */
final class RoutineEngine {
    static final int MAX_RULES = 16;
    static final int MAX_STEPS = 4;
    static final int MAX_PRIORITY = 2;
    static final int EVERY_DAY = 127;
    private static final int MAX_HISTORY = 24;
    private static final int MAX_JSON = 48_000;
    private static final String KEY = "rules_v1";
    enum Action { LAYOUT, THEME, WALLPAPER, SPACE, AMBIENT, CONTROL_SHORTCUT, OPEN_APP }
    enum Result { NONE, APPLIED, FAILED, BLOCKED, INTERRUPTED, PARTIAL, CONFLICT }
    interface Applier { boolean apply(Action action, String value); }
    interface AppOpener { boolean open(String packageId); }

    static final class Step {
        final Action action;
        final String value;

        Step(Action action, String value) {
            this.action = action;
            this.value = value;
        }

        boolean valid() {
            if (action == Action.OPEN_APP || action == Action.CONTROL_SHORTCUT)
                return value != null && value.matches("[A-Za-z][A-Za-z0-9_]*(?:[.][A-Za-z][A-Za-z0-9_]*)+") && value.length() <= 255;
            return action != null && text(value,100)
                    && (action != Action.SPACE || value.matches("0|[1-9][0-9]{0,5}"));
        }
    }

    static final class Snapshot {
        final ZonedDateTime now;
        final int spaceId;
        final boolean playing, networkAvailable, mediaKnown, networkKnown;

        Snapshot(ZonedDateTime now, int spaceId, boolean playing, boolean networkAvailable) {
            this(now,spaceId,playing,networkAvailable,true,true);
        }

        Snapshot(ZonedDateTime now, int spaceId, boolean playing, boolean networkAvailable,
                 boolean mediaKnown, boolean networkKnown) {
            this.mediaKnown = mediaKnown;
            this.networkKnown = networkKnown;
            this.now = now;
            this.spaceId = spaceId;
            this.playing = playing;
            this.networkAvailable = networkAvailable;
        }
    }

    static final class Rule {
        final String id;
        String name = "";
        boolean enabled, manual = true;
        int days = EVERY_DAY;
        int start = -1, end = -1; // Minutes since midnight. -1 means no window.
        int spaceId = -1;
        int playback, network; // 0 is any, 1 is required, 2 is excluded.
        Action action = Action.LAYOUT;
        String value = "";
        final List<Step> additionalSteps = new ArrayList<>();
        int priority;
        String returnedFrom = "";
        private LocalDate lastRun;

        List<Step> steps() {
            List<Step> all = new ArrayList<>(1 + additionalSteps.size());
            all.add(new Step(action,value));
            all.addAll(additionalSteps);
            return all;
        }

        void setSteps(List<Step> steps) {
            Step first = steps.get(0);
            action = first.action;
            value = first.value;
            additionalSteps.clear();
            additionalSteps.addAll(steps.subList(1,steps.size()));
        }

        private EnumSet<Action> destinations() {
            EnumSet<Action> writes = EnumSet.noneOf(Action.class);
            for (Step step : steps()) {
                if (step.action == Action.SPACE) return EnumSet.allOf(Action.class);
                writes.add(step.action);
                if (step.action == Action.THEME) writes.addAll(EnumSet.of(Action.WALLPAPER,Action.AMBIENT));
            }
            return writes;
        }

        Rule() { this(UUID.randomUUID().toString()); }
        private Rule(String id) { this.id = id; }

        boolean hasWindow() { return start >= 0; }

        LocalDate matchingDate(Snapshot state) {
            if (!matchesContext(state)) return null;
            return clockDate(state.now);
        }

        private LocalDate clockDate(ZonedDateTime clock) {
            int minute = clock.getHour() * 60 + clock.getMinute();
            LocalDate date = clock.toLocalDate();
            if (hasWindow() && start < end && (minute < start || minute >= end)) return null;
            if (hasWindow() && start > end) {
                if (minute >= end && minute < start) return null;
                if (minute < end) date = date.minusDays(1);
            }
            return matchesDay(date) ? date : null;
        }

        private boolean matchesContext(Snapshot state) {
            return (spaceId < 0 || spaceId == state.spaceId)
                    && (playback == 0 || state.mediaKnown && (playback == 1) == state.playing)
                    && (network == 0 || state.networkKnown && (network == 1) == state.networkAvailable);
        }

        private boolean matchesDay(LocalDate date) {
            return (days & (1 << (date.getDayOfWeek().getValue() - 1))) != 0;
        }

        boolean windowOpen(ZonedDateTime now) {
            LocalDate day = clockDate(now);
            return !manual && day != null && (lastRun == null || day.isAfter(lastRun));
        }

        /** Next eligible clock start, conditional on the context matching when it arrives. */
        ZonedDateTime nextStart(ZonedDateTime now) {
            if (manual) return null;
            for (int offset = 0; offset <= 7; offset++) {
                LocalDate day = now.toLocalDate().plusDays(offset);
                if (!matchesDay(day) || (lastRun != null && !day.isAfter(lastRun))) continue;
                int minute = hasWindow() ? start : 0;
                java.time.LocalDateTime local = day.atTime(minute / 60, minute % 60);
                java.time.zone.ZoneRules zone = now.getZone().getRules();
                java.time.zone.ZoneOffsetTransition gap = zone.getTransition(local);
                if (gap != null && gap.isGap()) local = gap.getDateTimeAfter();
                for (java.time.ZoneOffset offsetAtStart : zone.getValidOffsets(local)) {
                    ZonedDateTime startTime = ZonedDateTime.ofLocal(local,now.getZone(),offsetAtStart);
                    if (startTime.isAfter(now) && day.equals(clockDate(startTime))) return startTime;
                }
            }
            return null;
        }

        private JSONObject encode() throws JSONException {
            JSONArray extra = new JSONArray();
            for (Step step : additionalSteps)
                extra.put(new JSONObject().put("action",step.action.name()).put("value",step.value));
            JSONObject encoded = new JSONObject().put("id", id).put("name", name).put("enabled", enabled)
                    .put("manual", manual).put("days", days).put("start", start).put("end", end)
                    .put("space", spaceId).put("playback", playback).put("network", network)
                    .put("action", action.name()).put("value", value)
                    .put("lastRun", lastRun == null ? "" : lastRun.toString());
            if (extra.length() > 0) encoded.put("additionalSteps",extra);
            if (priority != 0) encoded.put("priority",priority);
            if (!returnedFrom.isEmpty()) encoded.put("returnedFrom",returnedFrom);
            return encoded;
        }

        private static Rule decode(JSONObject json) throws JSONException {
            Rule rule = new Rule(json.getString("id"));
            rule.name = json.getString("name");
            rule.enabled = json.getBoolean("enabled");
            rule.manual = json.getBoolean("manual");
            rule.days = json.getInt("days");
            rule.start = json.getInt("start");
            rule.end = json.getInt("end");
            rule.spaceId = json.getInt("space");
            rule.playback = json.getInt("playback");
            rule.network = json.getInt("network");
            rule.action = Action.valueOf(json.getString("action"));
            rule.value = json.getString("value");
            if (json.has("priority")) rule.priority = json.getInt("priority");
            if (json.has("returnedFrom")) rule.returnedFrom = json.getString("returnedFrom");
            if (json.has("additionalSteps")) {
                JSONArray extra = json.getJSONArray("additionalSteps");
                if (extra.length() >= MAX_STEPS) throw new JSONException("Too many scene actions");
                for (int i = 0; i < extra.length(); i++) {
                    JSONObject step = extra.getJSONObject(i);
                    rule.additionalSteps.add(new Step(Action.valueOf(step.getString("action")),step.getString("value")));
                }
            }
            String date = json.getString("lastRun");
            if (!date.isEmpty()) rule.lastRun = LocalDate.parse(date);
            if (!rule.valid()) throw new JSONException("Invalid routine");
            return rule;
        }

        private boolean valid() {
            if (!id.matches("[0-9a-f-]{36}") || !text(name, 42)
                    || days < 1 || days > EVERY_DAY || spaceId < -1 || spaceId > 1_000_000
                    || playback < 0 || playback > 2 || network < 0 || network > 2
                    || priority < 0 || priority > MAX_PRIORITY || additionalSteps.size() >= MAX_STEPS
                    || returnedFrom == null || (!returnedFrom.isEmpty()
                        && (manual || !returnedFrom.matches("[A-Za-z0-9_.]{1,255}")))) return false;
            EnumSet<Action> actions = EnumSet.noneOf(Action.class);
            for (Step step : steps()) {
                if (step == null || !step.valid() || !actions.add(step.action)) return false;
            }
            if (actions.size() > 1 && actions.contains(Action.SPACE)) return false;
            if (actions.contains(Action.OPEN_APP) && (!manual || actions.size() != 1)) return false;
            return (start == -1 && end == -1)
                    || (start >= 0 && end >= 0 && start < 1440 && end < 1440 && start != end);
        }
    }

    static final class Event {
        final String name;
        final Action action;
        final ZonedDateTime time;
        final boolean manual;
        Result result;
        int total = 1, applied;

        Event(String name, Action action, ZonedDateTime time, boolean manual, Result result) {
            this.name = name;
            this.action = action;
            this.time = time;
            this.manual = manual;
            this.result = result;
        }

        private JSONObject encode() throws JSONException {
            return new JSONObject().put("name", name).put("action", action.name())
                    .put("time", time.toString()).put("manual", manual).put("result", result.name()).put("total",total).put("applied",applied);
        }

        private static Event decode(JSONObject json) throws JSONException {
            String name = json.getString("name");
            if (!text(name, 42)) throw new JSONException("Invalid history");
            Event event = new Event(name, Action.valueOf(json.getString("action")),
                    ZonedDateTime.parse(json.getString("time")), json.getBoolean("manual"),
                    Result.valueOf(json.getString("result")));
            event.total = json.has("total") ? json.getInt("total") : 1;
            event.applied = json.has("applied") ? json.getInt("applied") : event.result == Result.APPLIED ? 1 : 0;
            if (event.total < 1 || event.total > MAX_STEPS || event.applied < 0 || event.applied > event.total)
                throw new JSONException("Invalid history count");
            return event;
        }
    }

    private final Context context;
    private final String profileSuffix;
    private final SharedPreferences prefs;
    private final List<Rule> rules = new ArrayList<>();
    private final List<Event> history = new ArrayList<>();
    private boolean readable = true, running;

    RoutineEngine(Context context) {
        this.context = context;
        profileSuffix = LocalProfiles.suffix(context);
        prefs = context.getSharedPreferences("lucent_routines" + profileSuffix, Context.MODE_PRIVATE);
        try {
            String saved = prefs.getString(KEY, "");
            if (saved.isEmpty()) return;
            if (saved.length() > MAX_JSON) throw new JSONException("Routine data exceeds limit");
            JSONObject root = new JSONObject(saved);
            int schema = root.getInt("schema");
            if (schema != 1 && schema != 2) throw new JSONException("Unsupported routine version");
            JSONArray savedRules = root.getJSONArray("rules"), events = root.getJSONArray("history");
            if (savedRules.length() > MAX_RULES || events.length() > MAX_HISTORY) throw new JSONException("Limit");
            for (int i = 0; i < savedRules.length(); i++) {
                Rule rule = Rule.decode(savedRules.getJSONObject(i));
                if (index(rule.id) >= 0) throw new JSONException("Duplicate routine");
                rules.add(rule);
            }
            for (int i = 0; i < events.length(); i++) history.add(Event.decode(events.getJSONObject(i)));
        } catch (JSONException | RuntimeException invalid) {
            readable = false;
            rules.clear();
            history.clear();
        }
    }

    static JSONObject checkpoint(String raw, boolean disable) throws JSONException {
        if (raw == null || raw.length() > MAX_JSON) throw new JSONException("Routine data exceeds limit");
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray saved = root.getJSONArray("rules");
            int schema = root.getInt("schema");
            if ((schema != 1 && schema != 2) || saved.length() > MAX_RULES
                    || root.getJSONArray("history").length() > MAX_HISTORY) throw new JSONException("Invalid routine store");
            java.util.Set<String> ids = new java.util.HashSet<>();
            JSONArray clean = new JSONArray();
            for (int i=0; i<saved.length(); i++) {
                Rule rule = Rule.decode(saved.getJSONObject(i));
                if (!ids.add(rule.id)) throw new JSONException("Duplicate routine");
                if (disable) {
                    rule.enabled = false;
                    rule.lastRun = null;
                }
                clean.put(rule.encode());
            }
            JSONObject snapshot = new JSONObject().put("schema",2).put("rules",clean).put("history",new JSONArray());
            if (snapshot.toString().length() > MAX_JSON) throw new JSONException("Routine checkpoint exceeds limit");
            return snapshot;
        } catch (RuntimeException invalid) { throw new JSONException("Unreadable routine"); }
    }

    boolean available() { return readable && profileSuffix.equals(LocalProfiles.suffix(context)); }

    boolean hasAutomaticRules() {
        if (!available()) return false;
        for (Rule rule : rules) if (rule.enabled && !rule.manual) return true;
        return false;
    }

    List<Rule> rules() {
        List<Rule> result = new ArrayList<>();
        for (Rule item : rules) result.add(copy(item));
        return result;
    }

    List<Event> history() { return new ArrayList<>(history); }

    boolean save(Rule edited) {
        if (!available() || running || !edited.valid()) return false;
        int index = index(edited.id);
        if (index < 0 && rules.size() == MAX_RULES) return false;
        Rule rule = copy(edited);
        Rule old = index < 0 ? null : rules.get(index);
        rule.lastRun = old == null ? null : old.lastRun;
        if (old == null) rules.add(rule); else rules.set(index, rule);
        if (persist(true)) return true;
        if (old == null) rules.remove(rules.size() - 1); else rules.set(index, old);
        return false;
    }

    boolean remove(String id) {
        if (!available() || running) return false;
        int i = index(id);
        if (i < 0) return false;
        Rule old = rules.remove(i);
        if (persist(true)) return true;
        rules.add(i, old);
        return false;
    }

    boolean clearHistory() {
        if (!available() || running) return false;
        List<Event> previous = new ArrayList<>(history);
        history.clear();
        if (persist()) return true;
        history.addAll(previous);
        return false;
    }

    Result evaluate(Snapshot snapshot, Applier applier) {
        return evaluate(snapshot,applier,(action,value) -> true);
    }

    Result evaluate(Snapshot snapshot, Applier applier, Applier canApply) {
        return evaluateTrigger("",snapshot,applier,canApply);
    }

    Result evaluateReturn(String appId, Snapshot snapshot, Applier applier, Applier canApply) {
        if (appId == null || appId.isEmpty()) return Result.NONE;
        Result latest = Result.NONE;
        for (int i = 0; i < MAX_RULES; i++) {
            Result next = evaluateTrigger(appId,snapshot,applier,canApply);
            if (next == Result.NONE || next == Result.BLOCKED) return latest == Result.NONE ? next : latest;
            latest = next;
        }
        return latest;
    }

    private Result evaluateTrigger(String appId, Snapshot snapshot, Applier applier, Applier canApply) {
        if (!available() || running) return Result.BLOCKED;
        Map<Rule,LocalDate> ready = new LinkedHashMap<>();
        Rule selected = null;
        for (Rule rule : rules) {
            if (rule.action == Action.OPEN_APP || rule.manual || !rule.enabled || !rule.returnedFrom.equals(appId)) continue;
            LocalDate matched = rule.matchingDate(snapshot);
            if (matched == null || (rule.lastRun != null && !matched.isAfter(rule.lastRun))) continue;
            ready.put(rule,matched);
            if (selected == null || rule.priority > selected.priority) selected = rule;
        }
        if (selected == null) return Result.NONE;
        return execute(selected,snapshot,ready.get(selected),false,applier,canApply,ready);
    }

    Result run(String id, Snapshot snapshot, Applier applier) {
        return run(id,snapshot,applier,(action,value) -> true);
    }

    Result run(String id, Snapshot snapshot, Applier applier, Applier canApply) {
        if (!available() || running) return Result.BLOCKED;
        int i = index(id);
        if (i < 0) return Result.BLOCKED;
        Rule rule = rules.get(i);
        if (rule.action == Action.OPEN_APP || !rule.enabled || !rule.matchesContext(snapshot)) return Result.BLOCKED;
        return execute(rule,snapshot,null,true,applier,canApply,Collections.emptyMap());
    }

    Result runConfirmedApp(String id, String expectedPackage, Snapshot snapshot,
                           AppOpener open, AppOpener canOpen) {
        if (!available() || running) return Result.BLOCKED;
        int i = index(id);
        if (i < 0) return Result.BLOCKED;
        Rule rule = rules.get(i);
        if (!rule.enabled || !rule.manual || !rule.additionalSteps.isEmpty() || rule.action != Action.OPEN_APP
                || !rule.value.equals(expectedPackage) || !rule.matchesContext(snapshot)) return Result.BLOCKED;
        return execute(rule,snapshot,null,true,(action,value) -> open.open(value),
                (action,value) -> canOpen.open(value),Collections.emptyMap());
    }

    private Result execute(Rule rule, Snapshot snapshot, LocalDate matched, boolean manual,
                           Applier applier, Applier canApply, Map<Rule,LocalDate> eligible) {
        running = true;
        try {
            List<Step> steps = rule.steps();
            boolean accessible = preflight(steps,canApply);
            Map<Rule,LocalDate> previousDates = new LinkedHashMap<>();
            List<Event> previousHistory = new ArrayList<>(history);
            if (!manual) consume(rule,matched,previousDates);
            if (accessible && !manual) {
                EnumSet<Action> destinations = rule.destinations();
                for (Map.Entry<Rule,LocalDate> candidate : eligible.entrySet()) {
                    Rule other = candidate.getKey();
                    if (other == rule || Collections.disjoint(destinations,other.destinations())) continue;
                    consume(other,candidate.getValue(),previousDates);
                    addEvent(other,snapshot,false,Result.CONFLICT);
                }
            }
            Event event = addEvent(rule,snapshot,manual,accessible ? Result.INTERRUPTED : Result.FAILED);
            // Persist decisions before calling the host so recreation cannot double-run a scene.
            if (!persist()) {
                for (Map.Entry<Rule,LocalDate> previous : previousDates.entrySet()) {
                    previous.getKey().lastRun = previous.getValue();
                }
                history.clear();
                history.addAll(previousHistory);
                return Result.BLOCKED;
            }
            if (!accessible) return event.result;
            for (Step step : steps) {
                try {
                    if (!available() || !applier.apply(step.action,step.value)) break;
                    event.applied++;
                    if (event.applied < event.total && !persist()) break;
                } catch (RuntimeException failed) { break; }
            }
            event.result = event.applied == event.total ? Result.APPLIED
                    : event.applied > 0 ? Result.PARTIAL : Result.FAILED;
            persist();
            return event.result;
        } finally {
            running = false;
        }
    }

    private static boolean preflight(List<Step> steps, Applier canApply) {
        try {
            for (Step step : steps) if (!canApply.apply(step.action,step.value)) return false;
            return true;
        } catch (RuntimeException unavailable) { return false; }
    }

    private static void consume(Rule rule, LocalDate date, Map<Rule,LocalDate> oldDates) {
        oldDates.put(rule,rule.lastRun);
        rule.lastRun = date;
    }

    private Event addEvent(Rule rule, Snapshot snapshot, boolean manual, Result result) {
        Event event = new Event(rule.name,rule.action,snapshot.now,manual,result);
        event.total = rule.steps().size();
        history.add(0,event);
        if (history.size() > MAX_HISTORY) history.remove(MAX_HISTORY);
        return event;
    }

    private int index(String id) {
        for (int i = 0; i < rules.size(); i++) if (rules.get(i).id.equals(id)) return i;
        return -1;
    }

    private boolean persist() { return persist(false); }

    private boolean persist(boolean editing) {
        try {
            JSONArray encoded = new JSONArray(), events = new JSONArray();
            for (Rule rule : rules) encoded.put(rule.encode());
            for (Event event : history) events.put(event.encode());
            String json = new JSONObject().put("schema", 2).put("rules", encoded).put("history", events).toString();
            if (json.length() > MAX_JSON) return false;
            SharedPreferences.Editor editor = prefs.edit().putString(KEY,json);
            if (editing && prefs.contains(KEY)) {
                String previous = checkpoint(prefs.getString(KEY,""),false).toString();
                editor.putString("previous",previous);
            }
            return editor.commit();
        } catch (JSONException | RuntimeException failure) { return false; }
    }

    private static boolean text(String text, int max) {
        return text != null && !text.trim().isEmpty() && text.length() <= max
                && !text.matches("(?s).*[\\p{Cc}\\p{Cf}].*");
    }

    private static Rule copy(Rule rule) {
        try { return Rule.decode(rule.encode()); }
        catch (JSONException impossible) { throw new IllegalArgumentException("Invalid routine", impossible); }
    }
}
