package com.almog.nocturnetv;

import android.content.Context;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class PhoneRoutineFixtures {
    private static int checks;
    private final Context context = new Context();
    private final Map<String,String> wallpapers = new LinkedHashMap<>();
    private final Map<String,String> spaces = new LinkedHashMap<>();
    private RoutineEngine engine = new RoutineEngine(context);

    private PhoneRoutineFixtures() {
        wallpapers.put("dusk", "Dusk");
        wallpapers.put("solid", "Solid");
        spaces.put("0", "Original Home");
        spaces.put("2", "Cinema");
    }

    private static void check(boolean value, String description) {
        checks++;
        if (!value) throw new AssertionError(description);
    }

    private Map<String,String> options(RoutineEngine.Action action) {
        switch (action) {
            case LAYOUT: return Collections.singletonMap("Cinema", "Cinema");
            case WALLPAPER: return wallpapers;
            case AMBIENT: return Collections.singletonMap("black", "Night clock");
            case SPACE: return spaces;
            case OPEN_APP:
            case CONTROL_SHORTCUT: return Collections.singletonMap("org.test.player", "Player");
            default: return Collections.emptyMap();
        }
    }

    private JSONObject command(JSONObject request, boolean writable) throws Exception {
        return PhoneRoutines.command(request, engine, LocalProfiles.current(context), this::options, spaces, writable);
    }

    private JSONObject state() throws Exception { return command(new JSONObject().put("op", "routines"), true); }

    private static JSONObject request(JSONObject state, String op) throws Exception {
        return new JSONObject().put("op", op).put("profile", state.getString("profile"))
                .put("revision", state.getString("revision"));
    }

    private static JSONObject draft(String id, String name) throws Exception {
        return new JSONObject().put("id", id).put("name", name).put("manual", false).put("days", 17)
                .put("start", 1320).put("end", 120).put("priority", 2).put("space", 2).put("network", 1)
                .put("playback", 2).put("steps", new JSONArray().put(step("WALLPAPER", "dusk")).put(step("AMBIENT", "black")));
    }

    private static JSONObject step(String action, String value) throws Exception {
        return new JSONObject().put("action", action).put("value", value);
    }

    private static JSONObject save(JSONObject state, JSONObject draft) throws Exception {
        return request(state, "routine-save").put("draft", draft).put("reviewed", true);
    }

    private static JSONObject confirm(JSONObject state, String op, String id) throws Exception {
        return request(state, op).put("id", id).put("confirmed", true);
    }

    private void rejects(JSONObject request, String description) throws Exception {
        rejects(request, true, description);
    }

    private void rejects(JSONObject request, boolean writable, String description) throws Exception {
        boolean rejected = false;
        try { command(request, writable); }
        catch (JSONException invalid) { rejected = true; }
        check(rejected, description);
    }

    private void drafts() throws Exception {
        JSONObject before = state();
        check(before.getJSONArray("rules").length() == 0, "Fresh state");
        check(!before.getJSONObject("targets").has("OPEN_APP"), "No app launch options");
        check(before.getJSONObject("targets").getJSONObject("CONTROL_SHORTCUT").has("org.test.player"), "Visible shortcut");
        check(!PhoneRoutines.handles("routine-enable") && !PhoneRoutines.handles("routine-run"), "TV-only operation");
        rejects(save(before, draft("", "Cinema")).put("reviewed", false), "Review required");
        rejects(save(before, draft("", "Cinema")).put("reviewed", "true"), "Review type");
        rejects(save(before, draft("", "Cinema")).put("profile", "Other"), "Profile mismatch");
        rejects(save(before, draft("", "Cinema")), false, "Read-only host");
        rejects(save(before, draft("", "Cinema").put("enabled", true)), "No enabling field");
        rejects(save(before, draft("missing", "Cinema")), "Unknown routine");
        rejects(save(before, draft("", "Cinema").put("space", 44)), "Unavailable Space condition");
        rejects(save(before, draft("", "Cinema").put("days", 0)), "Empty day set");
        rejects(save(before, draft("", "Cinema").put("days", "17")), "Numeric type required");
        rejects(save(before, draft("", "Cinema").put("start", 120)), "Empty time interval");
        rejects(save(before, draft("", "Cinema").put("end", -1)), "Incomplete time interval");
        rejects(save(before, draft("", "Cinema").put("playback", 3)), "Unknown playback condition");
        rejects(save(before, draft("", "Cinema").put("network", -1)), "Unknown network condition");
        rejects(save(before, draft("", "Cinema").put("steps", new JSONArray())), "No actions");
        rejects(save(before, draft("", "Cinema").put("steps", new JSONArray()
                .put(step("LAYOUT", "Cinema")).put(step("LAYOUT", "Cinema")))), "Duplicate actions");
        rejects(save(before, draft("", "Cinema").put("steps", new JSONArray()
                .put(step("SPACE", "2")).put(step("LAYOUT", "Cinema")))), "Space action is standalone");
        for (String action : new String[]{"OPEN_APP", "POWER", "NETWORK", "INTENT"}) {
            rejects(save(before, draft("", "Cinema").put("steps", new JSONArray()
                    .put(step(action, "org.test.player")))), "Reject " + action);
        }
        rejects(save(before, draft("", "Cinema").put("steps", new JSONArray()
                .put(step("CONTROL_SHORTCUT", "org.test.hidden")))), "Reject hidden shortcut");
        rejects(save(before, draft("", "Cinema").put("steps", new JSONArray()
                .put(step("WALLPAPER", "lost")))), "Reject disappeared wallpaper");

        JSONObject saved = command(save(before, draft("", "  Cinema  ")), true);
        JSONObject row = saved.getJSONArray("rules").getJSONObject(0);
        check(row.getString("name").equals("Cinema"), "Trimmed name");
        check(!row.getBoolean("enabled") && !row.getBoolean("manual") && row.getBoolean("editable"), "Disabled automatic draft");
        check(row.getInt("days") == 17 && row.getInt("start") == 1320 && row.getInt("end") == 120
                && row.getInt("space") == 2 && row.getInt("network") == 1 && row.getInt("playback") == 2
                && row.getInt("priority") == 2 && row.getJSONArray("steps").length() == 2, "Round-trip conditions and steps");
        String id = row.getString("id");
        rejects(save(before, draft("", "Stale")), "Stale revision");
        engine = new RoutineEngine(context);
        check(state().getString("revision").equals(saved.getString("revision")), "Persistent revision");
        RoutineEngine.Snapshot at = new RoutineEngine.Snapshot(ZonedDateTime.parse("2026-12-21T23:00+02:00"), 2, false, true);
        check(engine.evaluate(at, (action,value) -> { throw new AssertionError("Disabled rule ran"); }) == RoutineEngine.Result.NONE,
                "Disabled rule cannot evaluate");
        check(engine.history().isEmpty(), "Edits do not write execution history");

        wallpapers.remove("dusk");
        JSONObject changed = state();
        check(!changed.getString("revision").equals(saved.getString("revision")), "Target change invalidates revision");
        rejects(save(saved, draft(id, "Stale targets")), "Changed target set");
        rejects(save(changed, draft(id, "Unavailable target")), "Unavailable existing target cannot be resaved");
        JSONObject manual = draft(id, "Night").put("manual", true).put("days", 127).put("start", -1).put("end", -1)
                .put("priority", 0).put("steps", new JSONArray().put(step("WALLPAPER", "solid"))
                        .put(step("CONTROL_SHORTCUT", "org.test.player")));
        JSONObject edited = command(save(changed, manual), true);
        check(edited.getJSONArray("rules").getJSONObject(0).getString("id").equals(id), "Update same draft");
        RoutineEngine.Rule rule = new RoutineEngine(context).rules().get(0);
        check(rule.manual && !rule.enabled && rule.days == 127 && rule.steps().size() == 2, "Disabled manual scene reload");

        rule.enabled = true;
        check(engine.save(rule), "TV can enable");
        JSONObject enabled = state();
        rejects(save(enabled, manual), "No overwrite of enabled rule");
        rejects(confirm(enabled, "routine-delete", id), "Disable a rule before deleting it");
        rejects(confirm(enabled, "routine-disable", id).put("confirmed", false), "Explicit disable");
        JSONObject disabled = command(confirm(enabled, "routine-disable", id), true);
        check(!disabled.getJSONArray("rules").getJSONObject(0).getBoolean("enabled"), "Disable existing rule");
        rejects(confirm(enabled, "routine-delete", id), "Stale delete");
        rejects(confirm(disabled, "routine-delete", id).put("confirmed", "true"), "Explicit delete");
        check(command(confirm(disabled, "routine-delete", id), true).getJSONArray("rules").length() == 0, "Confirmed delete");
        check(new RoutineEngine(context).rules().isEmpty(), "Deleted rule stays gone");
    }

    private void protectedRules() throws Exception {
        RoutineEngine.Rule app = new RoutineEngine.Rule();
        app.name = "TV app";
        app.enabled = true;
        app.action = RoutineEngine.Action.OPEN_APP;
        app.value = "org.private.target";
        check(engine.save(app), "TV-only rule available");
        RoutineEngine.Rule returned = new RoutineEngine.Rule();
        returned.name = "On return";
        returned.manual = false;
        returned.returnedFrom = "org.private.return";
        returned.action = RoutineEngine.Action.WALLPAPER;
        returned.value = "solid";
        check(engine.save(returned), "App-return rule available");
        JSONObject both = state();
        check(!both.toString().contains("org.private") && !both.toString().contains("OPEN_APP")
                && !both.toString().contains("returnedFrom") && !both.toString().contains("session"),
                "Phone state contains only visible routine fields");
        check(!both.getJSONArray("rules").getJSONObject(1).getBoolean("editable"), "App-return rule is TV-only");
        rejects(save(both, draft(returned.id, "Override")), "No overwrite of TV-only rule");
        returned.returnedFrom = "org.private.changed";
        check(engine.save(returned), "TV can edit a protected rule");
        rejects(confirm(both, "routine-delete", returned.id), "Revision detects a protected edit");
        JSONObject disabled = command(confirm(state(), "routine-disable", app.id), true);
        check(!disabled.getJSONArray("rules").getJSONObject(0).getBoolean("enabled"), "Disable TV-only rule");
        check(LocalProfiles.select(context, "Cinema", true), "Switch active profile");
        JSONObject profileState = state();
        check(!profileState.getBoolean("available") && !profileState.getBoolean("writable"), "Old engine unavailable");
        rejects(save(profileState, draft("", "Blocked")), "Cannot write with stale profile engine");
        engine = new RoutineEngine(context);
        JSONObject cinema = state();
        check(cinema.getString("profile").equals("Cinema") && cinema.getJSONArray("rules").length() == 0,
                "Profile-local visibility");
        rejects(save(disabled, draft("", "Wrong profile")), "Previous profile cannot be edited");
        check(LocalProfiles.select(context, "Home", false), "Return to Home profile");
        engine = new RoutineEngine(context);
        check(state().getJSONArray("rules").length() == 2, "Original profile definitions persisted");
    }

    public static void main(String[] args) throws Exception {
        PhoneRoutineFixtures tests = new PhoneRoutineFixtures();
        tests.drafts();
        tests.protectedRules();
        System.out.println("Companion routine checks: " + checks);
    }
}
