package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Profile-local Space index. Space zero retains the profile's existing storage names. */
final class LocalSpaces {
    private static final int MAX_SLOT = 64;
    private static final String[] WALLPAPERS = {"lucent-wallpaper", "phone-wallpaper"};
    private static final String HOME = "Home";
    static final int MAX_SPACES = 8;
    static final int MAX_NAME_LENGTH = 32;
    private static final String STATE = "spaces";
    private final Context context;
    private final String profileSuffix;
    private final SharedPreferences index;

    LocalSpaces(Context context) {
        this.context = context;
        profileSuffix = LocalProfiles.suffix(context);
        index = preferences("lucent_spaces", profileSuffix);
    }

    static String suffix(Context context) {
        LocalSpaces spaces = new LocalSpaces(context);
        return spaces.storageSuffix(spaces.read().active);
    }

    private String storageSuffix(int id) {
        return id == 0 ? profileSuffix : profileSuffix + "_s" + id;
    }

    List<String> names() {
        State state = read();
        List<String> names = new ArrayList<>();
        names.add(HOME);
        for (int id : state.order) names.add(state.names.get(id));
        return names;
    }

    String current() {
        State state = read();
        return state.active == 0 ? HOME : state.names.get(state.active);
    }

    boolean select(String name) {
        State state = read();
        int id = find(state, name);
        if (id < 0) return false;
        if (state.active == id) return true;
        state.active = id;
        return write(state);
    }

    boolean duplicate(String newName) { return create(newName, null); }

    boolean create(String newName, SpacePreset preset) {
        State state = read();
        String name = cleanName(newName);
        if (!state.valid || !sameProfile() || name.isEmpty() || find(state, name) >= 0
                || state.order.size() >= MAX_SPACES - 1) return false;
        int id = 1;
        while (id <= MAX_SLOT && (state.names.containsKey(id) || occupied(storageSuffix(id)))) id++;
        if (id > MAX_SLOT) return false;
        try {
            if (!copyTo(storageSuffix(id), name, preset)) return false;
        } catch (JSONException | ClassCastException | IOException badSource) {
            return false;
        }
        state.order.add(id);
        state.names.put(id, name);
        state.active = id;
        return write(state);
    }

    boolean rename(String newName) {
        State state = read();
        String name = cleanName(newName);
        if (state.active == 0 || name.isEmpty() || find(state, name) >= 0) return false;
        state.names.put(state.active, name);
        return write(state);
    }

    boolean move(int delta) {
        if (delta != -1 && delta != 1) return false;
        State state = read();
        int from = state.order.indexOf(state.active);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= state.order.size()) return false;
        state.order.remove(from);
        state.order.add(to, state.active);
        return write(state);
    }

    /** Folder covers are shared files. Keep them while any configuration references them. */
    boolean referencesArt(String token) {
        if (token == null || !token.matches("[a-f0-9]{32}")) return true;
        int profiles = LocalProfiles.names(context).size();
        for (int profile = 0; profile < profiles; profile++) {
            String owner = profile == 0 ? "" : "_p" + profile;
            State state = read(preferences("lucent_spaces", owner));
            if (!state.valid) return true;
            List<Integer> ids = new ArrayList<>(state.order);
            ids.add(0);
            for (int id : ids) {
                String suffix = id == 0 ? owner : owner + "_s" + id;
                SharedPreferences ui = preferences("nocturne_ui", suffix);
                SharedPreferences backups = preferences("nocturne_backups", suffix);
                if (containsArt(ui, "profile", token) || containsArt(ui, "last_good", token)
                        || containsArt(backups, "manual", token)) return true;
            }
        }
        return false;
    }

    private static boolean containsArt(SharedPreferences data, String key, String token) {
        try {
            String raw = data.getString(key, "");
            if (raw.isEmpty()) return false;
            if (raw.length() > Profile.MAX_SIZE) return true;
            JSONObject config = new JSONObject(raw);
            if (!config.has(AppFolders.DETAILS)) return false;
            JSONObject folders = config.getJSONObject(AppFolders.DETAILS);
            for (java.util.Iterator<String> names = folders.keys(); names.hasNext();) {
                if (token.equals(folders.getJSONObject(names.next()).optString("art"))) return true;
            }
            return false;
        } catch (JSONException | ClassCastException unreadable) {
            return true;
        }
    }

    private boolean occupied(String target) {
        for (String prefix : WALLPAPERS) {
            if (new File(context.getFilesDir(), prefix + target + ".jpg").exists()) return true;
        }
        for (String library : new String[]{"nocturne_ui","nocturne_layouts","nocturne_themes","nocturne_backups"}) {
            if (!preferences(library, target).getAll().isEmpty()) return true;
        }
        return false;
    }

    private boolean copyTo(String target, String nameForPreset, SpacePreset preset) throws JSONException, IOException {
        String profile = new Profile(context).json();
        HomeLayouts layouts = new HomeLayouts(context);
        JSONObject snapshots = new JSONObject();
        for (String name : layouts.names()) snapshots.put(name, layouts.snapshot(name).json());
        String active = layouts.activeName();
        if (preset != null) {
            JSONObject copy = new JSONObject(profile);
            preset.apply(copy);
            profile = copy.toString();
            if (profile.length() > Profile.MAX_SIZE) return false;
            // A preset gets a fresh layout library. Duplication retains the full library.
            snapshots = new JSONObject().put(nameForPreset, preset.layout().json());
            active = nameForPreset;
        }
        String library = new JSONObject().put("schema", 1).put("active", active)
                .put("layouts", snapshots).toString();
        LucentThemes themes = new LucentThemes(context);
        JSONObject collection = new JSONObject();
        for (String name : themes.names()) {
            JSONObject theme = themes.get(name);
            if (theme != null) collection.put(name, LucentThemes.filter(theme));
        }
        if (preset == null) {
            String source = suffix(context);
            for (String prefix : WALLPAPERS) {
                File file = new File(context.getFilesDir(), prefix + source + ".jpg");
                if (!file.isFile()) continue;
                if (file.length() > 16_000_000L) return false;
                Files.copy(file.toPath(), new File(context.getFilesDir(), prefix + target + ".jpg").toPath());
            }
        }
        // Commit the data first. A failed copy never makes a partial Space selectable.
        return preferences("nocturne_ui", target).edit().putString("profile", profile)
                .putString("last_good", profile).commit()
                && writeLibrary("nocturne_layouts", target, "layouts", library)
                && writeLibrary("nocturne_themes", target, "themes", collection.toString());
    }

    private boolean writeLibrary(String file, String target, String key, String value) {
        return preferences(file, target).edit().putString(key, value).putString("previous", value).commit();
    }

    private SharedPreferences preferences(String name, String suffix) {
        return context.getSharedPreferences(name + suffix, Context.MODE_PRIVATE);
    }

    private boolean sameProfile() {
        return profileSuffix.equals(LocalProfiles.suffix(context));
    }

    private static String cleanName(String source) {
        if (source == null) return "";
        String name = source.trim();
        return name.length() <= MAX_NAME_LENGTH && name.codePoints().noneMatch(code -> Character.isISOControl(code) || Character.getType(code) == Character.FORMAT) ? name : "";
    }

    private static int find(State state, String name) {
        if (HOME.equalsIgnoreCase(name)) return 0;
        for (int id : state.order) if (state.names.get(id).equalsIgnoreCase(name)) return id;
        return -1;
    }

    private State read() { return read(index); }

    private static State read(SharedPreferences index) {
        try {
            String raw = index.getString(STATE, "");
            if (raw.isEmpty()) return new State(true);
            if (raw.length() > 4096) return new State(false);
            JSONObject payload = new JSONObject(raw);
            if (payload.getInt("schema") != 1) return new State(false);
            JSONArray rows = payload.getJSONArray("items");
            if (rows.length() >= MAX_SPACES) return new State(false);
            State state = new State(true);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                int id = row.getInt("id");
                String name = row.getString("name");
                if (id <= 0 || id > MAX_SLOT || state.names.containsKey(id)
                        || name.isEmpty() || !cleanName(name).equals(name) || find(state, name) >= 0)
                    return new State(false);
                state.order.add(id);
                state.names.put(id, name);
            }
            int active = payload.getInt("active");
            if (state.names.containsKey(active)) state.active = active;
            return state;
        } catch (JSONException | ClassCastException invalid) {
            // Recover to the profile Home without writing over the unreadable index.
            return new State(false);
        }
    }

    private boolean write(State state) {
        if (!state.valid || !sameProfile()) return false;
        try {
            JSONArray rows = new JSONArray();
            for (int id : state.order) {
                rows.put(new JSONObject().put("id", id).put("name", state.names.get(id)));
            }
            JSONObject payload = new JSONObject().put("schema", 1).put("active", state.active).put("items", rows);
            return index.edit().putString(STATE, payload.toString()).commit();
        } catch (JSONException invalid) {
            return false;
        }
    }

    private static final class State {
        final boolean valid;
        final List<Integer> order = new ArrayList<>();
        final Map<Integer, String> names = new HashMap<>();
        int active;

        State(boolean valid) {
            this.valid = valid;
        }
    }
}
