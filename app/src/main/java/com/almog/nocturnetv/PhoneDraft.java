package com.almog.nocturnetv;

import java.util.*;
import org.json.*;

/** Only the editable, portable subset crosses the LAN. Never serialize Profile to a client. */
final class PhoneDraft {
    static final String[][] options = {
        {"theme","ice","mint","violet","amber"}, {"lucentAppearance","auto","dark","light"},
        {"lucentReflection","normal","soft"}, {"motion","standard","slow","fast"},
        {"wallpaper","aurora","stillwater","tideline","obsidian","porcelain","dusk","local","solid","phone","gallery"},
        {"lucentQuality","balanced","efficient","ultra"},
        {"clockStyle","device","12","24"}, {"glassOpacity","standard","clear","airy"},
        {"lucentCorners","round","soft","crisp"}, {"lucentType","system","compact","serif"}, {"lucentShadow","none","soft"}
    };
    static final String[] toggles = {"clock","lucentClockFrame","lucentBrand","lucentGreeting","lucentDepth","lucentNightWallpaper"};
    // Optional keys keep already paired browsers compatible after an in-place upgrade.
    static final String[][] studio = {
        {"lucentTextScale","100","90","110","120"}, {"lucentTextWeight","default","medium","bold"},
        {"liveLight","off","drift","dawn","moonlight"}, {"lucentRotation","off","hour","day","library15","library60","libraryDay"}
    };
    private static final String[] studioFlags = {"lucentHighContrast","reduceMotion","lucentIsland","lucentIslandPrivacy"};
    static final String[] tuning = {"exposure","contrast","saturation","zoom","panX","panY","tint","shade","vignette","blur","gradient"};
    final JSONObject settings;
    final HomeLayouts.Layout layout;
    final String name, themeName;

    static JSONObject read(Profile profile) throws JSONException {
        JSONObject obj = new JSONObject();
        for (String[] rule : options) {
            String value = profile.get(rule[0],rule[1]);
            obj.put(rule[0], Arrays.asList(rule).subList(1,rule.length).contains(value) ? value : rule[1]);
        }
        for (String[] rule : studio) obj.put(rule[0],readOption(profile,rule));
        for (String flag : studioFlags) obj.put(flag,profile.enabled(flag,false));
        for (String flag : toggles) obj.put(flag,profile.enabled(flag,"clock".equals(flag)));
        for (String key : tuning) {
            String raw = profile.get("wallTuning."+obj.getString("wallpaper")+"."+key,"50");
            obj.put(key,raw.matches("[0-9]{1,2}|100") ? Integer.parseInt(raw) : 50);
        }
        obj.put("palette",ThemeColors.read(profile));
        obj.put("lucentControlApps",new JSONArray(profile.list("lucentControlApps")));
        JSONObject folders = new JSONObject();
        for (String folder : profile.categoriesList()) folders.put(folder,new JSONArray(profile.categoryApps(folder)));
        obj.put("folders",folders);
        return obj;
    }

    static String cleanName(String raw) {
        String name=raw.trim();
        return name.length()>40 || name.matches("(?s).*[\\p{Cntrl}\\u202a-\\u202e\\u2066-\\u2069].*")?"":name;
    }
    static void require(boolean ok) throws JSONException { if (!ok) throw new JSONException("Invalid draft"); }
    static List<String> ids(JSONArray input, Set<String> allowed, List<String> previous, int max) throws JSONException {
        require(input.length() <= Math.max(previous.size(),max));
        List<String> result = new ArrayList<>();
        for (int i = 0; i < input.length(); i++) {
            String value = input.getString(i);
            require((allowed.contains(value) || previous.contains(value)) && !result.contains(value));
            result.add(value);
        }
        return result;
    }

    PhoneDraft(JSONObject request, Profile profile, HomeLayouts layouts, Set<String> allowed, LucentThemes themes) throws JSONException {
        name = request.getString("name").trim();
        themeName = request.optString("themeName").trim();
        require(!name.isEmpty() && name.length() <= 32 && themeName.length() <= 32);
        require(!layouts.names().contains(name) || request.optBoolean("replace"));
        require(layouts.names().contains(name) || layouts.names().size() < HomeLayouts.MAX_LAYOUTS);
        require(themeName.isEmpty() || (themes.names().size()<16 && !themes.names().contains(themeName)));
        JSONObject input = request.getJSONObject("settings");
        require(input.toString().length() <= 90000);
        JSONObject folders = input.getJSONObject("folders");
        AppFolders changes = new AppFolders(profile.json());
        for (Iterator<String> it=folders.keys(); it.hasNext();) {
            String folder=it.next();
            if (!profile.categoriesList().contains(folder)) changes.create(folder);
            changes.setMembers(folder,ids(folders.getJSONArray(folder),allowed,profile.categoryApps(folder),60));
        }
        settings = new JSONObject(changes.json());
        if (input.has("palette")) {
            JSONObject colors=input.getJSONObject("palette");
            for (Iterator<String> it=colors.keys();it.hasNext();) {
                String key=it.next();
                require(ThemeColors.valid(key,colors.opt(key)));
            }
            if ("custom".equals(colors.optString("accentMode")))
                require(ThemePalette.validHex(colors.optString("accentHex")));
            ThemeColors.copy(colors,settings);
        }
        if(input.has("names")){
            JSONObject names=input.getJSONObject("names");
            for(Iterator<String> keys=names.keys();keys.hasNext();){
                String id=keys.next();
                String value=names.getString(id);
                require(allowed.contains(id)&&cleanName(value).equals(value));
                if(value.isEmpty())settings.remove("appName."+id);
                else settings.put("appName."+id,value);
            }
        }
        if(input.has("stars")){
            List<String> visible=ids(input.getJSONArray("stars"),allowed,Collections.emptyList(),512);
            List<String> favorites=profile.list("favorites");
            favorites.removeIf(id->allowed.contains(id)&&!visible.contains(id));
            for(String id:visible)if(!favorites.contains(id))favorites.add(id);
            require(favorites.size()<=512);
            settings.put("favorites",new JSONArray(favorites));
        }
        List<String> controls = ids(input.getJSONArray("lucentControlApps"),allowed,profile.list("lucentControlApps"),4);
        settings.put("lucentControlApps",new JSONArray(controls));
        for (String[] rule : options) {
            String value = input.getString(rule[0]);
            require(Arrays.asList(rule).subList(1,rule.length).contains(value));
            if ("gallery".equals(value)) require(value.equals(readOption(profile,rule)));
            if (!value.equals(readOption(profile,rule))) settings.put(rule[0],value);
        }
        for (String[] rule : studio) {
            if (!input.has(rule[0])) continue;
            Object value = input.get(rule[0]);
            require(value instanceof String && Arrays.asList(rule).subList(1,rule.length).contains(value));
            if (((String)value).startsWith("library")) require(value.equals(readOption(profile,rule)));
            if (!value.equals(readOption(profile,rule))) settings.put(rule[0],value);
        }
        for (String flag : studioFlags) {
            if (!input.has(flag)) continue;
            require(input.get(flag) instanceof Boolean);
            if (input.getBoolean(flag) != profile.enabled(flag,false)) settings.put(flag,input.getBoolean(flag));
        }
        for (String flag : toggles) settings.put(flag,input.getBoolean(flag));
        for (String key : tuning) {
            int v = input.getInt(key);
            require(v>=0 && v<=100);
            settings.put("wallTuning."+input.getString("wallpaper")+"."+key,String.valueOf(v));
        }
        require(settings.toString().length()<=Profile.MAX_SIZE);
        JSONObject raw=request.getJSONObject("layout");
        require(raw.toString().length()<=24000);
        layout=HomeLayouts.Layout.read(raw);
        for (String field : new String[]{"titles","stacks","colors","opacity","intervals"}) {
            if (!raw.has(field)) continue;
            JSONObject map = raw.getJSONObject(field);
            require(map.length() <= HomeLayouts.MODULES.size());
            for (Iterator<String> keys = map.keys(); keys.hasNext();) {
                String key = keys.next();
                require(layout.modules.contains(key));
                if (field.equals("intervals")) {
                    require(map.get(key) instanceof String && map.getString(key).equals(layout.intervals.get(key)));
                } else if (field.equals("colors") || field.equals("opacity")) {
                    Map<String,String> selected = field.equals("colors") ? layout.colors : layout.opacity;
                    require(map.get(key) instanceof String && map.getString(key).equals(selected.get(key)));
                } else if (field.equals("titles")) {
                    require(map.get(key) instanceof String && map.getString(key).equals(layout.titles.get(key)));
                } else {
                    JSONArray layers = map.getJSONArray(key);
                    require(layers.length() <= 4);
                    Set<String> seen = new HashSet<>();
                    for (int i=0;i<layers.length();i++) {
                        String layer = layers.getString(i);
                        require(HomeLayouts.stackLayer(key,layer) && seen.add(layer));
                    }
                }
            }
        }
        require(layout.modules.size()==raw.getJSONArray("modules").length());
        for (String key : layout.modules) {
            HomeGrid.Cell cell = layout.cells.get(key);
            require(cell!=null && cell.encode().equals(raw.getJSONObject("cells").getString(key)));
        }
        Set<String> tokens = new HashSet<>(allowed);
        for (Iterator<String> it=folders.keys(); it.hasNext();) tokens.add("folder:"+it.next());
        HomeLayouts.Layout old = layouts.snapshot(name);
        if (old != null) for (String key : layout.modules) {
            if (!raw.has("intervals") && old.intervals.containsKey(key)) layout.intervals.put(key,old.intervals.get(key));
            if (!raw.has("colors") && old.colors.containsKey(key)) layout.colors.put(key,old.colors.get(key));
            if (!raw.has("opacity") && old.opacity.containsKey(key)) layout.opacity.put(key,old.opacity.get(key));
        }
        ids(raw.getJSONArray("apps"),tokens,old==null ? Collections.emptyList() : old.apps,60);
        require(layout.apps.size()==raw.getJSONArray("apps").length());
    }

    private static String readOption(Profile profile, String[] rule) {
        String current = profile.get(rule[0],rule[1]);
        return Arrays.asList(rule).subList(1,rule.length).contains(current) ? current : rule[1];
    }
}
