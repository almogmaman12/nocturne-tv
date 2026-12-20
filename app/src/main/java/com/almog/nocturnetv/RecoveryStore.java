package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

/** Device-local checkpoints. One component per restore, one preferences transaction per component. */
final class RecoveryStore {
    private static final int KEEP = 5;
    private final Context context;
    static final int ROUTINES = 3;
    private final String suffix;
    private final String profileSuffix;
    private final SharedPreferences store;
    private static final String[] FILES = {"nocturne_ui","nocturne_layouts","nocturne_themes","lucent_routines"};
    private static final String[] KEYS = {"profile","layouts","themes","routines"};
    private static final String[] DATA_KEYS = {"profile","layouts","themes","rules_v1"};

    RecoveryStore(Context context) {
        this.context = context;
        suffix = LocalSpaces.suffix(context);
        profileSuffix = LocalProfiles.suffix(context);
        store = prefs("nocturne_backups");
    }

    private SharedPreferences prefs(String file) {
        return context.getSharedPreferences(file + suffix, Context.MODE_PRIVATE);
    }

    private SharedPreferences component(int kind) {
        return kind == ROUTINES
                ? context.getSharedPreferences(FILES[kind] + profileSuffix, Context.MODE_PRIVATE)
                : prefs(FILES[kind]);
    }

    private boolean inScope() {
        return profileSuffix.equals(LocalProfiles.suffix(context)) && suffix.equals(LocalSpaces.suffix(context));
    }

    private static String previousKey(int kind) { return kind == 0 ? "last_good" : "previous"; }

    private static long checksum(String body) {
        CRC32 crc = new CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        return crc.getValue();
    }

    private static JSONObject validate(int kind, String raw) throws JSONException {
        if (kind == 0) return Profile.validate(raw);
        if (kind == ROUTINES) return RoutineEngine.checkpoint(raw, false);
        if (raw.length() > 200000) throw new JSONException("Size");
        JSONObject value = new JSONObject(raw);
        if (kind == 1 && value.getInt("schema") != 1) throw new JSONException("Schema");
        JSONObject items = kind == 1 ? value.getJSONObject("layouts") : value;
        if (items.length() > (kind == 1 ? HomeLayouts.MAX_LAYOUTS : 16)) throw new JSONException("Capacity");
        if (kind == 1 && !value.getString("active").isEmpty() && !items.has(value.getString("active")))
            throw new JSONException("Missing selection");
        for (Iterator<String> it = items.keys(); it.hasNext();) {
            String name = it.next();
            if (name.isEmpty() || name.length() > 32) throw new JSONException("Name");
            JSONObject item = items.getJSONObject(name);
            if (kind == 1) {
                HomeLayouts.Layout layout = HomeLayouts.Layout.read(item);
                if (item.getJSONArray("modules").length() != layout.modules.size()) throw new JSONException("Modules");
                for (String id : layout.modules) if (!layout.cells.get(id).encode().equals(item.getJSONObject("cells").getString(id)))
                    throw new JSONException("Cell");
            } else LucentThemes.filter(item);
        }
        return value;
    }

    static final class Entry {
        final long time;
        final String reason;
        private final JSONObject data;
        private final String suffix;
        private final String profileSuffix;
        Entry(JSONObject row, String suffix, String profileSuffix) throws JSONException {
            this.suffix = suffix;
            this.profileSuffix = profileSuffix;
            String raw = row.getString("body");
            if (checksum(raw) != row.getLong("crc")) throw new JSONException("Checksum");
            data = new JSONObject(raw);
            if (data.getInt("schema") != 1) throw new JSONException("Format");
            time = data.getLong("time");
            reason = data.getString("reason");
            for (int i=0; i<KEYS.length; i++) if (data.has(KEYS[i])) validate(i,data.getString(KEYS[i]));
            if (data.has("scope") && !suffix.equals(data.getString("scope")))
                throw new JSONException("Wrong Space");
        }
        boolean has(int kind) { return data.has(KEYS[kind]); }
        int count(int kind) throws JSONException {
            JSONObject object = validate(kind,data.getString(KEYS[kind]));
            if (kind == ROUTINES) return object.getJSONArray("rules").length();
            return kind == 1 ? object.getJSONObject("layouts").length() : object.length();
        }

        List<String> names(int kind) throws JSONException {
            JSONObject object = validate(kind, data.getString(KEYS[kind]));
            List<String> names = new ArrayList<>();
            if (kind == ROUTINES) {
                JSONArray rules = object.getJSONArray("rules");
                for (int i = 0; i < rules.length(); i++) names.add(rules.getJSONObject(i).getString("name"));
            } else {
                JSONObject items = kind == 0 ? object.optJSONObject("categories")
                        : kind == 1 ? object.getJSONObject("layouts") : object;
                if (items != null) items.keys().forEachRemaining(names::add);
            }
            return names;
        }

        String activeLayout() throws JSONException {
            return has(1) ? validate(1,data.getString("layouts")).getString("active") : "";
        }
    }

    private JSONArray rows() throws JSONException {
        String raw = store.getString("history","[]");
        if (raw.length()>6000000) throw new JSONException("Limit");
        JSONArray rows = new JSONArray(raw);
        if (rows.length()>KEEP) throw new JSONException("Count");
        return rows;
    }

    List<Entry> list() throws JSONException {
        List<Entry> result = new ArrayList<>();
        JSONArray all = rows();
        for (int i=0;i<all.length();i++) {
            try { result.add(new Entry(all.getJSONObject(i), suffix, profileSuffix)); }
            catch (JSONException invalid) { result.add(null); }
        }
        return result;
    }

    boolean automatic() { return store.getBoolean("daily",false); }
    void automatic(boolean on) { if (inScope()) store.edit().putBoolean("daily",on).apply(); }

    boolean save(String reason) throws JSONException {
        synchronized(store) {
            if (!inScope()) return false;
            long now = System.currentTimeMillis();
            if ("daily".equals(reason) && (!automatic() || now - store.getLong("lastDaily",0) < 86400000L)) return false;
            JSONObject data = new JSONObject().put("schema",1).put("time",now).put("reason",reason).put("scope",suffix);
            for (int i=0;i<KEYS.length;i++) {
                String raw = validatedData(i, DATA_KEYS[i]);
                if (raw == null) raw = validatedData(i, previousKey(i));
                if (raw != null) data.put(KEYS[i],raw);
            }
            if (data.length()==4) return "before".equals(reason);
            String raw = data.toString();
            JSONArray previous = rows();
            JSONArray next = new JSONArray().put(new JSONObject().put("body",raw).put("crc",checksum(raw)));
            for (int i=0;i<Math.min(previous.length(),KEEP-1);i++) next.put(previous.get(i));
            String encoded = next.toString();
            if (encoded.length()>6000000) return false;
            SharedPreferences.Editor edit = store.edit().putString("history",encoded);
            if ("daily".equals(reason)) edit.putLong("lastDaily",now);
            return edit.commit();
        }
    }

    private String validatedData(int kind, String key) {
        try {
            String raw = component(kind).getString(key,"");
            return raw.isEmpty() ? null : validate(kind,raw).toString();
        } catch (JSONException | ClassCastException invalid) { return null; }
    }

    boolean restore(Entry entry,int kind) throws JSONException {
        synchronized(store) {
            if (!inScope() || entry == null || kind<0 || kind>=KEYS.length || !entry.has(kind)
                    || !suffix.equals(entry.suffix) || !profileSuffix.equals(entry.profileSuffix)) return false;
            String raw = entry.data.getString(KEYS[kind]);
            raw = kind == ROUTINES ? RoutineEngine.checkpoint(raw,true).toString() : validate(kind,raw).toString();
            if (!save("before") || !inScope()) return false;
            SharedPreferences target = component(kind);
            String old;
            try { old = target.getString(DATA_KEYS[kind],""); }
            catch (ClassCastException invalid) { return false; }
            SharedPreferences.Editor edit = target.edit();
            if (!old.isEmpty()) {
                try {
                    validate(kind,old);
                    edit.putString(previousKey(kind),old);
                } catch (JSONException invalid) {
                    boolean preserved = false;
                    for (int i = 0; i < 4; i++) {
                        String key = i == 0 ? "unreadable" : "unreadable_" + i;
                        if (!target.contains(key)) {
                            edit.putString(key,old);
                            preserved = true;
                            break;
                        }
                        if (old.equals(target.getAll().get(key))) { preserved = true; break; }
                    }
                    if (!preserved) return false;
                }
            }
            return inScope() && edit.putString(DATA_KEYS[kind],raw).commit();
        }
    }
}
