package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

final class Profile {
    static final int VERSION = 2;
    static final int MAX_SIZE = 96_000;
    private final SharedPreferences store;
    private JSONObject data;
    private boolean recovered;
    private boolean protectedPrimary;

    Profile(Context context) {
        store = context.getSharedPreferences("nocturne_ui" + LocalSpaces.suffix(context), Context.MODE_PRIVATE);
        synchronized (store) {
            Map<String, ?> values = store.getAll();
            Object primary = values.get("profile");
            if (primary == null || "".equals(primary)) {
                data = defaults();
                return;
            }
            data = readable(primary);
            if (data != null) return;

            recovered = true;
            protectedPrimary = true;
            data = readable(values.get("last_good"));
            if (data == null) {
                data = defaults();
                return;
            }
            SharedPreferences.Editor editor = store.edit();
            if (preserveUnreadable(editor, values, "unreadable", primary)) {
                editor.putString("profile", data.toString()).apply();
                protectedPrimary = false;
            }
        }
    }

    private static JSONObject readable(Object value) {
        if (!(value instanceof String)) return null;
        try { return validate((String) value); }
        catch (JSONException | StackOverflowError invalid) { return null; }
    }

    /** Retain the original bytes before a repair. A full quarantine leaves storage read-only. */
    static boolean preserveUnreadable(SharedPreferences.Editor editor, Map<String, ?> values,
                                      String prefix, Object original) {
        if (!(original instanceof String)) return false;
        for (int i = 0; i < 4; i++) {
            String key = i == 0 ? prefix : prefix + "_" + i;
            if (original.equals(values.get(key))) return true;
            if (!values.containsKey(key)) {
                editor.putString(key, (String) original);
                return true;
            }
        }
        return false;
    }

    private static JSONObject defaults() {
        JSONObject value = new JSONObject();
        write(value, "version", VERSION);
        return value;
    }

    static JSONObject validate(String source) throws JSONException {
        if (source.length() > MAX_SIZE) throw new JSONException("Settings file is too large");
        JSONObject value = new JSONObject(source);
        int version = value.getInt("version");
        if (version < 1 || version > VERSION) throw new JSONException("Unsupported settings version");
        if (version == 1 && value.has("apps") && !value.has("appOrder")) {
            value.put("appOrder", value.remove("apps"));
        }
        for (String key : new String[]{"favorites", "hidden", "recents", "appOrder", "rowOrder",
                "hiddenRows", "mutedSources", "shortcuts", "searchHistory", "lucentControlApps", "lucentFolderExclusions", AppFolders.KNOWN}) {
            if (value.has(key)) validateList(value.getJSONArray(key));
        }
        if (value.has("categories")) {
            JSONObject categories = value.getJSONObject("categories");
            if (categories.length() > 20) throw new JSONException("Too many categories");
            for (Iterator<String> keys = categories.keys(); keys.hasNext();) {
                String key = keys.next();
                if (key.isEmpty() || key.length() > 36) throw new JSONException("Invalid category");
                validateList(categories.getJSONArray(key));
            }
        }
        if (value.has(AppFolders.DETAILS)) {
            JSONObject metadata = value.getJSONObject(AppFolders.DETAILS);
            if (metadata.length() > AppFolders.MAX_FOLDERS) throw new JSONException("Too many folder details");
            for (Iterator<String> keys = metadata.keys(); keys.hasNext();) {
                String name = keys.next();
                JSONObject detail = metadata.getJSONObject(name);
                String art = detail.optString("art");
                if (name.length() > 36 || detail.optString("owner").length() > 43
                        || (!art.isEmpty() && !art.matches("[a-f0-9]{32}")))
                    throw new JSONException("Invalid folder details");
            }
        }
        if (value.has(AppFolders.OVERRIDES)) {
            JSONObject overrides = value.getJSONObject(AppFolders.OVERRIDES);
            if (overrides.length() > 512) throw new JSONException("Too many folder overrides");
            for (Iterator<String> keys = overrides.keys(); keys.hasNext();) {
                String id = keys.next();
                if (id.length() > 300 || overrides.getString(id).length() > 43) throw new JSONException("Invalid override");
            }
        }
        for (String key : new String[]{AppFolders.UNDO, AppFolders.AUTO_UNDO}) {
            if (!value.has(key)) continue;
            JSONObject history = value.getJSONObject(key);
            if (history.length() > AppFolders.MAX_FOLDERS) throw new JSONException("Folder history too long");
            for (Iterator<String> keys = history.keys(); keys.hasNext();) {
                JSONObject change = history.getJSONObject(keys.next());
                validateList(change.getJSONArray("after"));
                if (change.has("before")) validateList(change.getJSONArray("before"));
            }
        }
        value.put("version", VERSION);
        return value;
    }

    private static void validateList(JSONArray list) throws JSONException {
        if (list.length() > 512) throw new JSONException("Settings list is too long");
        for (int index = 0; index < list.length(); index++) {
            Object item = list.get(index);
            if (!(item instanceof String) || ((String) item).length() > 300) {
                throw new JSONException("Invalid settings list item");
            }
        }
    }

    private static void write(JSONObject target, String key, Object value) {
        try {
            target.put(key, value);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private JSONObject appearancePreview, scheduledAppearance;

    boolean scheduleAppearance(boolean home,int minute) {
        JSONObject next=home ? LucentThemes.active(data.optJSONObject("themeSchedule"),minute) : null;
        boolean changed=next==null ? scheduledAppearance!=null : scheduledAppearance==null
                || !next.toString().equals(scheduledAppearance.toString());
        scheduledAppearance=next;
        return changed;
    }

    private JSONObject appearance(String key) {
        if (appearancePreview!=null) return appearancePreview.has(key)?appearancePreview:data;
        return scheduledAppearance!=null && scheduledAppearance.has(key)?scheduledAppearance:data;
    }
    void preview(JSONObject draft) { appearancePreview = draft; }
    String get(String key, String fallback) {
        return appearance(key).optString(key,fallback);
    }
    boolean enabled(String key, boolean fallback) {
        return appearance(key).optBoolean(key,fallback);
    }
    boolean safeMode() {
        try { return store.getBoolean("safe_mode", false); }
        catch (ClassCastException invalid) { return false; }
    }
    boolean readOnly() { return protectedPrimary; }
    boolean recovered() { return recovered; }
    void setSafeMode(boolean value) { store.edit().putBoolean("safe_mode", value).apply(); }
    String json() { return data.toString(); }

    void importJson(String json) throws JSONException {
        JSONObject imported = validate(json);
        String previous = data.toString();
        data = imported;
        persist(previous);
    }

    private void persist(String previous) {
        if (protectedPrimary) return;
        synchronized (store) {
            Map<String, ?> values = store.getAll();
            Object saved = values.get("profile");
            JSONObject knownGood = readable(saved);
            if (saved != null && !"".equals(saved) && knownGood == null) {
                protectedPrimary = true;
                return;
            }
            SharedPreferences.Editor editor = store.edit();
            String next = data.toString();
            if (next.equals(saved)) return;
            if (knownGood == null) knownGood = readable(previous);
            if (knownGood != null) editor.putString("last_good", knownGood.toString());
            editor.putString("profile", next).apply();
        }
    }

    void set(String key, Object value) {
        String previous = data.toString();
        if ("lucentAutoFolder".equals(key)) data.remove(AppFolders.KNOWN);
        write(data, key, value);
        persist(previous);
    }

    void applyAppearance(JSONObject theme) throws JSONException {
        JSONObject allowed = LucentThemes.filter(theme);
        String previous = data.toString();
        for (Iterator<String> keys = allowed.keys(); keys.hasNext();) {
            String key = keys.next();
            data.put(key, allowed.get(key));
        }
        persist(previous);
    }

    List<String> list(String key) { return strings(data.optJSONArray(key)); }

    private static List<String> strings(JSONArray list) {
        List<String> result = new ArrayList<>();
        if (list == null) return result;
        for (int index = 0; index < list.length(); index++) {
            String entry = list.optString(index);
            if (!entry.isEmpty() && !result.contains(entry)) result.add(entry);
        }
        return result;
    }

    boolean saveGridOrder(List<String> ids) {
        if (protectedPrimary) return false;
        String previous = data.toString();
        JSONObject candidate;
        try {
            candidate = validate(new JSONObject(previous).put("appOrder", new JSONArray(ids))
                    .put("lucentLibraryOrder", "manual").toString());
        } catch (JSONException invalid) { return false; }
        synchronized (store) {
            Map<String, ?> before = store.getAll();
            Object raw = before.get("profile"), backup = before.get("last_good");
            JSONObject current = raw == null || "".equals(raw) ? defaults() : readable(raw);
            if (current == null || !previous.equals(current.toString())
                    || backup != null && !(backup instanceof String)) return false;
            if (!store.edit().putString("profile", candidate.toString())
                    .putString("last_good", previous).commit()) {
                // Android updates its in-memory map before reporting a failed disk write.
                SharedPreferences.Editor rollback = store.edit();
                if (raw == null) rollback.remove("profile"); else rollback.putString("profile", (String)raw);
                if (backup == null) rollback.remove("last_good"); else rollback.putString("last_good", (String)backup);
                rollback.commit();
                return false;
            }
            data = candidate;
            return true;
        }
    }

    void setList(String key, List<String> values) { set(key, new JSONArray(values)); }

    void membership(String key, String value, boolean included) {
        List<String> values = list(key);
        values.remove(value);
        if (included) values.add(value);
        setList(key, values);
    }

    private JSONObject categories() {
        JSONObject value = data.optJSONObject("categories");
        return value == null ? new JSONObject() : value;
    }

    List<String> categoriesList() {
        List<String> list = new ArrayList<>();
        categories().keys().forEachRemaining(list::add);
        return list;
    }

    List<String> categoryApps(String category) { return strings(categories().optJSONArray(category)); }

    String folderDetail(String name, String key) {
        JSONObject all = data.optJSONObject(AppFolders.DETAILS);
        JSONObject item = all == null ? null : all.optJSONObject(name);
        return item == null ? "" : item.optString(key);
    }

    boolean canUndoFolders(boolean automatic) {
        JSONObject history = data.optJSONObject(automatic ? AppFolders.AUTO_UNDO : AppFolders.UNDO);
        return history != null && history.length() > 0;
    }

    boolean addCategory(String name) {
        JSONObject categories = categories();
        if (name.isEmpty() || name.length() > 36 || categories.has(name) || categories.length() >= 20) {
            return false;
        }
        String previous = data.toString();
        write(categories, name, new JSONArray());
        write(data, "categories", categories);
        persist(previous);
        return true;
    }

    void removeCategory(String name) {
        String previous = data.toString();
        categories().remove(name);
        persist(previous);
    }

    void categoryMembership(String category, String id, boolean included) {
        List<String> values = categoryApps(category);
        values.remove(id);
        if (included) values.add(id);
        String previous = data.toString();
        write(categories(), category, new JSONArray(values));
        persist(previous);
    }
}
