package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import org.json.*;

/** Portable configuration with a staged import under a previously unused profile ID. */
final class ProfileArchive {
    static final int MAX_BYTES = 8_000_000;
    private static final int MAX_SLOT = 64;
    private static final String FORMAT = "nocturne-profile", INDEX = "lucent_local_profiles",
            SPACES = "lucent_spaces", UI = "nocturne_ui", LAYOUTS = "nocturne_layouts",
            THEMES = "nocturne_themes", ROUTINES = "lucent_routines", RULES = "rules_v1";
    private static final String[] STORES = {SPACES, UI, LAYOUTS, THEMES, ROUTINES, "nocturne_backups",
            "lucent_commands", "horizon_extensions", "nocturne_home_assistant", "nocturne_suggestions",
            "lucent_companion_trust", "lucent_server_health"};
    private static final Pattern APP = Pattern.compile("[A-Za-z0-9_]+(?:[.][A-Za-z0-9_]+)+");
    private static final Pattern URL = Pattern.compile("(?i)(://|(?:https?|ftps?|intent|file|content|data|mailto|magnet|javascript|wss?):)");
    private static final String[] FLAGS = {"keepSearchHistory","clock", "lucentClockFrame", "lucentBrand", "lucentGreeting",
            "lucentDepth", "lucentNightWallpaper", "lucentHighContrast", "reduceMotion", "lucentIsland",
            "lucentIslandPrivacy", "dynamicArtwork", "focus", "performance", "hero", "status", "lucentAgenda",
            "lucentSuggestions", "smartDock", "lucentMedia", "eclipseMedia", "module.network",
            "module.performance", "module.ambient", "lucentAutoFolder", "favoritesInitialized",
            "tileOrderCustom", "controlCatalog", "shortcutsConfigured", "ambientPhotosAllSpaces"};
    private static final String[][] OPTIONS = {
            {"lucentLibraryOrder","manual","name","newest","recent","frequent"},
            {"lucentDockWidth", "full", "compact", "frameless", "square", "adaptive"},
            {"lucentAmbientStyle", "landscape", "black", "glass", "playing", "weather", "calendar", "analog", "photos","gallery","dashboard","music"},
            {"language", "device", "en", "he"}, {"appShape", "landscape", "square"}, {"mediaShape", "landscape", "portrait"},
            {"motionProfile", "performance", "balanced", "cinematic"}, {"density", "spacious", "compact"},
            {"cards", "compact", "normal", "large"}, {"icons", "small", "normal", "large"},
            {"date", "long", "short", "numeric"}, {"ambient", "off", "5", "15", "30"},
            {"ambientPhotosInterval", "15", "30", "60", "120"}, {"dimming", "normal", "deep"},
            {"preset", "lucent", "zenith", "eclipse", "cinematic", "minimal", "classic", "media"}
    };
    private static final String[] APP_LISTS = {"favorites", "hidden", "appOrder", "lucentControlApps",
            "lucentFolderExclusions", AppFolders.KNOWN};
    private static final List<String> ROWS = Arrays.asList("favorites", "apps", "resume", "next", "movies",
            "shows", "recent", "module:network", "module:performance", "module:ambient");
    private static final List<String> TILES = ControlTiles.ALL;

    private ProfileArchive() {}

    static final class Preview {
        final String sourceName;
        final int spaceCount, archivedCount, routineCount;

        final int generation;
        final boolean recovered;
        Preview(String name, int spaces, int archived, int routines, int generation, boolean recovered) {
            this.recovered = recovered;
            this.generation = generation;
            sourceName = name;
            spaceCount = spaces;
            archivedCount = archived;
            routineCount = routines;
        }
    }

    static byte[] read(InputStream input) throws IOException {
        if (input == null) throw new IOException("Archive is unavailable");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = input.read(buffer)) != -1;) {
            if (n == 0) {
                int value = input.read();
                if (value == -1) break;
                buffer[0] = (byte) value;
                n = 1;
            }
            if (n > MAX_BYTES - output.size()) throw new IOException("Archive exceeds size limit");
            output.write(buffer, 0, n);
        }
        return output.toByteArray();
    }

    static byte[] exportCurrent(Context context) throws JSONException {
        return exportCurrent(context,0);
    }

    static byte[] exportCurrent(Context context, int generation) throws JSONException {
        synchronized (prefs(context, INDEX)) {
            String suffix = LocalProfiles.suffix(context);
            SharedPreferences spaceIndex = prefs(context, SPACES + suffix);
            synchronized (spaceIndex) {
                JSONObject state = spaceIndex(spaceIndex);
                boolean[] recovered = {false};
                JSONArray spaces = new JSONArray().put(exportSpace(context, suffix, 0, "Home", false, recovered));
                for (String group : new String[]{"items", "archived"}) {
                    JSONArray rows = state.getJSONArray(group);
                    for (int i = 0; i < rows.length(); i++) {
                        JSONObject row = rows.getJSONObject(i);
                        require(label(row.opt("name"), LocalSpaces.MAX_NAME_LENGTH), "Invalid Space name");
                        spaces.put(exportSpace(context, suffix, integer(row, "id", 1, MAX_SLOT),
                                row.getString("name"), group.equals("archived"),recovered));
                    }
                }
                String raw = stored(prefs(context, ROUTINES + suffix), RULES);
                JSONArray routines = raw.isEmpty() ? new JSONArray() : routineFilter(raw, ids(spaces));
                JSONObject document = new JSONObject().put("name", LocalProfiles.current(context))
                        .put("activeSpace", state.getInt("active"))
                        .put("spaces", spaces).put("routines", routines);
                if (recovered[0]) document.put("recovered",true);
                if (generation != 0) document.put("generation",generation);
                validate(document);
                String payload = document.toString();
                byte[] bytes = new JSONObject().put("format", FORMAT).put("schema", 1)
                        .put("payload", payload).put("crc32", checksum(payload)).toString()
                        .getBytes(StandardCharsets.UTF_8);
                require(bytes.length <= MAX_BYTES, "Archive exceeds size limit");
                return bytes;
            }
        }
    }

    static Preview inspect(byte[] bytes) throws JSONException {
        return validate(decode(bytes));
    }

    static int importAsNew(Context context, byte[] bytes, String requestedName)
            throws JSONException, IOException {
        JSONObject archive = decode(bytes);
        validate(archive);
        String name = requestedName == null ? "" : requestedName.trim();
        require(label(name, 24), "Invalid profile name");
        SharedPreferences index = prefs(context, INDEX);
        synchronized (index) {
            List<String> names = LocalProfiles.allNames(context);
            require(names.size() < 8, "All profile slots are in use");
            for (String other : names)
                require(!name.equalsIgnoreCase(other), "Profile name is already in use");
            int id = LocalProfiles.freeSlot(context,ids(archive.getJSONArray("spaces")));
            require(id > 0,"No safe profile slot available");
            String suffix = "_p" + id;
            List<Write> writes = destination(context, suffix, archive);
            List<Write> attempted = new ArrayList<>();
            boolean publishing = false;
            try {
                for (Write write : writes) {
                    attempted.add(write);
                    if (!write.save()) throw new IOException("Could not save imported configuration");
                }
                publishing = true;
                if (!index.edit().putString("p" + id, name).commit())
                    throw new IOException("Could not publish imported profile");
                return id;
            } catch (IOException | RuntimeException failure) {
                // Android changes the in-memory map even when commit reports a disk failure.
                boolean hidden = !publishing || undo(index, "p" + id);
                if (hidden) for (Write write : attempted) write.discard(context);
                throw failure;
            }
        }
    }

    private static boolean undo(SharedPreferences store, String... keys) {
        try {
            SharedPreferences.Editor edit = store.edit();
            for (String key : keys) edit.remove(key);
            return edit.commit();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static final class Write {
        final SharedPreferences store;
        final String name;
        final String value;
        final String[] keys;

        Write(Context context, String name, JSONObject value, String... keys) {
            this.store = prefs(context, name);
            this.name = name;
            this.value = value.toString();
            this.keys = keys;
        }

        boolean save() {
            SharedPreferences.Editor edit = store.edit();
            for (String key : keys) edit.putString(key, value);
            return edit.commit();
        }

        void discard(Context context) {
            if (undo(store, keys)) {
                try { context.deleteSharedPreferences(name); }
                catch (RuntimeException ignored) { /* A surviving file reserves this profile slot. */ }
            }
        }
    }

    private static List<Write> destination(Context context, String suffix, JSONObject archive) throws JSONException {
        List<Write> writes = new ArrayList<>();
        JSONArray items = new JSONArray(), archived = new JSONArray();
        JSONArray spaces = archive.getJSONArray("spaces");
        for (int i = 0; i < spaces.length(); i++) {
            JSONObject space = spaces.getJSONObject(i);
            int id = space.getInt("id");
            String scope = scope(suffix, id);
            if (id != 0) {
                JSONArray list = space.getBoolean("archived") ? archived : items;
                list.put(new JSONObject().put("id", id).put("name", space.getString("name")));
            }
            writes.add(new Write(context, UI + scope, space.getJSONObject("settings"), "profile", "last_good"));
            writes.add(new Write(context, LAYOUTS + scope, space.getJSONObject("layouts"), "layouts", "previous"));
            writes.add(new Write(context, THEMES + scope, space.getJSONObject("themes"), "themes", "previous"));
        }
        JSONObject state = new JSONObject().put("schema", 2).put("active", archive.getInt("activeSpace"))
                .put("items", items).put("archived", archived);
        writes.add(new Write(context, SPACES + suffix, state, "spaces"));
        writes.add(new Write(context, ROUTINES + suffix, routineStore(archive.getJSONArray("routines")), RULES));
        return writes;
    }

    static boolean occupied(Context context, String suffix, Set<Integer> spaceIds) throws IOException {
        File files = context.getFilesDir();
        Pattern owned = Pattern.compile(".*" + suffix + "(?:_s[0-9]+)?(?=$|[.-]).*");
        for (File dir : new File[]{files, new File(files.getParentFile(), "shared_prefs")}) {
            if (!dir.exists()) continue;
            String[] names = dir.list();
            if (names == null) throw new IOException("Could not check existing profile data");
            for (String name : names) if (owned.matcher(name).matches()) return true;
        }
        // Also check preference maps from pending writes that have yet to reach disk.
        for (String base : STORES)
            if (!prefs(context, base + suffix).getAll().isEmpty()) return true;
        for (int id : spaceIds) {
            if (id == 0) continue;
            for (String base : new String[]{UI, LAYOUTS, THEMES, "nocturne_backups"})
                if (!prefs(context, base + scope(suffix, id)).getAll().isEmpty()) return true;
        }
        return false;
    }

    private static JSONObject spaceIndex(SharedPreferences store) throws JSONException {
        String raw = stored(store, "spaces");
        if (raw.isEmpty()) return new JSONObject().put("active", 0).put("items", new JSONArray())
                .put("archived", new JSONArray());
        JSONObject state = object(raw, 4096);
        if (integer(state, "schema", 1, 2) == 1) state.put("archived", new JSONArray());
        integer(state, "active", 0, MAX_SLOT);
        require(state.getJSONArray("items").length() < LocalSpaces.MAX_SPACES
                && state.getJSONArray("archived").length() <= LocalSpaces.MAX_ARCHIVED, "Too many Spaces");
        return state;
    }

    private static JSONObject exportSpace(Context context, String suffix, int id, String name, boolean archived, boolean[] recovered)
            throws JSONException {
        String scope = scope(suffix, id);
        JSONObject settings = sourceSettings(prefs(context, UI + scope),recovered);
        JSONObject layoutSource = sourceObject(prefs(context, LAYOUTS + scope), "layouts", 200_000, true,recovered);
        JSONObject layouts = new JSONObject();
        JSONObject saved = layoutSource.optJSONObject("layouts");
        if (saved != null) for (Iterator<String> names = saved.keys(); names.hasNext();) {
            String key = names.next();
            layouts.put(key, layout(HomeLayouts.Layout.read(saved.getJSONObject(key))));
        }
        String active = layoutSource.optString("active", "");
        if (!layouts.has(active)) active = "";
        JSONObject themes = sourceObject(prefs(context, THEMES + scope), "themes", 200_000, false,recovered);
        return new JSONObject().put("id", id).put("name", name).put("archived", archived)
                .put("settings", portableSettings(settings, false))
                .put("layouts", new JSONObject().put("schema", 1).put("active", active).put("layouts", layouts))
                .put("themes", portableThemes(themes));
    }

    private static JSONObject sourceSettings(SharedPreferences store, boolean[] recovered) throws JSONException {
        try {
            String raw = stored(store, "profile");
            if (raw.isEmpty()) return new JSONObject();
            object(raw, Profile.MAX_SIZE);
            return Profile.validate(raw);
        } catch (JSONException invalid) {
            String previous = stored(store, "last_good");
            if (previous.isEmpty()) throw invalid;
            object(previous, Profile.MAX_SIZE);
            recovered[0] = true;
            return Profile.validate(previous);
        }
    }

    private static JSONObject sourceObject(SharedPreferences store, String key, int cap, boolean layouts, boolean[] recovered)
            throws JSONException {
        JSONException failure = null;
        for (String slot : new String[]{key, "previous"}) {
            try {
                String raw = stored(store, slot);
                if (raw.isEmpty()) continue;
                JSONObject result = object(raw, cap);
                if (layouts) integer(result, "schema", 1, 1);
                JSONObject entries = layouts ? result.getJSONObject("layouts") : result;
                require(entries.length() <= (layouts ? HomeLayouts.MAX_LAYOUTS : 16), "Library exceeds limits");
                for (Iterator<String> it = entries.keys(); it.hasNext();) {
                    String name = it.next();
                    require(label(name, 32), "Invalid library name");
                    entries.getJSONObject(name);
                }
                if (slot.equals("previous")) recovered[0] = true;
                return result;
            } catch (JSONException invalid) {
                failure = invalid;
            }
        }
        if (failure != null) throw failure;
        return new JSONObject();
    }

    private static Preview validate(JSONObject root) throws JSONException {
        List<String> fields = new ArrayList<>(Arrays.asList("name","activeSpace","spaces","routines"));
        int generation = 0;
        if (root.has("generation")) {
            fields.add("generation");
            generation = integer(root,"generation",1,Integer.MAX_VALUE);
        }
        boolean recovered = root.has("recovered");
        if (recovered) {
            fields.add("recovered");
            require(Boolean.TRUE.equals(root.opt("recovered")),"Invalid recovery flag");
        }
        keys(root,fields.toArray(new String[0]));
        require(label(root.opt("name"), 24), "Invalid source profile name");
        int active = integer(root, "activeSpace", 0, MAX_SLOT);
        JSONArray spaces = root.getJSONArray("spaces");
        require(spaces.length() >= 1 && spaces.length() <= LocalSpaces.MAX_SPACES + LocalSpaces.MAX_ARCHIVED,
                "Invalid Space count");
        Set<Integer> ids = ids(spaces);
        List<String> names = new ArrayList<>();
        boolean activeFound = false;
        int archivedCount = 0;
        for (int i = 0; i < spaces.length(); i++) {
            JSONObject space = spaces.getJSONObject(i);
            keys(space, "id", "name", "archived", "settings", "layouts", "themes");
            int id = integer(space, "id", 0, MAX_SLOT);
            require(label(space.opt("name"), LocalSpaces.MAX_NAME_LENGTH), "Invalid Space name");
            String name = space.getString("name");
            require(space.opt("archived") instanceof Boolean, "Invalid Space archive status");
            boolean archived = space.getBoolean("archived");
            require((i == 0) == (id == 0) && (i != 0 || "Home".equals(name) && !archived), "Invalid Home Space");
            for (String other : names) require(!name.equalsIgnoreCase(other), "Duplicate Space name");
            names.add(name);
            if (archived) archivedCount++;
            if (!archived && id == active) activeFound = true;
            JSONObject settings = space.getJSONObject("settings");
            require(same(settings, portableSettings(settings, false)), "Invalid portable settings");
            require(settings.toString().length() <= Profile.MAX_SIZE, "Space settings exceed size limit");
            Profile.validate(settings.toString());
            validateLayouts(space.getJSONObject("layouts"));
            JSONObject themes = space.getJSONObject("themes");
            require(same(themes, portableThemes(themes)), "Invalid portable themes");
        }
        int visible = spaces.length() - archivedCount;
        require(activeFound && visible <= LocalSpaces.MAX_SPACES && archivedCount <= LocalSpaces.MAX_ARCHIVED,
                "Invalid Space selection or count");
        JSONArray routines = root.getJSONArray("routines");
        require(same(routines, routineFilter(routineStore(routines).toString(), ids)), "Invalid portable routines");
        return new Preview(root.getString("name"), visible, archivedCount, routines.length(),generation,recovered);
    }

    private static Set<Integer> ids(JSONArray spaces) throws JSONException {
        Set<Integer> ids = new HashSet<>();
        for (int i = 0; i < spaces.length(); i++)
            require(ids.add(integer(spaces.getJSONObject(i), "id", 0, MAX_SLOT)), "Duplicate Space ID");
        return ids;
    }

    private static void validateLayouts(JSONObject library) throws JSONException {
        keys(library, "schema", "active", "layouts");
        integer(library, "schema", 1, 1);
        JSONObject layouts = library.getJSONObject("layouts");
        require(layouts.length() <= HomeLayouts.MAX_LAYOUTS && library.toString().length() <= 200_000,
                "Layout library exceeds limits");
        Object active = library.opt("active");
        require(active instanceof String && ("".equals(active) || layouts.has((String) active)),
                "Invalid active layout");
        for (Iterator<String> it = layouts.keys(); it.hasNext();) {
            String name = it.next();
            require(label(name, 32), "Invalid layout name");
            JSONObject raw = layouts.getJSONObject(name);
            require(same(raw, layout(HomeLayouts.Layout.read(raw))), "Invalid portable layout");
        }
    }

    private static JSONObject layout(HomeLayouts.Layout layout) throws JSONException {
        layout.apps.removeIf(value -> !(app(value) || value.startsWith("folder:") && label(value.substring(7), 36)));
        layout.titles.values().removeIf(value -> !label(value, 24));
        if (!app(layout.shortcut)) layout.shortcut = "";
        layout.note = ""; // Free-form widget text may contain private material.
        return layout.json();
    }

    private static JSONObject routineStore(JSONArray rules) throws JSONException {
        return new JSONObject().put("schema", 2).put("rules", rules).put("history", new JSONArray());
    }

    private static JSONArray routineFilter(String raw, Set<Integer> spaces) throws JSONException {
        object(raw, 48_000);
        JSONArray rules = RoutineEngine.checkpoint(raw, true).getJSONArray("rules");
        JSONArray clean = new JSONArray();
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.getJSONObject(i);
            int scoped = rule.getInt("space");
            boolean safe = label(rule.getString("name"), 42) && (scoped == -1 || spaces.contains(scoped))
                    && portableStep(rule, spaces);
            JSONArray additional = rule.optJSONArray("additionalSteps");
            if (additional != null) for (int step = 0; step < additional.length(); step++)
                safe &= portableStep(additional.getJSONObject(step), spaces);
            if (safe) clean.put(rule);
        }
        return clean;
    }

    private static boolean portableStep(JSONObject step, Set<Integer> spaces) throws JSONException {
        String value = step.getString("value");
        switch (RoutineEngine.Action.valueOf(step.getString("action"))) {
            case WALLPAPER: return builtinWallpaper(value);
            case AMBIENT: return option("lucentAmbientStyle", value);
            case SPACE: return spaces.contains(Integer.parseInt(value));
            case OPEN_APP:
            case CONTROL_SHORTCUT: return app(value);
            case THEME:
            case LAYOUT: return label(value, 32);
            default: return false;
        }
    }

    private static JSONObject portableThemes(JSONObject source) throws JSONException {
        require(source.length() <= 16, "Too many themes");
        JSONObject clean = new JSONObject();
        for (Iterator<String> it = source.keys(); it.hasNext();) {
            String name = it.next();
            require(label(name, 32), "Invalid theme name");
            clean.put(name, portableSettings(source.getJSONObject(name), true));
        }
        return clean;
    }

    private static JSONObject portableSettings(JSONObject source, boolean theme) throws JSONException {
        JSONObject clean = new JSONObject();
        if (!theme) clean.put("version", Profile.VERSION);
        for (Iterator<String> it = source.keys(); it.hasNext();) {
            String key = it.next();
            Object value = source.opt(key);
            if (!theme && "themeSchedule".equals(key) && value instanceof JSONObject) {
                try { clean.put(key,LucentThemes.checkedSchedule((JSONObject)value)); }
                catch (JSONException invalid) { /* Skip a damaged optional schedule. */ }
                continue;
            }
            if (theme && !ThemeColors.key(key) && !Arrays.asList(LucentThemes.KEYS).contains(key) && !key.startsWith("wallTuning.")) continue;
            if (safeSetting(key, value)) clean.put(key, value);
            else if (!theme) copyOrganization(clean, key, value);
        }
        return clean;
    }

    private static boolean safeSetting(String key, Object value) {
        if (Arrays.asList(FLAGS).contains(key)) return value instanceof Boolean;
        if (!(value instanceof String)) return false;
        String text = (String) value;
        if (AmbientPlan.valid(key,text)) return true;
        if (PackDesign.KEY.equals(key)) {
            if (text.length()>8192) return false;
            try {
                Object pack=new ExtensionRegistry.RegistryJson(text).read();
                if (!(pack instanceof JSONObject)) return false;
                PackDesign.read((JSONObject)pack); return true;
            } catch (JSONException invalid) { return false; }
        }
        if (ThemeColors.key(key)) return ThemeColors.valid(key,value);
        if ("lucentRotation".equals(key) && text.startsWith("library")) return false;
        if ("wallNightFrom".equals(key) || "wallNightUntil".equals(key)) return WallpaperCycle.minutes(text,-1)>=0;
        if ("controlStyle".equals(key)) return ControlTiles.STYLES.contains(text);
        if ("wallpaper".equals(key)) return builtinWallpaper(text);
        if ("dimmingLevel".equals(key))
            return text.matches("[0-9]{2,3}") && Integer.parseInt(text) >= 45 && Integer.parseInt(text) <= 190;
        if (key.startsWith("wallTuning.")) {
            String[] parts = key.split("[.]", -1);
            return parts.length == 3 && builtinWallpaper(parts[1]) && Arrays.asList(PhoneDraft.tuning).contains(parts[2])
                    && text.matches("[0-9]{1,2}|100");
        }
        return option(key, text);
    }

    private static boolean option(String key, String value) {
        for (String[][] group : new String[][][]{PhoneDraft.options, PhoneDraft.studio, OPTIONS}) {
            for (String[] choices : group)
                if (choices[0].equals(key)) return Arrays.asList(choices).subList(1, choices.length).contains(value);
        }
        return false;
    }

    private static boolean builtinWallpaper(String value) {
        return option("wallpaper", value) && !"local".equals(value) && !"phone".equals(value) && !"gallery".equals(value);
    }

    private static void copyOrganization(JSONObject out, String key, Object value) throws JSONException {
        if (key.startsWith("appName.") && app(key.substring(8)) && ("".equals(value) || label(value, 40))) {
            out.put(key, value);
        } else if (key.startsWith("moduleSize.") && row(key.substring(11))
                && Arrays.asList("compact", "standard", "large").contains(value)) {
            out.put(key, value);
        } else if (key.matches("lucent(Morning|Day|Dusk|Evening)Layout")
                && ("".equals(value) || label(value, 32))) {
            out.put(key, value);
        } else if ("mutedSources".equals(key) && value instanceof JSONArray) {
            JSONArray filtered = strings((JSONArray) value, item -> "android".equals(item) || app(item));
            require(filtered.length()==((JSONArray)value).length(),"Invalid notification filters");
            out.put(key,filtered);
        } else if (Arrays.asList(APP_LISTS).contains(key) && value instanceof JSONArray) {
            out.put(key, strings((JSONArray) value, ProfileArchive::app));
        } else if (Arrays.asList("rowOrder", "hiddenRows").contains(key) && value instanceof JSONArray) {
            out.put(key, strings((JSONArray) value, ProfileArchive::row));
        } else if (Arrays.asList("controlTiles", "wideTiles").contains(key) && value instanceof JSONArray) {
            out.put(key, strings((JSONArray) value, TILES::contains));
        } else if ("shortcuts".equals(key) && value instanceof JSONArray) {
            out.put(key, strings((JSONArray) value, ProfileArchive::shortcut));
        } else if (value instanceof JSONObject && Arrays.asList("categories", AppFolders.DETAILS, AppFolders.OVERRIDES).contains(key)) {
            out.put(key, folders(key, (JSONObject) value));
        }
    }

    private static JSONArray strings(JSONArray values, java.util.function.Predicate<Object> allowed)
            throws JSONException {
        require(values.length() <= 512, "Settings list exceeds limit");
        JSONArray clean = new JSONArray();
        Set<Object> seen = new HashSet<>();
        for (int i = 0; i < values.length(); i++) {
            Object value = values.get(i);
            if (allowed.test(value) && seen.add(value)) clean.put(value);
        }
        return clean;
    }

    private static JSONObject folders(String key, JSONObject source) throws JSONException {
        boolean overrides = AppFolders.OVERRIDES.equals(key);
        require(source.length() <= (overrides ? 512 : AppFolders.MAX_FOLDERS), "Folder settings exceed limit");
        JSONObject clean = new JSONObject();
        for (Iterator<String> it = source.keys(); it.hasNext();) {
            String name = it.next();
            Object value = source.opt(name);
            if (overrides) {
                if (app(name) && owner(value)) clean.put(name, value);
            } else if (label(name, 36) && value instanceof JSONArray && "categories".equals(key)) {
                clean.put(name, strings((JSONArray) value, ProfileArchive::app));
            } else if (label(name, 36) && value instanceof JSONObject && AppFolders.DETAILS.equals(key)) {
                JSONObject original = (JSONObject) value, detail = new JSONObject();
                if (owner(original.opt("owner"))) detail.put("owner", original.get("owner"));
                if ("".equals(original.opt("parent")) || label(original.opt("parent"), 36))
                    detail.put("parent", original.get("parent"));
                if (Arrays.asList("", "0", "1", "2", "3", "4").contains(original.opt("color")))
                    detail.put("color", original.get("color"));
                if (original.opt("smart") instanceof String && FolderRules.validRule(original.getString("smart")))
                    detail.put("smart",original.getString("smart"));
                if (original.opt("pinned") instanceof String && FolderRules.validPinned(original.getString("pinned")))
                    detail.put("pinned",original.getString("pinned"));
                if (original.opt("icon") instanceof String && FolderRules.validIcon(original.getString("icon")))
                    detail.put("icon",original.getString("icon"));
                if (original.opt("appearance") instanceof String && FolderRules.validAppearance(original.getString("appearance")))
                    detail.put("appearance",original.getString("appearance"));
                clean.put(name, detail);
            }
        }
        return clean;
    }

    private static boolean owner(Object value) {
        if (!(value instanceof String)) return false;
        String text = (String) value;
        if (text.isEmpty()) return true;
        if (text.startsWith(AppFolders.CUSTOM)) return label(text.substring(AppFolders.CUSTOM.length()), 36);
        for (AppFolders.Kind kind : AppFolders.Kind.values())
            if (kind.name().equals(text)) return true;
        return false;
    }

    private static boolean app(Object value) {
        return value instanceof String && ((String) value).length() <= 240 && APP.matcher((String) value).matches();
    }

    private static boolean row(Object value) {
        return ROWS.contains(value) || value instanceof String && ((String) value).startsWith("category:")
                && label(((String) value).substring(9), 36);
    }

    private static boolean shortcut(Object value) {
        return TILES.contains(value) || value instanceof String && ((String) value).startsWith("app:")
                && app(((String) value).substring(4));
    }

    private static boolean label(Object value, int max) {
        if (!(value instanceof String)) return false;
        String text = (String) value;
        return !text.isEmpty() && text.length() <= max && text.equals(text.trim())
                && text.codePoints().noneMatch(code -> Character.isISOControl(code)
                    || Character.getType(code) == Character.FORMAT || Character.getType(code) == Character.SURROGATE)
                && !URL.matcher(text).find();
    }

    private static JSONObject decode(byte[] bytes) throws JSONException {
        require(bytes != null && bytes.length > 0 && bytes.length <= MAX_BYTES, "Invalid profile archive size");
        try {
            JSONObject envelope = object(StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(bytes)).toString(), MAX_BYTES);
            keys(envelope, "format", "schema", "payload", "crc32");
            require(FORMAT.equals(envelope.opt("format")) && integer(envelope, "schema", 1, 1) == 1,
                    "Unsupported profile archive format");
            Object payload = envelope.opt("payload");
            require(payload instanceof String && checksum((String) payload).equals(envelope.opt("crc32")),
                    "Profile archive checksum does not match");
            return object((String) payload, MAX_BYTES);
        } catch (java.nio.charset.CharacterCodingException invalid) {
            throw new JSONException("Profile archive must be valid UTF-8");
        }
    }

    private static String checksum(String payload) {
        CRC32 crc = new CRC32();
        crc.update(payload.getBytes(StandardCharsets.UTF_8));
        return Long.toHexString(crc.getValue());
    }

    private static String scope(String profile, int id) { return id == 0 ? profile : profile + "_s" + id; }

    private static SharedPreferences prefs(Context context, String name) {
        return context.getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    private static String stored(SharedPreferences store, String key) throws JSONException {
        Object raw = store.getAll().get(key);
        if (raw == null) return "";
        require(raw instanceof String, "Profile configuration has an invalid storage type");
        return (String) raw;
    }

    private static void keys(JSONObject object, String... names) throws JSONException {
        require(object.length() == names.length, "Unexpected archive fields");
        for (String name : names) require(object.has(name), "Missing archive fields");
    }

    private static int integer(JSONObject object, String key, int min, int max) throws JSONException {
        Object value = object.opt(key);
        require(value instanceof Integer && (int) value >= min && (int) value <= max, "Invalid archive number");
        return (int) value;
    }

    private static void require(boolean valid, String message) throws JSONException {
        if (!valid) throw new JSONException(message);
    }

    private static boolean same(Object left, Object right) throws JSONException {
        if (left instanceof JSONObject && right instanceof JSONObject) {
            JSONObject a = (JSONObject) left, b = (JSONObject) right;
            if (a.length() != b.length()) return false;
            for (Iterator<String> keys = a.keys(); keys.hasNext();) {
                String key = keys.next();
                if (!b.has(key) || !same(a.get(key), b.get(key))) return false;
            }
            return true;
        }
        if (left instanceof JSONArray && right instanceof JSONArray) {
            JSONArray a = (JSONArray) left, b = (JSONArray) right;
            if (a.length() != b.length()) return false;
            for (int i = 0; i < a.length(); i++) if (!same(a.get(i), b.get(i))) return false;
            return true;
        }
        return left.equals(right);
    }

    private static JSONObject object(String raw, int limit) throws JSONException {
        require(raw.length() <= limit, "Profile data exceeds size limit");
        StrictJson reader = new StrictJson(raw);
        Object value = reader.value(0);
        require(value instanceof JSONObject && reader.peek() == -1, "Expected a JSON object");
        return (JSONObject) value;
    }

    /** Android JSONTokener accepts non-JSON syntax and duplicate keys. */
    private static final class StrictJson {
        private final String input;
        private int pos, nodes;

        StrictJson(String input) { this.input = input; }

        int peek() {
            while (pos < input.length() && " \t\r\n".indexOf(input.charAt(pos)) >= 0) pos++;
            return pos < input.length() ? input.charAt(pos) : -1;
        }

        boolean consume(char c) {
            if (peek() != c) return false;
            pos++;
            return true;
        }

        Object value(int depth) throws JSONException {
            require(depth <= 16 && ++nodes <= 1_000_000, "JSON structure exceeds limits");
            int start = peek();
            if (start == '{') {
                pos++;
                JSONObject result = new JSONObject();
                if (consume('}')) return result;
                do {
                    String key = string();
                    require(!result.has(key) && consume(':'), "Invalid or duplicate JSON field");
                    result.put(key, value(depth + 1));
                } while (consume(','));
                require(consume('}'), "Invalid JSON object");
                return result;
            }
            if (start == '[') {
                pos++;
                JSONArray result = new JSONArray();
                if (consume(']')) return result;
                do { result.put(value(depth + 1)); } while (consume(','));
                require(consume(']'), "Invalid JSON array");
                return result;
            }
            if (start == '"') return string();
            if (literal("true")) return Boolean.TRUE;
            if (literal("false")) return Boolean.FALSE;
            if (literal("null")) return JSONObject.NULL;
            return number();
        }

        private boolean literal(String value) {
            if (!input.startsWith(value, pos)) return false;
            pos += value.length();
            return true;
        }

        private String string() throws JSONException {
            require(consume('"'), "Expected JSON string");
            StringBuilder result = new StringBuilder();
            while (pos < input.length()) {
                char c = input.charAt(pos++);
                if (c == '"') {
                    require(result.codePoints().noneMatch(code -> Character.getType(code) == Character.SURROGATE),
                            "Invalid Unicode value");
                    return result.toString();
                }
                require(c >= 0x20, "Invalid JSON string");
                if (c != '\\') {
                    result.append(c);
                    continue;
                }
                require(pos < input.length(), "Incomplete JSON escape");
                char escape = input.charAt(pos++);
                if (escape == 'u') {
                    require(pos + 4 <= input.length(), "Incomplete Unicode escape");
                    int code = 0;
                    for (int i = 0; i < 4; i++) {
                        int digit = "0123456789abcdef".indexOf(Character.toLowerCase(input.charAt(pos++)));
                        require(digit >= 0, "Invalid Unicode escape");
                        code = 16 * code + digit;
                    }
                    result.append((char) code);
                } else {
                    int index = "\"\\/bfnrt".indexOf(escape);
                    require(index >= 0, "Invalid JSON escape");
                    result.append("\"\\/\b\f\n\r\t".charAt(index));
                }
            }
            throw new JSONException("Unterminated JSON string");
        }

        private Number number() throws JSONException {
            int start = pos;
            take('-');
            if (!take('0')) digits();
            boolean decimal = take('.');
            if (decimal) digits();
            if (take('e') || take('E')) {
                decimal = true;
                if (!take('+')) take('-');
                digits();
            }
            require(pos - start <= 64, "Invalid JSON number");
            String number = input.substring(start, pos);
            try {
                if (!decimal) {
                    long value = Long.parseLong(number);
                    if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) return (int) value;
                    return value;
                }
                double value = Double.parseDouble(number);
                require(Double.isFinite(value), "Invalid JSON number");
                return value;
            } catch (NumberFormatException invalid) {
                throw new JSONException("Invalid JSON number");
            }
        }

        private void digits() throws JSONException {
            int start = pos;
            while (pos < input.length() && input.charAt(pos) >= '0' && input.charAt(pos) <= '9') pos++;
            require(pos > start, "Expected JSON number");
        }

        private boolean take(char c) {
            if (pos >= input.length() || input.charAt(pos) != c) return false;
            pos++;
            return true;
        }
    }
}
