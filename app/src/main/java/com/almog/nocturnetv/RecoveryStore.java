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
    private final String suffix;
    private final SharedPreferences store;
    private static final String[] FILES = {"nocturne_ui","nocturne_layouts","nocturne_themes"};
    private static final String[] KEYS = {"profile","layouts","themes"};

    RecoveryStore(Context context) {
        this.context = context;
        suffix = LocalSpaces.suffix(context);
        store = prefs("nocturne_backups");
    }

    private SharedPreferences prefs(String file) {
        return context.getSharedPreferences(file + suffix, Context.MODE_PRIVATE);
    }

    private static long checksum(String body) {
        CRC32 crc = new CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        return crc.getValue();
    }

    private static JSONObject validate(int kind, String raw) throws JSONException {
        if (kind == 0) return Profile.validate(raw);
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
        final JSONObject data;
        Entry(JSONObject row) throws JSONException {
            String raw = row.getString("body");
            if (checksum(raw) != row.getLong("crc")) throw new JSONException("Checksum");
            data = new JSONObject(raw);
            if (data.getInt("schema") != 1) throw new JSONException("Format");
            time = data.getLong("time");
            reason = data.getString("reason");
            for (int i=0; i<KEYS.length; i++) if (data.has(KEYS[i])) validate(i,data.getString(KEYS[i]));
        }
        boolean has(int kind) { return data.has(KEYS[kind]); }
        int count(int kind) throws JSONException {
            JSONObject object = validate(kind,data.getString(KEYS[kind]));
            return kind == 1 ? object.getJSONObject("layouts").length() : object.length();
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
            try { result.add(new Entry(all.getJSONObject(i))); }
            catch (JSONException invalid) { result.add(null); }
        }
        return result;
    }

    boolean automatic() { return store.getBoolean("daily",false); }
    void automatic(boolean on) { store.edit().putBoolean("daily",on).apply(); }

    boolean save(String reason) throws JSONException {
        synchronized(store) {
            if (!suffix.equals(LocalSpaces.suffix(context))) return false;
            long now = System.currentTimeMillis();
            if ("daily".equals(reason) && (!automatic() || now - store.getLong("lastDaily",0) < 86400000L)) return false;
            JSONObject data = new JSONObject().put("schema",1).put("time",now).put("reason",reason);
            for (int i=0;i<KEYS.length;i++) {
                try {
                    String raw = prefs(FILES[i]).getString(KEYS[i],"");
                    if (raw.isEmpty()) continue;
                    validate(i,raw);
                    data.put(KEYS[i],raw);
                } catch (JSONException | ClassCastException corrupt) {
                    if (!"before".equals(reason)) throw corrupt;
                }
            }
            if (data.length()==3) return "before".equals(reason);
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

    boolean restore(Entry entry,int kind) throws JSONException {
        synchronized(store) {
            if (entry == null || kind<0 || kind>=KEYS.length || !entry.has(kind)) return false;
            String raw = entry.data.getString(KEYS[kind]);
            validate(kind,raw);
            if (!save("before")) return false;
            SharedPreferences target = prefs(FILES[kind]);
            String old;
            try { old = target.getString(KEYS[kind],""); }
            catch (ClassCastException invalid) { old = ""; }
            SharedPreferences.Editor edit = target.edit();
            if (!old.isEmpty()) {
                try {
                    validate(kind,old);
                    edit.putString(kind==0?"last_good":"previous",old);
                } catch (JSONException invalid) {
                    edit.putString("unreadable",old);
                }
            }
            return edit.putString(KEYS[kind],raw).commit();
        }
    }
}
