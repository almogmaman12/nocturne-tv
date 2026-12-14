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
            "focus", "motion", "appShape"};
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

    JSONObject get(String name) { return all().optJSONObject(name); }

    static JSONObject fromProfile(Profile profile) throws JSONException {
        return filter(new JSONObject(profile.json()));
    }

    static JSONObject filter(JSONObject input) throws JSONException {
        JSONObject result = new JSONObject();
        for (String key : KEYS) {
            Object value = input.opt(key);
            if (value instanceof Boolean || value instanceof Number || (value instanceof String && ((String) value).length() <= 64)) {
                if ("wallpaper".equals(key) && "local".equals(value)) continue;
                result.put(key, value);
            }
        }
        return result;
    }

    private JSONObject all() {
        try { return new JSONObject(store.getString("themes", "{}")); }
        catch (JSONException unavailable) { return new JSONObject(); }
    }
}
