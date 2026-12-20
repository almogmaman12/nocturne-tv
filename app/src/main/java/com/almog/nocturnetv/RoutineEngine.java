package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Profile-local rule definitions and bounded execution history. Call on the UI thread. */
final class RoutineEngine {
    static final int MAX_RULES = 16;
    static final int EVERY_DAY = 127;
    private static final int MAX_HISTORY = 24;
    private static final int MAX_JSON = 48_000;
    private static final String KEY = "rules_v1";
    enum Action { LAYOUT, THEME, WALLPAPER, SPACE, AMBIENT }
    enum Result { NONE, APPLIED, FAILED, BLOCKED, INTERRUPTED }
    interface Applier { boolean apply(Action action, String value); }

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
        private LocalDate lastRun;

        Rule() { this(UUID.randomUUID().toString()); }
        private Rule(String id) { this.id = id; }

        boolean hasWindow() { return start >= 0; }

        LocalDate matchingDate(Snapshot state) {
            if (!matchesContext(state)) return null;
            int minute = state.now.getHour() * 60 + state.now.getMinute();
            LocalDate date = state.now.toLocalDate();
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

        /** Next eligible clock start, conditional on the context matching when it arrives. */
        ZonedDateTime nextStart(ZonedDateTime now) {
            if (manual) return null;
            for (int offset = 0; offset <= 7; offset++) {
                LocalDate day = now.toLocalDate().plusDays(offset);
                if (!matchesDay(day) || (lastRun != null && !day.isAfter(lastRun))) continue;
                int minute = hasWindow() ? start : 0;
                ZonedDateTime startTime = day.atTime(minute / 60, minute % 60).atZone(now.getZone());
                if (startTime.isAfter(now)) return startTime;
            }
            return null;
        }

        private JSONObject encode() throws JSONException {
            return new JSONObject().put("id", id).put("name", name).put("enabled", enabled)
                    .put("manual", manual).put("days", days).put("start", start).put("end", end)
                    .put("space", spaceId).put("playback", playback).put("network", network)
                    .put("action", action.name()).put("value", value)
                    .put("lastRun", lastRun == null ? "" : lastRun.toString());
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
            String date = json.getString("lastRun");
            if (!date.isEmpty()) rule.lastRun = LocalDate.parse(date);
            if (!rule.valid()) throw new JSONException("Invalid routine");
            return rule;
        }

        private boolean valid() {
            if (!id.matches("[0-9a-f-]{36}") || !text(name, 42) || !text(value, 100)
                    || days < 1 || days > EVERY_DAY || spaceId < -1 || spaceId > 1_000_000
                    || playback < 0 || playback > 2 || network < 0 || network > 2 || action == null
                    || (action == Action.SPACE && !value.matches("0|[1-9][0-9]{0,5}"))) return false;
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

        Event(String name, Action action, ZonedDateTime time, boolean manual, Result result) {
            this.name = name;
            this.action = action;
            this.time = time;
            this.manual = manual;
            this.result = result;
        }

        private JSONObject encode() throws JSONException {
            return new JSONObject().put("name", name).put("action", action.name())
                    .put("time", time.toString()).put("manual", manual).put("result", result.name());
        }

        private static Event decode(JSONObject json) throws JSONException {
            String name = json.getString("name");
            if (!text(name, 42)) throw new JSONException("Invalid history");
            return new Event(name, Action.valueOf(json.getString("action")),
                    ZonedDateTime.parse(json.getString("time")), json.getBoolean("manual"),
                    Result.valueOf(json.getString("result")));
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
            if (root.getInt("schema") != 1) throw new JSONException("Unsupported routine version");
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
            if (root.getInt("schema") != 1 || saved.length() > MAX_RULES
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
            JSONObject snapshot = new JSONObject().put("schema",1).put("rules",clean).put("history",new JSONArray());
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
        if (persist()) return true;
        if (old == null) rules.remove(rules.size() - 1); else rules.set(index, old);
        return false;
    }

    boolean remove(String id) {
        if (!available() || running) return false;
        int i = index(id);
        if (i < 0) return false;
        Rule old = rules.remove(i);
        if (persist()) return true;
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
        if (!available() || running) return Result.BLOCKED;
        for (Rule rule : rules) {
            if (rule.manual || !rule.enabled) continue;
            LocalDate matched = rule.matchingDate(snapshot);
            if (matched != null && (rule.lastRun == null || matched.isAfter(rule.lastRun))) {
                return execute(rule, snapshot, matched, false, applier);
            }
        }
        return Result.NONE;
    }

    Result run(String id, Snapshot snapshot, Applier applier) {
        if (!available() || running) return Result.BLOCKED;
        int i = index(id);
        if (i < 0) return Result.BLOCKED;
        Rule rule = rules.get(i);
        if (!rule.enabled || !rule.matchesContext(snapshot)) return Result.BLOCKED;
        return execute(rule, snapshot, null, true, applier);
    }

    private Result execute(Rule rule, Snapshot snapshot, LocalDate matched, boolean manual, Applier applier) {
        LocalDate previousDate = rule.lastRun;
        if (!manual) rule.lastRun = matched;
        Event event = new Event(rule.name, rule.action, snapshot.now, manual, Result.INTERRUPTED);
        history.add(0, event);
        Event oldest = history.size() > MAX_HISTORY ? history.remove(MAX_HISTORY) : null;
        // Persist consumption before calling the host. Relaunching after a Space switch cannot double-run.
        if (!persist()) {
            rule.lastRun = previousDate;
            history.remove(0);
            if (oldest != null) history.add(oldest);
            return Result.BLOCKED;
        }
        running = true;
        try {
            event.result = applier.apply(rule.action, rule.value) ? Result.APPLIED : Result.FAILED;
        } catch (RuntimeException failed) {
            event.result = Result.FAILED;
        } finally {
            running = false;
        }
        persist();
        return event.result;
    }

    private int index(String id) {
        for (int i = 0; i < rules.size(); i++) if (rules.get(i).id.equals(id)) return i;
        return -1;
    }

    private boolean persist() {
        try {
            JSONArray encoded = new JSONArray(), events = new JSONArray();
            for (Rule rule : rules) encoded.put(rule.encode());
            for (Event event : history) events.put(event.encode());
            String json = new JSONObject().put("schema", 1).put("rules", encoded).put("history", events).toString();
            return json.length() <= MAX_JSON && prefs.edit().putString(KEY, json).commit();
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
