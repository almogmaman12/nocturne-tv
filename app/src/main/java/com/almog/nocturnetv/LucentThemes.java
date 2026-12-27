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
        JSONObject collection = all();
        String key = name.trim();
        if (!validName(key) || collection.has(key) || collection.length() >= 16) return false;
        collection.put(key, filter(theme));
        persist(collection);
        return true;
    }

    boolean manage(String name, String target) throws JSONException {
        JSONObject list = all();
        if (!list.has(name) || target != null && (!validName(target.trim()) || list.has(target.trim()))) return false;
        Object value = list.remove(name);
        if (target!=null) list.put(target.trim(),value);
        persist(list);
        return true;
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

    private void persist(JSONObject themes) {
        String next=themes.toString();
        String before=all().toString();
        if(!before.equals(next))store.edit().putString("previous",store.contains("themes")?before:next).putString("themes",next).apply();
    }

    private JSONObject all() {
        for(String slot:new String[]{"themes","previous"})try{
            String raw=store.getString(slot,"");
            if(raw.isEmpty()||raw.length()>200000)continue;
            JSONObject themes=new JSONObject(raw);
            if(themes.length()>16)continue;
            for(Iterator<String> keys=themes.keys();keys.hasNext();)themes.getJSONObject(keys.next());
            return themes;
        }catch(JSONException|ClassCastException ignored){}
        return new JSONObject();
    }
}
