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
    private static final int MAX_HISTORY_SIZE = 6_000_000;
    private static final String HISTORY = "history", HISTORY_PREVIOUS = "history_previous";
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
                for (String id : layout.modules) if (layout.cells.get(id) == null || !layout.cells.get(id).encode().equals(item.getJSONObject("cells").getString(id)))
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

    static final class Inspection {
        final List<Entry> checkpoints;
        final Entry previous;
        final boolean damagedHistory, readOnlyHistory, readOnlySettings, automatic, readOnlyAutomatic;

        Inspection(List<Entry> checkpoints, Entry previous, boolean damagedHistory, boolean readOnlyHistory,
                   boolean readOnlySettings, boolean automatic, boolean readOnlyAutomatic) {
            this.checkpoints = checkpoints;
            this.previous = previous;
            this.damagedHistory = damagedHistory;
            this.readOnlyHistory = readOnlyHistory;
            this.readOnlySettings = readOnlySettings;
            this.automatic = automatic;
            this.readOnlyAutomatic = readOnlyAutomatic;
        }
    }

    private static JSONArray rows(Object stored) throws JSONException {
        if (stored == null) return new JSONArray();
        if (!(stored instanceof String) || ((String) stored).length() > MAX_HISTORY_SIZE)
            throw new JSONException("Invalid recovery history");
        try {
            JSONTokener parser = new JSONTokener((String) stored);
            Object value = parser.nextValue();
            if (!(value instanceof JSONArray) || parser.nextClean() != 0 || ((JSONArray) value).length() > KEEP)
                throw new JSONException("Invalid recovery history");
            return (JSONArray) value;
        } catch (StackOverflowError tooDeep) { throw new JSONException("History nesting"); }
    }

    private List<Entry> decode(JSONArray all) {
        List<Entry> result = new ArrayList<>();
        for (int i = 0; i < all.length(); i++) {
            try { result.add(new Entry(all.getJSONObject(i), suffix, profileSuffix)); }
            catch (JSONException | StackOverflowError invalid) { result.add(null); }
        }
        return result;
    }

    private JSONObject backupBody(long time, String reason) throws JSONException {
        return new JSONObject().put("schema",1).put("time",time).put("reason",reason).put("scope",suffix);
    }

    private static JSONObject wrap(JSONObject data) throws JSONException {
        String raw = data.toString();
        return new JSONObject().put("body",raw).put("crc",checksum(raw));
    }

    private JSONArray previousHistory(Map<String, ?> stored) {
        try { return rows(stored.get(HISTORY_PREVIOUS)); }
        catch (JSONException invalid) { return new JSONArray(); }
    }

    private Entry previousComponents() throws JSONException {
        JSONObject data = backupBody(0L,"previous");
        for (int kind = 0; kind < KEYS.length; kind++) {
            String old = validatedData(kind, previousKey(kind));
            if (old != null && !old.equals(validatedData(kind, DATA_KEYS[kind]))) data.put(KEYS[kind],old);
        }
        return data.length() == 4 ? null : new Entry(wrap(data), suffix, profileSuffix);
    }

    Inspection inspect() throws JSONException {
        synchronized (store) {
            if (!inScope()) throw new JSONException("Inactive Space");
            Map<String, ?> stored = store.getAll();
            Object rawHistory = stored.get(HISTORY);
            JSONArray history;
            boolean damaged = false, protectedHistory = false;
            try { history = rows(rawHistory); }
            catch (JSONException invalid) {
                damaged = true;
                history = previousHistory(stored);
                protectedHistory = !Profile.preserveUnreadable(store.edit(), stored, "history_unreadable", rawHistory);
            }

            Map<String, ?> settings = component(0).getAll();
            Object primary = settings.get(DATA_KEYS[0]);
            boolean protectedSettings = primary != null && !"".equals(primary)
                    && validatedData(0, DATA_KEYS[0]) == null
                    && (validatedData(0, previousKey(0)) == null || !Profile.preserveUnreadable(
                            component(0).edit(), settings, "unreadable", primary));
            Object daily = stored.get("daily"), lastDaily = stored.get("lastDaily");
            return new Inspection(decode(history), previousComponents(), damaged, protectedHistory,
                    protectedSettings, Boolean.TRUE.equals(daily),
                    (daily != null && !(daily instanceof Boolean)) || (lastDaily != null && !(lastDaily instanceof Long)));
        }
    }

    List<Entry> list() throws JSONException { return inspect().checkpoints; }

    boolean automatic() { return Boolean.TRUE.equals(store.getAll().get("daily")); }

    boolean automatic(boolean on) {
        synchronized (store) {
            if (!inScope()) return false;
            Map<String, ?> stored = store.getAll();
            Object daily = stored.get("daily"), lastDaily = stored.get("lastDaily");
            if ((daily != null && !(daily instanceof Boolean)) || (lastDaily != null && !(lastDaily instanceof Long)))
                return false;
            return checked(store,store.edit().putBoolean("daily",on),stored,"daily");
        }
    }

    boolean save(String reason) throws JSONException {
        synchronized (store) {
            if (!inScope()) return false;
            long now = System.currentTimeMillis();
            Map<String, ?> stored = store.getAll();
            boolean daily = "daily".equals(reason);
            if (daily) {
                Object last = stored.get("lastDaily");
                if (!Boolean.TRUE.equals(stored.get("daily")) || (last != null && !(last instanceof Long))
                        || (last != null && now - (Long) last < 86400000L)) return false;
            }
            JSONObject data = backupBody(now, reason);
            for (int i = 0; i < KEYS.length; i++) {
                String raw = validatedData(i, DATA_KEYS[i]);
                if (raw == null) raw = validatedData(i, previousKey(i));
                if (raw != null) data.put(KEYS[i],raw);
            }
            if (data.length() == 4) return "before".equals(reason);

            SharedPreferences.Editor edit = store.edit();
            Object old = stored.get(HISTORY);
            JSONArray previous;
            try { previous = rows(old); }
            catch (JSONException damaged) {
                if (daily || !Profile.preserveUnreadable(edit, stored, "history_unreadable", old)) return false;
                previous = previousHistory(stored);
            }
            JSONObject row = wrap(data);
            JSONArray next = new JSONArray().put(row);
            for (int i = 0; i < Math.min(previous.length(),KEEP-1); i++) next.put(previous.get(i));
            String encoded = next.toString();
            if (encoded.length() > MAX_HISTORY_SIZE || !inScope()) return false;
            edit.putString(HISTORY, encoded).putString(HISTORY_PREVIOUS, new JSONArray().put(row).toString());
            if (daily) edit.putLong("lastDaily",now);
            return checked(store,edit,stored,HISTORY,HISTORY_PREVIOUS,"lastDaily");
        }
    }

    private String validatedData(int kind, String key) {
        try {
            String raw = component(kind).getString(key,"");
            return raw.isEmpty() ? null : validate(kind,raw).toString();
        } catch (JSONException | ClassCastException | StackOverflowError invalid) { return null; }
    }

    /** Return only valid, current primary data for a targeted change. A backup is never edited in place. */
    String editable(int kind) throws JSONException {
        if (!inScope() || kind<0 || kind>1) throw new JSONException("Inactive component");
        Object saved=component(kind).getAll().get(DATA_KEYS[kind]);
        if (saved==null || "".equals(saved)) return null;
        if (!(saved instanceof String)) throw new JSONException("Invalid component");
        validate(kind,(String)saved);
        return (String)saved;
    }

    boolean apply(RecoveryChange change) throws JSONException {
        if (change==null || change.count==0 || change.kind<0 || change.kind>1) return false;
        SharedPreferences profiles=context.getSharedPreferences("lucent_local_profiles",0);
        SharedPreferences spaces=context.getSharedPreferences("lucent_spaces"+profileSuffix,0);
        synchronized (profiles) {
            synchronized (spaces) {
                synchronized (store) {
                    int kind=change.kind;
                    SharedPreferences target=component(kind);
                    synchronized (target) {
                        if (!inScope() || !change.before.equals(editable(kind))) return false;
                        validate(kind,change.after);
                        if (!save("before") || !inScope() || !change.before.equals(editable(kind))) return false;
                        String key=DATA_KEYS[kind], previous=previousKey(kind);
                        Map<String,?> original=target.getAll();
                        if (original.containsKey(previous) && !(original.get(previous) instanceof String)) return false;
                        SharedPreferences.Editor editor=target.edit().putString(previous,change.before).putString(key,change.after);
                        return checked(target,editor,original,key,previous);
                    }
                }
            }
        }
    }

    /** A failed commit can still change the process's preference map. Restore only our own touched keys. */
    private static boolean checked(SharedPreferences prefs,SharedPreferences.Editor edit,Map<String,?> before,String... keys) {
        try { if (edit.commit()) return true; }
        catch (RuntimeException failed) { /* Fall through to the original values. */ }
        try {
            SharedPreferences.Editor rollback=prefs.edit();
            for (String key:keys) {
                Object value=before.get(key);
                if (value==null) rollback.remove(key);
                else if (value instanceof String) rollback.putString(key,(String)value);
                else if (value instanceof Long) rollback.putLong(key,(Long)value);
                else if (value instanceof Boolean) rollback.putBoolean(key,(Boolean)value);
            }
            rollback.commit();
        } catch (RuntimeException unavailable) { /* Report failure. The checkpoint remains available. */ }
        return false;
    }

    boolean restore(Entry entry,int kind) throws JSONException {
        synchronized(store) {
            if (!inScope() || entry == null || kind<0 || kind>=KEYS.length || !entry.has(kind)
                    || !suffix.equals(entry.suffix) || !profileSuffix.equals(entry.profileSuffix)) return false;
            String raw = entry.data.getString(KEYS[kind]);
            raw = kind == ROUTINES ? RoutineEngine.checkpoint(raw,true).toString() : validate(kind,raw).toString();
            SharedPreferences target = component(kind);
            synchronized (target) {
                Map<String, ?> values = target.getAll();
                String key = DATA_KEYS[kind];
                Object old = values.get(key);
                SharedPreferences.Editor edit = target.edit();
                if (old != null && !"".equals(old)) {
                    String readable = validatedData(kind, key);
                    if (readable == null) {
                        if (!Profile.preserveUnreadable(edit, values, "unreadable", old)) return false;
                    } else edit.putString(previousKey(kind), (String) old);
                }
                if (!save("before") || !inScope()) return false;
                return checked(target,edit.putString(key,raw),values,key,previousKey(kind));
            }
        }
    }
}
