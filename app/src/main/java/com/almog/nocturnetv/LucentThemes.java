package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

final class LucentThemes {
    static final String[] KEYS = {"lucentAppearance", "lucentReflection", "lucentQuality", "lucentDockWidth",
            "lucentClockFrame", "lucentBrand", "lucentDepth", "dimmingLevel", "theme", "wallpaper",
            "focus", "motion", "appShape", "glassOpacity", "lucentCorners", "lucentType", "lucentShadow","lucentTextScale","lucentTextWeight","liveLight"};
    private final SharedPreferences store;

    LucentThemes(Context context) {
        store = context.getSharedPreferences("nocturne_themes" + LocalSpaces.suffix(context), Context.MODE_PRIVATE);
    }

    List<String> names() {
        List<String> names = new ArrayList<>();
        all().keys().forEachRemaining(names::add);
        return names;
    }

    boolean save(String name, JSONObject theme) throws JSONException {
        if (name == null || theme == null) return false;
        String key = name.trim();
        if (!validName(key)) return false;
        JSONObject appearance = filter(theme);
        if (appearance.length() == 0) return false;
        synchronized (store) {
            Map<String, ?> before = store.getAll();
            JSONObject primary = readLibrary(before.get("themes"));
            JSONObject collection = primary != null ? primary : fallback(before);
            if (collection.has(key) || collection.length() >= 16) return false;
            collection.put(key, appearance);
            return HomeLayouts.commitLibrary(store, before, "themes", primary != null, collection.toString());
        }
    }

    boolean manage(String name, String target) throws JSONException {
        if (name == null) return false;
        String next = target == null ? null : target.trim();
        if (next != null && !validName(next)) return false;
        synchronized (store) {
            Map<String, ?> before = store.getAll();
            JSONObject primary = readLibrary(before.get("themes"));
            JSONObject collection = primary != null ? primary : fallback(before);
            if (!collection.has(name) || next != null && collection.has(next)) return false;
            Object value = collection.remove(name);
            if (next != null) collection.put(next, value);
            return HomeLayouts.commitLibrary(store, before, "themes", primary != null, collection.toString());
        }
    }

    JSONObject get(String name) { return all().optJSONObject(name); }

    static JSONObject fromProfile(Profile profile) throws JSONException {
        return filter(new JSONObject(profile.json()));
    }

    static boolean validName(String name) {
        return name!=null && !name.trim().isEmpty() && name.length()<=32
                && !name.matches("(?s).*[\\p{Cntrl}\\u202a-\\u202e\\u2066-\\u2069].*");
    }

    static JSONObject schedule(String name,String from,String until,JSONObject theme) throws JSONException {
        if (!validName(name) || WallpaperCycle.minutes(from,-1)<0 || WallpaperCycle.minutes(until,-1)<0
                || from.equals(until) || theme==null) throw new JSONException("Invalid theme schedule");
        JSONObject appearance=filter(theme);
        if (appearance.length()==0) throw new JSONException("Empty theme");
        return new JSONObject().put("name",name).put("from",from).put("until",until).put("appearance",appearance);
    }

    static JSONObject checkedSchedule(JSONObject value) throws JSONException {
        if (value==null) return null;
        return schedule(value.getString("name"),value.getString("from"),value.getString("until"),
                value.getJSONObject("appearance"));
    }

    static JSONObject active(JSONObject value,int minute) {
        if (value==null || !WallpaperCycle.active(minute,WallpaperCycle.minutes(value.optString("from"),-1),
                WallpaperCycle.minutes(value.optString("until"),-1))) return null;
        try { return checkedSchedule(value).getJSONObject("appearance"); }
        catch (JSONException invalid) { return null; }
    }

    static JSONObject filter(JSONObject input) throws JSONException {
        JSONObject result = new JSONObject();
        ThemeColors.copy(input,result);
        for (String key : KEYS) {
            Object value = input.opt(key);
            if (value instanceof Boolean || value instanceof Number || (value instanceof String && ((String) value).length() <= 64)) {
                if ("wallpaper".equals(key) && (!(value instanceof String) || !((String)value).matches("aurora|stillwater|tideline|obsidian|porcelain|dusk|solid"))) continue;
                result.put(key, value);
            }
        }
        String wallpaper = result.optString("wallpaper");
        if (wallpaper.matches("aurora|stillwater|tideline|obsidian|porcelain|dusk|solid")) {
            for (String control : new String[]{"exposure","contrast","saturation","zoom","panX","panY","blur","tint","shade","vignette","gradient"}) {
                String setting = "wallTuning."+wallpaper+"."+control;
                if (input.optString(setting).matches("[0-9]{1,2}|100")) result.put(setting,input.optString(setting));
            }
        }
        return result;
    }

    private JSONObject all() {
        synchronized (store) {
            Map<String, ?> values = store.getAll();
            JSONObject primary = readLibrary(values.get("themes"));
            return primary != null ? primary : fallback(values);
        }
    }

    private static JSONObject fallback(Map<String, ?> values) {
        JSONObject previous = readLibrary(values.get("previous"));
        return previous == null ? new JSONObject() : previous;
    }

    private static JSONObject readLibrary(Object value) {
        if (!(value instanceof String)) return null;
        String raw = (String) value;
        if (raw.isEmpty() || raw.length() > HomeLayouts.MAX_LIBRARY_SIZE) return null;
        try {
            JSONObject themes = new JSONObject(raw);
            if (themes.length() > 16) return null;
            for (Iterator<String> names = themes.keys(); names.hasNext();) {
                if (themes.optJSONObject(names.next()) == null) return null;
            }
            return themes;
        } catch (JSONException | StackOverflowError invalid) {
            return null;
        }
    }
}
