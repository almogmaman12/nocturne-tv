package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

final class LucentThemes {
    static final String[] KEYS = {"lucentAppearance", "lucentReflection", "lucentQuality", "lucentDockWidth",
            "lucentClockFrame", "lucentBrand", "lucentDepth", "dimmingLevel", "theme", "wallpaper",
            "focus", "motion", "appShape", "glassOpacity", "lucentCorners", "lucentType", "lucentShadow"};
    private final SharedPreferences store;

    LucentThemes(Context context) {
        store = context.getSharedPreferences("nocturne_themes" + LocalProfiles.suffix(context), Context.MODE_PRIVATE);
    }

    List<String> names() {
        List<String> names = new ArrayList<>();
        all().keys().forEachRemaining(names::add);
        return names;
    }

    boolean save(String name, JSONObject theme) throws JSONException {
        JSONObject collection = all();
        String key = name.trim();
        if (key.isEmpty() || key.length() > 32 || (!collection.has(key) && collection.length() >= 16)) return false;
        collection.put(key, filter(theme));
        store.edit().putString("themes", collection.toString()).apply();
        return true;
    }

    boolean manage(String name, String target) throws JSONException {
        JSONObject list = all();
        if (!list.has(name) || target != null && (target.trim().isEmpty() || target.trim().length()>32 || list.has(target.trim()))) return false;
        Object value = list.remove(name);
        if (target!=null) list.put(target.trim(),value);
        store.edit().putString("themes",list.toString()).apply();
        return true;
    }

    JSONObject get(String name) { return all().optJSONObject(name); }

    static JSONObject fromProfile(Profile profile) throws JSONException {
        return filter(new JSONObject(profile.json()));
    }

    static JSONObject filter(JSONObject input) throws JSONException {
        JSONObject result = new JSONObject();
        for (String key : KEYS) {
            Object value = input.opt(key);
            if (value instanceof Boolean || value instanceof Number || (value instanceof String && ((String) value).length() <= 64)) {
                if ("wallpaper".equals(key) && ("local".equals(value) || "phone".equals(value))) continue;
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
        try { return new JSONObject(store.getString("themes", "{}")); }
        catch (JSONException unavailable) { return new JSONObject(); }
    }
}
