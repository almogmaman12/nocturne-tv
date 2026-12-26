package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Local launcher composition. Account and integration state live outside this schema. */
final class HomeLayouts {
    static final List<String> MODULES = Arrays.asList("network", "system", "recent", "calendar", "text", "clock", "folders", "playing", "storage", "date", "countdown", "favorites",
            "weather", "temperature", "hourly", "forecast", "frequent", "shortcut", "resume", "latest", "analog",
            "ip", "cpu", "server", "sensor", "photos", "spaces", "routines", "controls", "music");
    static boolean stackLayer(String base, String key) {
        return MODULES.contains(key) && !key.equals(base) && !"text".equals(key)
                && !"countdown".equals(key) && !"shortcut".equals(key);
    }

    static final int MAX_LAYOUTS = 12;
    private static final int SCHEMA = 1;
    private final SharedPreferences store;
    private final Map<String, Layout> library = new LinkedHashMap<>();
    private String active = "";

    static final class Layout {
        final List<String> apps = new ArrayList<>();
        final List<String> modules = new ArrayList<>();
        final Set<String> wide = new LinkedHashSet<>();
        final Set<String> bottomModules = new LinkedHashSet<>();
        final Map<String,HomeGrid.Cell> cells = new LinkedHashMap<>();
        final Map<String, List<String>> stacks = new LinkedHashMap<>();
        static final List<String> REFRESHABLE = Arrays.asList("ip","system","storage","server","photos");
        static final List<String> SECONDS = Arrays.asList("15","30","60","120");
        final Map<String,String> intervals = new LinkedHashMap<>();
        static final List<String> COLORS = Arrays.asList("ice","mint","violet","amber");
        static final List<String> OPACITY = Arrays.asList("soft","medium","solid");
        final Map<String,String> colors = new LinkedHashMap<>(), opacity = new LinkedHashMap<>();
        final Map<String, String> titles = new LinkedHashMap<>();
        String shortcut = "";
        int dockScale = 100;
        boolean customDock;
        boolean dockTop;
        boolean clockStart;
        boolean navigationBottom;
        String dockStyle = "";
        String note = "";
        String countdown = "";

        Layout copy() {
            Layout snapshot = new Layout();
            snapshot.apps.addAll(apps);
            snapshot.modules.addAll(modules);
            snapshot.wide.addAll(wide);
            snapshot.bottomModules.addAll(bottomModules);
            snapshot.cells.putAll(cells);
            for (Map.Entry<String,List<String>> entry : stacks.entrySet())
                snapshot.stacks.put(entry.getKey(), new ArrayList<>(entry.getValue()));
            snapshot.intervals.putAll(intervals);
            snapshot.colors.putAll(colors);
            snapshot.opacity.putAll(opacity);
            snapshot.titles.putAll(titles);
            snapshot.shortcut = shortcut;
            snapshot.dockScale = dockScale;
            snapshot.customDock = customDock;
            snapshot.dockTop = dockTop;
            snapshot.clockStart = clockStart;
            snapshot.navigationBottom = navigationBottom;
            snapshot.dockStyle = dockStyle;
            snapshot.note = note;
            snapshot.countdown = countdown;
            return snapshot;
        }

        JSONObject json() throws JSONException {
            JSONObject positions = new JSONObject();
            for (String key : modules) if (cells.containsKey(key)) positions.put(key, cells.get(key).encode());
            JSONObject tones = new JSONObject(), glass = new JSONObject(), times = new JSONObject();
            JSONObject layers = new JSONObject(), captions = new JSONObject();
            for (String key : modules) {
                if (REFRESHABLE.contains(key) && SECONDS.contains(intervals.get(key))) times.put(key,intervals.get(key));
                if (COLORS.contains(colors.get(key))) tones.put(key,colors.get(key));
                if (OPACITY.contains(opacity.get(key))) glass.put(key,opacity.get(key));
                if (stacks.containsKey(key)) layers.put(key, new JSONArray(stacks.get(key)));
                if (titles.containsKey(key)) captions.put(key, titles.get(key));
            }
            return new JSONObject().put("intervals",times.length()==0?null:times).put("colors",tones).put("opacity",glass).put("stacks", layers).put("titles", captions).put("cells", positions).put("shortcut", shortcut).put("dockScale", dockScale).put("apps", new JSONArray(apps)).put("modules", new JSONArray(modules))
                    .put("wide", new JSONArray(wide)).put("bottom", new JSONArray(bottomModules))
                    .put("customDock", customDock).put("dockTop", dockTop).put("clockStart", clockStart).put("navigationBottom", navigationBottom)
                    .put("dockStyle", dockStyle).put("note", note).put("countdown", countdown);
        }

        static Layout read(JSONObject json) {
            Layout layout = new Layout();
            strings(json.optJSONArray("apps"), layout.apps, 60);
            strings(json.optJSONArray("modules"), layout.modules, MODULES.size());
            layout.modules.retainAll(MODULES);
            JSONObject times = json.optJSONObject("intervals");
            JSONObject tones = json.optJSONObject("colors"), glass = json.optJSONObject("opacity");
            JSONObject layers = json.optJSONObject("stacks"), captions = json.optJSONObject("titles");
            for (String key : layout.modules) {
                if (times != null && REFRESHABLE.contains(key) && SECONDS.contains(times.opt(key))) layout.intervals.put(key,times.optString(key));
                if (tones != null && COLORS.contains(tones.opt(key))) layout.colors.put(key,tones.optString(key));
                if (glass != null && OPACITY.contains(glass.opt(key))) layout.opacity.put(key,glass.optString(key));
                if (layers != null) {
                    List<String> extras = new ArrayList<>();
                    strings(layers.optJSONArray(key), extras, 4);
                    extras.removeIf(item -> !stackLayer(key,item));
                    if (!extras.isEmpty()) layout.stacks.put(key, extras);
                }
                if (captions != null && captions.opt(key) instanceof String) {
                    String title = PhoneDraft.cleanName(captions.optString(key));
                    if (!title.isEmpty() && title.length() <= 24) layout.titles.put(key, title);
                }
            }
            List<String> list = new ArrayList<>();
            strings(json.optJSONArray("wide"), list, MODULES.size());
            list.retainAll(layout.modules);
            layout.wide.addAll(list);
            list.clear();
            strings(json.optJSONArray("bottom"), list, MODULES.size());
            list.retainAll(layout.modules);
            layout.bottomModules.addAll(list);
            JSONObject positions = json.optJSONObject("cells");
            if (positions != null) for (String key : layout.modules) {
                HomeGrid.Cell cell = HomeGrid.Cell.parse(positions.optString(key));
                if (HomeGrid.fits(layout.cells, key, cell)) layout.cells.put(key, cell);
            }
            layout.cells.putAll(HomeGrid.resolve(layout));
            String shortcut = json.optString("shortcut");
            if (shortcut.matches("[a-zA-Z0-9._]{1,240}")) layout.shortcut = shortcut;
            layout.dockScale = Math.max(65, Math.min(100, json.optInt("dockScale", 100)));
            layout.customDock = json.optBoolean("customDock", !layout.apps.isEmpty());
            layout.dockTop = json.optBoolean("dockTop");
            layout.clockStart = json.optBoolean("clockStart");
            layout.navigationBottom = json.optBoolean("navigationBottom");
            String style = json.optString("dockStyle");
            if (Arrays.asList("full", "compact", "frameless", "square", "adaptive").contains(style)) layout.dockStyle = style;
            String note = json.optString("note");
            layout.note = note.substring(0, Math.min(100, note.length()));
            String date = json.optString("countdown");
            if (date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) layout.countdown = date;
            return layout;
        }

        private static void strings(JSONArray from, List<String> into, int limit) {
            if (from == null) return;
            for (int i = 0; i < from.length() && into.size() < limit; i++) {
                String text = from.optString(i);
                if (!text.isEmpty() && text.length() <= 240 && !into.contains(text)) into.add(text);
            }
        }
    }

    HomeLayouts(Context context) {
        this(context.getSharedPreferences("nocturne_layouts" + LocalSpaces.suffix(context), Context.MODE_PRIVATE));
    }

    HomeLayouts(SharedPreferences source) {
        store = source;
        if(!readLibrary("layouts")) readLibrary("previous");
    }

    private boolean readLibrary(String slot) {
        library.clear(); active="";
        try {
            String raw = store.getString(slot,"");
            if(raw.isEmpty() || raw.length()>200_000)return false;
            JSONObject root = new JSONObject(raw);
            if(root.optInt("schema")!=SCHEMA)return false;
            JSONObject snapshots=root.getJSONObject("layouts");
            if(snapshots.length()>MAX_LAYOUTS)return false;
            for(java.util.Iterator<String> it=snapshots.keys();it.hasNext();){
                String key=it.next();
                if(key.isEmpty()||key.length()>32)throw new JSONException("Invalid layout name");
                library.put(key,Layout.read(snapshots.getJSONObject(key)));
            }
            String selected=root.optString("active");
            if(library.containsKey(selected))active=selected;
            lastReadable=raw;
            return true;
        }catch(JSONException|ClassCastException failure){library.clear();active="";return false;}
    }
    private String lastReadable="";

    Layout active() { return active.isEmpty() ? null : library.get(active).copy(); }
    String activeName() { return active; }
    Layout snapshot(String name) { return library.containsKey(name) ? library.get(name).copy() : null; }
    List<String> names() { return new ArrayList<>(library.keySet()); }

    boolean save(String name, Layout layout, boolean overwrite) {
        String key = name.trim();
        if (key.isEmpty() || key.length() > 32 || (library.containsKey(key) && !overwrite)
                || (!library.containsKey(key) && library.size() >= MAX_LAYOUTS)) return false;
        library.put(key, layout.copy());
        active = key;
        persist();
        return true;
    }

    boolean rename(String from, String name) {
        String to = name.trim();
        if (to.isEmpty() || to.length() > 32 || library.containsKey(to) || !library.containsKey(from)) return false;
        library.put(to, library.remove(from));
        if (active.equals(from)) active = to;
        persist();
        return true;
    }

    void renameFolder(String from, String to) {
        for (Layout layout : library.values()) {
            int index = layout.apps.indexOf("folder:" + from);
            if (index < 0) continue;
            layout.apps.remove(index);
            if (to != null && !to.isEmpty() && !layout.apps.contains("folder:" + to)) layout.apps.add(index, "folder:" + to);
        }
        persist();
    }

    void activate(String name) {
        if (name.isEmpty() || library.containsKey(name)) {
            active = name;
            persist();
        }
    }

    void delete(String name) {
        if (library.remove(name) == null) return;
        if (active.equals(name)) active = "";
        persist();
    }

    private void persist() {
        try {
            JSONObject layouts = new JSONObject();
            for (Map.Entry<String, Layout> entry : library.entrySet()) layouts.put(entry.getKey(), entry.getValue().json());
            JSONObject root = new JSONObject().put("schema", SCHEMA).put("active", active).put("layouts", layouts);
            String next=root.toString();
            if(!next.equals(lastReadable)){
                store.edit().putString("previous",lastReadable.isEmpty()?next:lastReadable).putString("layouts",next).apply();
                lastReadable=next;
            }
        } catch (JSONException ignored) { }
    }
}
