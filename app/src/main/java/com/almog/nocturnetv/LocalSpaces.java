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
    static final int MAX_ARCHIVED = 16;
    static final int MAX_TRANSFER_SIZE = SpaceTransfer.MAX_SIZE;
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

    static final class Preview {
        final String suffix, layoutName, wallpaper, theme;
        final HomeLayouts.Layout layout;
        Preview(String scope, HomeLayouts layouts, JSONObject settings) {
            suffix = scope;
            layoutName = layouts.activeName();
            layout = layouts.active();
            wallpaper = settings.optString("wallpaper","aurora");
            theme = settings.optString("theme","ice");
        }
    }

    Preview preview(String name) {
        State state = read();
        int id = find(state,name);
        if (!state.valid || !sameProfile() || (id != 0 && !state.order.contains(id))) return null;
        String scope = storageSuffix(id);
        try {
            String raw = preferences("nocturne_ui",scope).getString("profile","");
            JSONObject settings = raw.isEmpty() ? new JSONObject() : Profile.validate(raw);
            return new Preview(scope,new HomeLayouts(preferences("nocturne_layouts",scope)),settings);
        } catch (JSONException | ClassCastException invalid) { return null; }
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

    int currentId() { return read().active; }

    int id(String name) { return find(read(), name); }

    boolean select(String name) {
        State state = read();
        return select(state, find(state, name));
    }

    boolean select(int id) { return select(read(), id); }

    private boolean select(State state, int id) {
        if (id != 0 && !state.order.contains(id)) return false;
        if (state.active == id) return state.valid && sameProfile();
        state.active = id;
        return write(state);
    }

    List<String> archivedNames() {
        State state = read();
        List<String> names = new ArrayList<>();
        for (int id : state.archived) names.add(state.names.get(id));
        return names;
    }

    boolean archiveCurrent() {
        State state = read();
        if (state.active == 0 || state.archived.size() >= MAX_ARCHIVED) return false;
        state.order.remove(Integer.valueOf(state.active));
        state.archived.add(state.active);
        state.active = 0;
        return write(state);
    }

    boolean restore(String name) {
        State state = read();
        int id = find(state, name);
        if (!state.archived.contains(id) || state.order.size() >= MAX_SPACES - 1) return false;
        state.archived.remove(Integer.valueOf(id));
        state.order.add(id);
        return write(state);
    }

    String exportCurrent() throws JSONException { return exportCurrent(null); }

    String exportCurrent(HomeLayouts.Layout currentComposition) throws JSONException {
        synchronized (index) {
            if (!sameProfile()) throw new JSONException("The active profile changed");
            HomeLayouts.Layout layout = currentComposition == null ? new HomeLayouts(context).active() : currentComposition;
            return SpaceTransfer.export(current(), new Profile(context), layout);
        }
    }

    boolean importNew(String newName, String json) {
        try {
            SpaceTransfer transfer = SpaceTransfer.read(json);
            synchronized (index) {
                State state = read();
                String name = cleanName(newName == null || newName.trim().isEmpty() ? transfer.name : newName);
                int id = newId(state, name);
                if (id < 0) return false;
                String target = storageSuffix(id);
                JSONObject profile = new JSONObject(new Profile(context).json());
                transfer.apply(profile);
                String settings = profile.toString();
                String library = new JSONObject().put("schema", 1).put("active", name)
                        .put("layouts", new JSONObject().put(name, transfer.layout.json())).toString();
                if (settings.length() > Profile.MAX_SIZE || !writeSettings(target, settings)
                        || !writeLibrary("nocturne_layouts", target, "layouts", library)) return false;
                return activateNew(state, id, name);
            }
        } catch (JSONException | ClassCastException badImport) {
            return false;
        }
    }

    boolean duplicate(String newName) { return create(newName, null); }

    boolean create(String newName, SpacePreset preset) {
        synchronized (index) {
            State state = read();
            String name = cleanName(newName);
            int id = newId(state, name);
            if (id < 0) return false;
            try {
                if (!copyTo(storageSuffix(id), name, preset)) return false;
            } catch (JSONException | ClassCastException | IOException badSource) {
                return false;
            }
            return activateNew(state, id, name);
        }
    }

    private int newId(State state, String name) {
        if (!state.valid || !sameProfile() || name.isEmpty() || find(state, name) >= 0
                || state.order.size() >= MAX_SPACES - 1) return -1;
        int id = 1;
        while (id <= MAX_SLOT && (state.names.containsKey(id) || occupied(storageSuffix(id)))) id++;
        return id <= MAX_SLOT ? id : -1;
    }

    private boolean activateNew(State state, int id, String name) {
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
        // Include unpublished slots too. Interrupted imports can still reference a cover.
        for (int profile = 0; profile <= 7; profile++) {
            String owner = profile == 0 ? "" : "_p" + profile;
            State state = read(preferences("lucent_spaces", owner));
            if (!state.valid) return true;
            List<Integer> ids = new ArrayList<>(state.names.keySet());
            ids.add(0);
            for (int id : ids) {
                String suffix = id == 0 ? owner : owner + "_s" + id;
                SharedPreferences ui = preferences("nocturne_ui", suffix);
                SharedPreferences backups = preferences("nocturne_backups", suffix);
                if (containsArt(ui, "profile", token) || containsArt(ui, "last_good", token)
                        || containsArt(backups, "manual", token) || containsHistoryArt(backups, token)) return true;
            }
        }
        return false;
    }

    private static boolean containsHistoryArt(SharedPreferences backups, String token) {
        try {
            return backups.getString("history", "").contains(token)
                    || backups.getString("history_previous", "").contains(token);
        } catch (ClassCastException unreadable) {
            return true;
        }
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
        if (PhotoLibrary.occupied(context,target) || VideoStorage.file(context,target).exists() || LocalArtwork.appDirectory(context,target).exists()
                || new File(context.getFilesDir(),"images"+target+".zip").exists()
                || new File(context.getFilesDir(),"images"+target+"-alternate.zip").exists()
                || new File(context.getFilesDir(),"images"+target+"-undo.zip").exists()) return true;
        for (String prefix : WALLPAPERS) {
            String base = prefix + target + ".jpg";
            for (String extension : new String[]{"", ".bak", ".new"}) {
                if (new File(context.getFilesDir(), base + extension).exists()) return true;
            }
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
            if (!VideoStorage.copy(context,source,target) || !PhotoLibrary.copy(context,source,target)) return false;
            for (String prefix : WALLPAPERS) {
                File file = LocalArtwork.stableFile(new File(context.getFilesDir(), prefix + source + ".jpg"));
                if (!file.isFile()) continue;
                if (file.length() > 16_000_000L) return false;
                Files.copy(file.toPath(), new File(context.getFilesDir(), prefix + target + ".jpg").toPath());
            }
        }
        if (!copyBanners(suffix(context),target)) return false;
        // Commit the data first. A failed copy never makes a partial Space selectable.
        return writeSettings(target, profile)
                && writeLibrary("nocturne_layouts", target, "layouts", library)
                && writeLibrary("nocturne_themes", target, "themes", collection.toString());
    }

    private boolean copyBanners(String source, String target) throws IOException {
        File origin = LocalArtwork.appDirectory(context,source);
        if (!origin.exists()) return true;
        File[] files = origin.listFiles();
        if (files == null) return false;
        java.util.Map<String,File> banners = new java.util.LinkedHashMap<>();
        for (File file : files) {
            String name = file.getName();
            if (name.endsWith(".bak")) name = name.substring(0,name.length()-4);
            if (!name.matches("[A-Za-z0-9_.]{1,210}[.]jpg")) continue;
            File stable = LocalArtwork.stableFile(new File(origin,name));
            if (!stable.isFile() || stable.length() > 16_000_000L) return false;
            banners.put(name,stable);
        }
        File destination = LocalArtwork.appDirectory(context,target);
        if (!banners.isEmpty() && !destination.mkdirs()) return false;
        for (java.util.Map.Entry<String,File> entry : banners.entrySet())
            Files.copy(entry.getValue().toPath(),new File(destination,entry.getKey()).toPath());
        return true;
    }

    private boolean writeSettings(String target, String profile) {
        return preferences("nocturne_ui", target).edit().putString("profile", profile)
                .putString("last_good", profile).commit();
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
        for (Map.Entry<Integer,String> entry : state.names.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(name)) return entry.getKey();
        }
        return -1;
    }

    private State read() { return read(index); }

    private static State read(SharedPreferences index) {
        try {
            String raw = index.getString(STATE, "");
            if (raw.isEmpty()) return new State(true, raw);
            if (raw.length() > 4096) return new State(false, "");
            JSONObject payload = new JSONObject(raw);
            int schema = payload.getInt("schema");
            if (schema != 1 && schema != 2) return new State(false, "");
            State state = new State(true, raw);
            if (!readRows(state, payload.getJSONArray("items"), state.order, MAX_SPACES - 1)
                    || schema == 2 && !readRows(state, payload.getJSONArray("archived"), state.archived, MAX_ARCHIVED))
                return new State(false, "");
            int active = payload.getInt("active");
            if (state.order.contains(active)) state.active = active;
            return state;
        } catch (JSONException | ClassCastException invalid) {
            // Recover to the profile Home without writing over the unreadable index.
            return new State(false, "");
        }
    }

    private static boolean readRows(State state, JSONArray rows, List<Integer> destination, int max) throws JSONException {
        if (rows.length() > max) return false;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            int id = row.getInt("id");
            String name = row.getString("name");
            if (id <= 0 || id > MAX_SLOT || state.names.containsKey(id) || name.isEmpty()
                    || !cleanName(name).equals(name) || find(state, name) >= 0) return false;
            destination.add(id);
            state.names.put(id, name);
        }
        return true;
    }

    private static JSONArray writeRows(State state, List<Integer> ids) throws JSONException {
        JSONArray rows = new JSONArray();
        for (int id : ids) rows.put(new JSONObject().put("id", id).put("name", state.names.get(id)));
        return rows;
    }

    private boolean write(State state) {
        synchronized (index) {
            if (!state.valid || !sameProfile()) return false;
            try {
                if (!state.raw.equals(index.getString(STATE, ""))) return false;
                JSONObject payload = new JSONObject().put("schema", 2).put("active", state.active)
                        .put("items", writeRows(state, state.order)).put("archived", writeRows(state, state.archived));
                return index.edit().putString(STATE, payload.toString()).commit();
            } catch (JSONException | ClassCastException invalid) {
                return false;
            }
        }
    }

    private static final class State {
        final boolean valid;
        final String raw;
        final List<Integer> order = new ArrayList<>();
        final List<Integer> archived = new ArrayList<>();
        final Map<Integer, String> names = new HashMap<>();
        int active;

        State(boolean valid, String raw) {
            this.valid = valid;
            this.raw = raw;
        }
    }
}
