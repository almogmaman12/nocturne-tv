package com.almog.nocturnetv;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The Companion can manage profile-local drafts without executing or enabling routines. */
final class PhoneRoutines {
    private static final String REVISION_SCOPE = UUID.randomUUID().toString();
    private static final EnumSet<RoutineEngine.Action> ACTIONS = EnumSet.of(
            RoutineEngine.Action.LAYOUT, RoutineEngine.Action.THEME, RoutineEngine.Action.WALLPAPER,
            RoutineEngine.Action.SPACE, RoutineEngine.Action.AMBIENT, RoutineEngine.Action.CONTROL_SHORTCUT);

    private PhoneRoutines() {}

    static boolean handles(String op) {
        return "routines".equals(op) || "routine-save".equals(op)
                || "routine-disable".equals(op) || "routine-delete".equals(op);
    }

    static JSONObject command(JSONObject request, RoutineEngine engine, String profile,
            Function<RoutineEngine.Action,Map<String,String>> options, Map<String,String> spaces,
            boolean writable) throws Exception {
        String op = string(request, "op");
        require(handles(op));
        Snapshot current = new Snapshot(engine, profile, options, spaces, writable);
        if ("routines".equals(op)) return current.json;
        require(request.toString().length() <= 4096 && current.writable
                && profile.equals(string(request, "profile"))
                && current.json.getString("revision").equals(string(request, "revision")));
        if ("routine-save".equals(op)) {
            require(request.length() == 5 && Boolean.TRUE.equals(request.opt("reviewed")));
            JSONObject draft = request.getJSONObject("draft");
            RoutineEngine.Rule existing = current.find(string(draft, "id"));
            require(existing == null || !existing.enabled && editable(existing));
            RoutineEngine.Rule rule = parse(draft, existing, current);
            require(engine.save(rule));
        } else {
            require(request.length() == 5 && Boolean.TRUE.equals(request.opt("confirmed")));
            RoutineEngine.Rule rule = current.find(string(request, "id"));
            require(rule != null);
            if ("routine-disable".equals(op)) {
                require(rule.enabled);
                rule.enabled = false;
                require(engine.save(rule));
            } else {
                require(!rule.enabled && engine.remove(rule.id));
            }
        }
        return new Snapshot(engine, profile, options, spaces, writable).json;
    }

    private static RoutineEngine.Rule parse(JSONObject draft, RoutineEngine.Rule existing, Snapshot current)
            throws JSONException {
        require(draft.length() == 11);
        RoutineEngine.Rule rule = existing == null ? new RoutineEngine.Rule() : existing;
        rule.name = string(draft, "name").trim();
        rule.enabled = false;
        Object manual = draft.get("manual");
        require(manual instanceof Boolean);
        rule.manual = (Boolean) manual;
        rule.days = integer(draft, "days", 1, RoutineEngine.EVERY_DAY);
        rule.start = integer(draft, "start", -1, 1439);
        rule.end = integer(draft, "end", -1, 1439);
        rule.priority = integer(draft, "priority", 0, RoutineEngine.MAX_PRIORITY);
        rule.spaceId = integer(draft, "space", -1, 1_000_000);
        require(rule.spaceId == -1 || current.spaces.has(Integer.toString(rule.spaceId)));
        rule.playback = integer(draft, "playback", 0, 2);
        rule.network = integer(draft, "network", 0, 2);
        JSONArray input = draft.getJSONArray("steps");
        require(input.length() >= 1 && input.length() <= RoutineEngine.MAX_STEPS);
        List<RoutineEngine.Step> steps = new ArrayList<>();
        for (int i = 0; i < input.length(); i++) {
            JSONObject item = input.getJSONObject(i);
            require(item.length() == 2);
            String actionName = string(item, "action"), value = string(item, "value");
            JSONObject targets = current.targets.optJSONObject(actionName);
            require(targets != null && targets.has(value));
            steps.add(new RoutineEngine.Step(RoutineEngine.Action.valueOf(actionName), value));
        }
        rule.setSteps(steps);
        return rule;
    }

    private static boolean editable(RoutineEngine.Rule rule) {
        return rule.returnedFrom.isEmpty() && ACTIONS.contains(rule.action);
    }

    private static JSONObject encode(RoutineEngine.Rule rule, boolean includeSteps) throws JSONException {
        JSONArray steps = new JSONArray();
        if (includeSteps) for (RoutineEngine.Step step : rule.steps()) {
            steps.put(new JSONObject().put("action", step.action.name()).put("value", step.value));
        }
        return new JSONObject().put("id", rule.id).put("name", rule.name).put("enabled", rule.enabled)
                .put("editable", editable(rule)).put("manual", rule.manual).put("days", rule.days)
                .put("start", rule.start).put("end", rule.end).put("priority", rule.priority)
                .put("space", rule.spaceId).put("playback", rule.playback).put("network", rule.network)
                .put("steps", steps);
    }

    private static final class Snapshot {
        final JSONObject json, spaces, targets;
        final List<RoutineEngine.Rule> rules;
        final boolean writable;

        Snapshot(RoutineEngine engine, String profile, Function<RoutineEngine.Action,Map<String,String>> options,
                Map<String,String> spaceOptions, boolean writable) throws Exception {
            boolean available = engine != null && engine.available();
            this.writable = available && writable;
            rules = available ? engine.rules() : java.util.Collections.emptyList();
            targets = new JSONObject();
            spaces = new JSONObject();
            if (available) {
                for (Map.Entry<String,String> item : spaceOptions.entrySet()) {
                    if (item.getKey().matches("0|[1-9][0-9]{0,5}|1000000"))
                        spaces.put(item.getKey(), item.getValue());
                }
                for (RoutineEngine.Action action : ACTIONS) {
                    JSONObject values = new JSONObject();
                    for (Map.Entry<String,String> item : options.apply(action).entrySet()) {
                        if (new RoutineEngine.Step(action, item.getKey()).valid())
                            values.put(item.getKey(), item.getValue());
                    }
                    targets.put(action.name(), values);
                }
            }
            JSONArray list = new JSONArray(), protectedRules = new JSONArray();
            for (RoutineEngine.Rule rule : rules) {
                list.put(encode(rule, editable(rule)));
                if (!editable(rule))
                    protectedRules.put(encode(rule, true).put("returnedFrom", rule.returnedFrom));
            }
            json = new JSONObject().put("profile", profile).put("available", available)
                    .put("rules", list).put("targets", targets).put("spaces", spaces)
                    .put("maxRules", RoutineEngine.MAX_RULES).put("maxSteps", RoutineEngine.MAX_STEPS);
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((REVISION_SCOPE + json + protectedRules).getBytes(StandardCharsets.UTF_8));
            json.put("revision", java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest))
                    .put("writable", this.writable);
        }

        RoutineEngine.Rule find(String id) throws JSONException {
            if (id.isEmpty()) return null;
            for (RoutineEngine.Rule rule : rules) {
                if (rule.id.equals(id)) return rule;
            }
            throw new JSONException("Routine changed");
        }
    }

    private static String string(JSONObject input, String key) throws JSONException {
        Object value = input.get(key);
        require(value instanceof String);
        return (String) value;
    }

    private static int integer(JSONObject input, String key, int min, int max) throws JSONException {
        Object value = input.get(key);
        require(value instanceof Integer || value instanceof Long);
        long number = ((Number) value).longValue();
        require(number >= min && number <= max);
        return (int) number;
    }

    private static void require(boolean ok) throws JSONException {
        if (!ok) throw new JSONException("Invalid or stale routine request");
    }
}
