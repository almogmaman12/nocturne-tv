package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    static final int MAX_LIBRARY_SIZE = 200_000;
    private static final int SCHEMA = 1;
    private final SharedPreferences store;
    private Map<String, Layout> library = new LinkedHashMap<>();
    private Object primary, previous;
    private boolean primaryReadable;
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
        synchronized (store) {
            Map<String, ?> values = store.getAll();
            primary = values.get("layouts");
            previous = values.get("previous");
            JSONObject root = readLibrary(primary);
            primaryReadable = root != null;
            if (root == null) root = readLibrary(previous);
            if (root != null) {
                JSONObject snapshots = root.optJSONObject("layouts");
                for (Iterator<String> names = snapshots.keys(); names.hasNext();) {
                    String name = names.next();
                    library.put(name, Layout.read(snapshots.optJSONObject(name)));
                }
                String selected = root.optString("active");
                if (library.containsKey(selected)) active = selected;
            }
        }
    }

    private static JSONObject readLibrary(Object value) {
        if (!(value instanceof String)) return null;
        String raw = (String) value;
        if (raw.isEmpty() || raw.length() > MAX_LIBRARY_SIZE) return null;
        try {
            JSONObject root = new JSONObject(raw);
            if (root.optInt("schema") != SCHEMA) return null;
            JSONObject snapshots = root.getJSONObject("layouts");
            if (snapshots.length() > MAX_LAYOUTS) return null;
            for (Iterator<String> names = snapshots.keys(); names.hasNext();) {
                String name = names.next();
                if (name.isEmpty() || name.length() > 32 || snapshots.optJSONObject(name) == null) return null;
            }
            return root;
        } catch (JSONException | StackOverflowError invalid) {
            return null;
        }
    }

    Layout active() {
        synchronized (store) {
            return active.isEmpty() ? null : library.get(active).copy();
        }
    }

    String activeName() {
        synchronized (store) {
            return active;
        }
    }

    Layout snapshot(String name) {
        synchronized (store) {
            Layout layout = library.get(name);
            return layout == null ? null : layout.copy();
        }
    }

    List<String> names() {
        synchronized (store) {
            return new ArrayList<>(library.keySet());
        }
    }

    boolean save(String name, Layout layout, boolean overwrite) {
        if (name == null || layout == null) return false;
        String key = name.trim();
        synchronized (store) {
            if (key.isEmpty() || key.length() > 32 || (library.containsKey(key) && !overwrite)
                    || (!library.containsKey(key) && library.size() >= MAX_LAYOUTS)) return false;
            try {
                Map<String, Layout> next = new LinkedHashMap<>(library);
                next.put(key, Layout.read(layout.json()));
                return persist(next, key);
            } catch (JSONException invalid) {
                return false;
            }
        }
    }

    boolean rename(String from, String name) {
        if (name == null) return false;
        String to = name.trim();
        synchronized (store) {
            if (to.isEmpty() || to.length() > 32 || library.containsKey(to) || !library.containsKey(from)) return false;
            Map<String, Layout> next = new LinkedHashMap<>(library);
            next.put(to, next.remove(from));
            return persist(next, active.equals(from) ? to : active);
        }
    }

    boolean renameFolder(String from, String to) {
        if (from == null || from.isEmpty()) return false;
        String oldFolder = "folder:" + from;
        String newFolder = to == null || to.isEmpty() ? "" : "folder:" + to;
        if (newFolder.length() > 240) return false;
        synchronized (store) {
            Map<String, Layout> next = new LinkedHashMap<>(library);
            boolean changed = false;
            for (Map.Entry<String, Layout> entry : next.entrySet()) {
                Layout layout = entry.getValue();
                int index = layout.apps.indexOf(oldFolder);
                if (index < 0 || oldFolder.equals(newFolder)) continue;
                Layout updated = layout.copy();
                updated.apps.remove(index);
                if (!newFolder.isEmpty() && !updated.apps.contains(newFolder)) updated.apps.add(index, newFolder);
                entry.setValue(updated);
                changed = true;
            }
            return changed ? persist(next, active) : current(store.getAll());
        }
    }

    boolean activate(String name) {
        synchronized (store) {
            if (name == null || (!name.isEmpty() && !library.containsKey(name))) return false;
            return active.equals(name) ? current(store.getAll()) : persist(library, name);
        }
    }

    boolean delete(String name) {
        synchronized (store) {
            if (!library.containsKey(name)) return false;
            Map<String, Layout> next = new LinkedHashMap<>(library);
            next.remove(name);
            return persist(next, active.equals(name) ? "" : active);
        }
    }

    private boolean current(Map<String, ?> values) {
        return Objects.equals(primary, values.get("layouts")) && Objects.equals(previous, values.get("previous"));
    }

    private boolean persist(Map<String, Layout> next, String selected) {
        Map<String, ?> values = store.getAll();
        if (!current(values)) return false;
        try {
            JSONObject layouts = new JSONObject();
            for (Map.Entry<String, Layout> entry : next.entrySet()) layouts.put(entry.getKey(), entry.getValue().json());
            String raw = new JSONObject().put("schema", SCHEMA).put("active", selected).put("layouts", layouts).toString();
            if (!commitLibrary(store, values, "layouts", primaryReadable, raw)) return false;
            library = next;
            active = selected;
            primary = raw;
            previous = store.getAll().get("previous");
            primaryReadable = true;
            return true;
        } catch (JSONException invalid) {
            return false;
        }
    }

    /** Save the primary and its recovery copy under the same preferences lock. */
    static boolean commitLibrary(SharedPreferences store, Map<String, ?> before, String key,
                                 boolean primaryReadable, String next) {
        if (next == null || next.length() > MAX_LIBRARY_SIZE) return false;
        Object oldPrimary = before.get(key);
        if (primaryReadable && next.equals(oldPrimary)) return true;

        SharedPreferences.Editor edit = store.edit();
        if (!primaryReadable && oldPrimary != null && !"".equals(oldPrimary)
                && !Profile.preserveUnreadable(edit, before, "unreadable", oldPrimary)) return false;

        Object oldPrevious = before.get("previous");
        if (primaryReadable && (oldPrevious == null || oldPrevious instanceof String)) {
            edit.putString("previous", (String) oldPrimary);
        } else if (oldPrevious == null || "".equals(oldPrevious)) {
            edit.putString("previous", next);
        }
        if (edit.putString(key, next).commit()) return true;

        // SharedPreferences can publish edits to memory before reporting a disk failure.
        Map<String, ?> failed = store.getAll();
        SharedPreferences.Editor rollback = store.edit();
        restoreString(rollback, before, failed, key);
        restoreString(rollback, before, failed, "previous");
        for (int i = 0; i < 4; i++) {
            restoreString(rollback, before, failed, i == 0 ? "unreadable" : "unreadable_" + i);
        }
        rollback.commit();
        return false;
    }

    private static void restoreString(SharedPreferences.Editor edit, Map<String, ?> before,
                                      Map<String, ?> failed, String key) {
        Object original = before.get(key);
        if (Objects.equals(original, failed.get(key))) return;
        if (original == null) edit.remove(key);
        else if (original instanceof String) edit.putString(key, (String) original);
    }
}
