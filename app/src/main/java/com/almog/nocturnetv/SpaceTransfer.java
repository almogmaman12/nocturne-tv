package com.almog.nocturnetv;

import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;

/** The portable Space format contains launcher appearance and a single Home composition. */
final class SpaceTransfer {
    static final int MAX_SIZE = 32_768;
    private static final String FORMAT = "nocturne-space";
    private static final int SCHEMA = 1;
    private static final String[] FLAGS = {
            "clock", "lucentClockFrame", "lucentBrand", "lucentGreeting", "lucentDepth"
    };

    final String name;
    final HomeLayouts.Layout layout;
    private final JSONObject appearance;

    private SpaceTransfer(String name, HomeLayouts.Layout layout, JSONObject appearance) {
        this.name = name;
        this.layout = layout;
        this.appearance = appearance;
    }

    static SpaceTransfer read(String raw) throws JSONException {
        if (raw == null || raw.isEmpty() || raw.length() > MAX_SIZE)
            throw new JSONException("Invalid Space file size");
        validateDepth(raw);
        org.json.JSONTokener parser = new org.json.JSONTokener(raw);
        Object parsed = parser.nextValue();
        if (!(parsed instanceof JSONObject) || parser.nextClean() != 0)
            throw new JSONException("Invalid Space document");
        JSONObject input = (JSONObject) parsed;
        if (!FORMAT.equals(input.getString("format")) || input.getInt("schema") != SCHEMA)
            throw new JSONException("Unsupported Space format");
        String name = input.getString("name");
        if (name.isEmpty() || name.length() > LocalSpaces.MAX_NAME_LENGTH || name.codePoints()
                .anyMatch(code -> Character.isISOControl(code) || Character.getType(code) == Character.FORMAT))
            throw new JSONException("Invalid Space name");
        JSONObject composition = input.getJSONObject("layout");
        if (composition.getJSONArray("apps").length() > 60
                || composition.getJSONArray("modules").length() > HomeLayouts.MODULES.size()
                || composition.getJSONObject("cells").length() > HomeLayouts.MODULES.size())
            throw new JSONException("Space layout exceeds limits");
        HomeLayouts.Layout layout = portable(HomeLayouts.Layout.read(composition));
        JSONObject appearance = appearance(input.getJSONObject("appearance"));
        return new SpaceTransfer(name, layout, appearance);
    }

    static String export(String name, Profile profile, HomeLayouts.Layout layout) throws JSONException {
        JSONObject safeAppearance = appearance(new JSONObject(profile.json()));
        HomeLayouts.Layout safeLayout = portable(layout == null ? new HomeLayouts.Layout() : layout);
        String raw = new JSONObject().put("format", FORMAT).put("schema", SCHEMA).put("name", name)
                .put("appearance", safeAppearance).put("layout", safeLayout.json()).toString();
        if (raw.length() > MAX_SIZE) throw new JSONException("Space file exceeds size limit");
        return raw;
    }

    private static void validateDepth(String raw) throws JSONException {
        int depth = 0;
        char quote = 0;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
             } else if (c == '/' || c == '#' || c == 39) {
                throw new JSONException("Use JSON syntax");
            } else if (c == '"') {
                quote = c;
            } else if (c == '{' || c == '[') {
                if (++depth > 16) throw new JSONException("Space file exceeds nesting limit");
            } else if (c == '}' || c == ']') {
                if (--depth < 0) throw new JSONException("Invalid Space document");
            }
        }
        if (depth != 0 || quote != 0) throw new JSONException("Unterminated Space document");
    }

    void apply(JSONObject profile) throws JSONException {
        profile.put("wallpaper", "stillwater").put("lucentNightWallpaper", false).put("lucentRotation", "off");
        for (String period : new String[]{"Morning", "Day", "Dusk", "Evening"})
            profile.remove("lucent" + period + "Layout");
        java.util.Iterator<String> keys = appearance.keys();
        while (keys.hasNext()) {
            String name = keys.next();
            profile.put(name, appearance.get(name));
        }
    }

    private static HomeLayouts.Layout portable(HomeLayouts.Layout source) {
        HomeLayouts.Layout layout = source.copy();
        layout.apps.removeIf(id -> !id.matches("[a-zA-Z0-9._]{1,240}"));
        if (!layout.shortcut.matches("[a-zA-Z0-9._]{1,240}")) layout.shortcut = "";
        layout.stacks.entrySet().removeIf(entry -> !layout.modules.contains(entry.getKey()));
        for (java.util.Map.Entry<String,java.util.List<String>> stack : layout.stacks.entrySet()) {
            java.util.List<String> values = stack.getValue();
            values.removeIf(value -> !HomeLayouts.stackLayer(stack.getKey(),value));
            java.util.List<String> clean = new java.util.ArrayList<>(new java.util.LinkedHashSet<>(values));
            values.clear();
            values.addAll(clean.subList(0, Math.min(4, clean.size())));
        }
        layout.stacks.values().removeIf(java.util.List::isEmpty);
        layout.titles.clear();
        layout.note = "";
        layout.countdown = "";
        return layout;
    }

    private static JSONObject appearance(JSONObject input) throws JSONException {
        JSONObject result = new JSONObject();
        for (String[] rule : PhoneDraft.options) {
            String key = rule[0];
            String value = input.optString(key);
            if ("wallpaper".equals(key) && ("local".equals(value) || "phone".equals(value) || "gallery".equals(value))) continue;
            if (Arrays.asList(rule).subList(1, rule.length).contains(value)) result.put(key, value);
        }
        for (String[] rule : PhoneDraft.studio) {
            if ("lucentRotation".equals(rule[0])) continue;
            Object value = input.opt(rule[0]);
            if (value instanceof String && Arrays.asList(rule).subList(1,rule.length).contains(value))
                result.put(rule[0],value);
        }
        for (String key : FLAGS) {
            Object value = input.opt(key);
            if (value instanceof Boolean) result.put(key, value);
        }
        ThemeColors.copy(input,result);
        String wallpaper = result.optString("wallpaper");
        if (!wallpaper.isEmpty()) {
            for (String key : PhoneDraft.tuning) {
                String setting = "wallTuning." + wallpaper + "." + key;
                String value = input.optString(setting);
                if (value.matches("[0-9]{1,2}|100")) result.put(setting, value);
            }
        }
        return result;
    }
}
