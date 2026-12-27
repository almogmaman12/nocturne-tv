package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Bounded profile-local manifests. All adapters are built into the launcher. */
final class ExtensionRegistry {
    static final int MAX_BYTES = 16_384;
    static final int MAX_PACKAGES = 16;
    static final int ADAPTER_BUILD = 52;
    private static final int MAX_ALIASES = 12;
    private static final Pattern ALIAS_PHRASE = Pattern.compile(
            "[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}\\p{Zs}\\p{Pd}'’׳״]*");
    private static final int MAX_STORE_CHARS = 2 * MAX_BYTES * MAX_PACKAGES + 4_096;
    private static final int MAX_ARCHIVE_CHARS = 2 * MAX_STORE_CHARS;
    private static final int ARCHIVE_SLOTS = 4;
    private static final String STORE_KEY = "registry";
    private static final String[][] THEME_OPTIONS = {
            {"theme", "ice", "mint", "violet", "amber"},
            {"lucentAppearance", "auto", "dark", "light"},
            {"lucentReflection", "normal", "soft"},
            {"glassOpacity", "standard", "clear", "airy"},
            {"lucentCorners", "round", "soft", "crisp"},
            {"lucentType", "system", "compact", "serif"},
            {"lucentShadow", "none", "soft"},
            {"wallpaper", "aurora", "stillwater", "tideline", "obsidian", "porcelain", "dusk", "solid"}
    };
    private static final List<String> BUILT_IN_WALLPAPERS = Arrays.asList(
            "aurora", "stillwater", "tideline", "obsidian", "porcelain", "dusk", "solid");
    private static final List<String> AMBIENT_STYLES = Arrays.asList(
            "landscape", "black", "glass", "playing", "weather", "calendar", "analog", "photos","gallery","dashboard","music");
    private static final List<String> LIGHTING = Arrays.asList("off", "drift", "dawn", "moonlight");
    private static final List<String> SAFE_TILES = Arrays.asList(
            "wifi", "bluetooth", "display", "audio", "network", "installed", "ambient");
    private static final String SNAPSHOT = "previous_registry";
    private static final String UNREADABLE = "unreadable_registry";
    private final Context context;
    private final String scope;
    private final SharedPreferences store;

    ExtensionRegistry(Context context) {
        this.context = context;
        scope = LocalProfiles.suffix(context);
        store = context.getSharedPreferences("horizon_extensions" + scope, Context.MODE_PRIVATE);
    }

    static final class Package {
        final String id, name, nameHe, type, description, descriptionHe;
        final int version, minLauncherBuild;
        final boolean enabled;
        final JSONObject payload;
        private final JSONObject manifest;
        private Package previous;

        PackScreenshot screenshot() throws JSONException {
            return manifest.has("screenshot") ? new PackScreenshot(manifest.getJSONObject("screenshot")) : null;
        }
        String screenshotData() { return manifest.optString("screenshot",""); }

        int previousVersion() { return previous == null ? 0 : previous.version; }

        Package(JSONObject manifest, boolean enabled) throws JSONException {
            this.manifest = manifest;
            id = manifest.getString("id");
            name = manifest.getString("name");
            nameHe = manifest.getString("nameHe");
            type = manifest.getString("type");
            description = manifest.getString("description");
            descriptionHe = manifest.getString("descriptionHe");
            version = manifest.getInt("version");
            minLauncherBuild = manifest.getInt("minLauncherBuild");
            this.enabled = enabled;
            payload = new JSONObject(manifest.getJSONObject("payload").toString());
        }

        String title(boolean hebrew) { return hebrew ? nameHe : name; }
        String description(boolean hebrew) { return hebrew ? descriptionHe : description; }

        List<SearchAlias> searchAliases() throws JSONException {
            if (!"search".equals(type)) return Collections.emptyList();
            JSONArray aliases = manifest.getJSONObject("payload").getJSONArray("aliases");
            List<SearchAlias> result = new ArrayList<>();
            for (int i = 0; i < aliases.length(); i++) result.add(new SearchAlias(this, aliases.getJSONObject(i)));
            return Collections.unmodifiableList(result);
        }

        List<IntegrationOperation> integrationOperations() throws JSONException {
            if (!"integrations".equals(type)) return Collections.emptyList();
            JSONArray operations = manifest.getJSONObject("payload").getJSONArray("operations");
            List<IntegrationOperation> result = new ArrayList<>();
            for (int i = 0; i < operations.length(); i++)
                result.add(IntegrationOperation.parse(operations.get(i)));
            return Collections.unmodifiableList(result);
        }
    }

    enum Destination {
        SPACES("spaces", "Spaces", "מרחבים"),
        ROUTINES("routines", "Routines", "שגרות"),
        GALLERY("gallery", "Space gallery", "גלריית מרחבים"),
        EDITOR("editor", "Home editor", "עורך מסך הבית"),
        SERVER_STATUS("server-status", "Local server status", "מצב שרת מקומי"),
        HOME_ASSISTANT("home-assistant", "Home Assistant", "Home Assistant"),
        RECOVERY("recovery", "Recovery Center", "מרכז שחזור"),
        MUSIC("music", "Music Stage", "במת המוזיקה");

        final String id;
        private final String english, hebrew;

        Destination(String id, String english, String hebrew) {
            this.id = id;
            this.english = english;
            this.hebrew = hebrew;
        }

        String title(boolean rtl) { return rtl ? hebrew : english; }

        static Destination parse(Object value) throws JSONException {
            for (Destination target : values()) if (target.id.equals(value)) return target;
            throw new JSONException("Unknown search destination");
        }
    }

    static final class SearchAlias {
        final Destination destination;
        final String phrase, phraseHe, sourceId;
        final int sourceVersion;
        private final String englishIndex, hebrewIndex;

        private SearchAlias(Package item, JSONObject row) throws JSONException {
            destination = Destination.parse(row.get("destination"));
            phrase = row.getString("phrase");
            phraseHe = row.getString("phraseHe");
            englishIndex = CommandSearch.fold(phrase);
            hebrewIndex = CommandSearch.fold(phraseHe);
            sourceId = item.id;
            sourceVersion = item.version;
        }

        String phrase(boolean hebrew) { return hebrew ? phraseHe : phrase; }

        boolean matches(String query) {
            if (query == null) return false;
            String folded = CommandSearch.fold(query);
            if (folded.isEmpty()) return false;
            String[] words = folded.split(" ");
            return CommandSearch.matches(englishIndex, words) || CommandSearch.matches(hebrewIndex, words);
        }
    }

    enum IntegrationOperation {
        SERVER_STATUS("server-status", "Local server status", "מצב שרת מקומי"),
        HOME_ASSISTANT("home-assistant", "Home Assistant", "Home Assistant"),
        MUSIC("music", "Music Stage", "במת המוזיקה"),
        JELLYFIN_CONNECTION("jellyfin-connection", "Jellyfin connection", "חיבור Jellyfin");

        final String id;
        private final String english, hebrew;

        IntegrationOperation(String id, String english, String hebrew) {
            this.id = id;
            this.english = english;
            this.hebrew = hebrew;
        }

        String title(boolean rtl) { return rtl ? hebrew : english; }

        static IntegrationOperation parse(Object value) throws JSONException {
            for (IntegrationOperation operation : values()) if (operation.id.equals(value)) return operation;
            throw new JSONException("Unknown integration operation");
        }
    }

    static Package parse(String json) throws JSONException {
        if (json == null || json.length() > MAX_BYTES
                || json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new JSONException("Package size");
        Object value = new RegistryJson(json).read();
        if (!(value instanceof JSONObject)) throw new JSONException("Package object");
        return parseManifest((JSONObject) value, false);
    }

    /** The Android JSON parser accepts malformed syntax and silently replaces duplicate fields. */
    static final class RegistryJson {
        private final String input;
        private final boolean isolateInvalidValues;
        private int position;

        RegistryJson(String input) { this(input, false); }

        private RegistryJson(String input, boolean isolateInvalidValues) {
            this.input = input;
            this.isolateInvalidValues = isolateInvalidValues;
        }

        Object read() throws JSONException {
            Object result = value(0);
            if (peek() != -1) throw invalid();
            return result;
        }

        JSONArray readRows() throws JSONException {
            if (!take('[')) throw invalid();
            JSONArray rows = new JSONArray();
            char[] brackets = new char[32];
            if (!take(']')) {
                do {
                    peek();
                    int start = position;
                    findRowEnd(brackets);
                    // A balanced row can be discarded independently even when its syntax is invalid.
                    try { rows.put(new RegistryJson(input.substring(start, position), true).read()); }
                    catch (JSONException malformed) { rows.put(JSONObject.NULL); }
                } while (take(','));
                if (!take(']')) throw invalid();
            }
            if (peek() != -1) throw invalid();
            return rows;
        }

        private void findRowEnd(char[] brackets) throws JSONException {
            int depth = 0;
            boolean quoted = false;
            boolean escaped = false;
            while (position < input.length()) {
                char next = input.charAt(position);
                if (quoted) {
                    if (escaped) escaped = false;
                    else if (next == '\\') escaped = true;
                    else if (next == '"') quoted = false;
                } else if (next == '"') quoted = true;
                else if (depth == 0 && (next == ',' || next == ']')) return;
                else if (next == '[' || next == '{') {
                    if (depth == brackets.length) throw invalid();
                    brackets[depth++] = next == '[' ? ']' : '}';
                } else if (next == ']' || next == '}') {
                    if (depth == 0 || brackets[--depth] != next) throw invalid();
                }
                position++;
            }
            throw invalid();
        }

        private Object value(int depth) throws JSONException {
            if (depth > 8) throw invalid();
            int next = peek();
            if (next == '{') return object(depth);
            if (next == '[') {
                position++;
                JSONArray result = new JSONArray();
                if (take(']')) return result;
                do { result.put(value(depth + 1)); } while (take(','));
                if (!take(']')) throw invalid();
                return result;
            }
            if (next == '"') return string();
            if (literal("true")) return Boolean.TRUE;
            if (literal("false")) return Boolean.FALSE;
            if (literal("null")) return JSONObject.NULL;
            return number();
        }

        private Object object(int depth) throws JSONException {
            position++;
            JSONObject result = new JSONObject();
            if (take('}')) return result;
            boolean duplicate = false;
            do {
                String key = string();
                if (!take(':')) throw invalid();
                duplicate |= result.has(key);
                result.put(key, value(depth + 1));
            } while (take(','));
            if (!take('}')) throw invalid();
            // Keep reading sibling rows, but never accept an ambiguous object.
            return duplicate ? invalidValue() : result;
        }

        private String string() throws JSONException {
            if (!take('"')) throw invalid();
            StringBuilder result = new StringBuilder();
            while (position < input.length()) {
                char next = input.charAt(position++);
                if (next == '"') {
                    if (result.codePoints().anyMatch(c -> Character.getType(c) == Character.SURROGATE))
                        throw invalid();
                    return result.toString();
                }
                if (next < 0x20) throw invalid();
                if (next != '\\') {
                    result.append(next);
                    continue;
                }
                if (position == input.length()) throw invalid();
                char escape = input.charAt(position++);
                if (escape == 'u') {
                    if (position + 4 > input.length()) throw invalid();
                    int code = 0;
                    for (int i = 0; i < 4; i++) {
                        char hex = input.charAt(position++);
                        int digit = "0123456789abcdef".indexOf(Character.toLowerCase(hex));
                        if (hex > 0x7f || digit < 0) throw invalid();
                        code = code * 16 + digit;
                    }
                    result.append((char) code);
                } else {
                    int index = "\"\\/bfnrt".indexOf(escape);
                    if (index < 0) throw invalid();
                    result.append("\"\\/\b\f\n\r\t".charAt(index));
                }
            }
            throw invalid();
        }

        private Object number() throws JSONException {
            int start = position;
            character('-');
            if (!character('0')) digits();
            boolean integer = !character('.');
            if (!integer) digits();
            if (character('e') || character('E')) {
                integer = false;
                if (!character('+')) character('-');
                digits();
            }
            if (integer && position - start <= 11) {
                try { return Integer.valueOf(input.substring(start, position)); }
                catch (NumberFormatException outOfRange) { /* Extension fields require 32-bit integers. */ }
            }
            // There are no decimal or wider numeric fields in extension manifests or wrapper rows.
            return invalidValue();
        }

        private Object invalidValue() throws JSONException {
            if (!isolateInvalidValues) throw invalid();
            return JSONObject.NULL;
        }

        private void digits() throws JSONException {
            int start = position;
            while (position < input.length() && input.charAt(position) >= '0'
                    && input.charAt(position) <= '9') position++;
            if (position == start) throw invalid();
        }

        private boolean literal(String value) {
            if (!input.startsWith(value, position)) return false;
            position += value.length();
            return true;
        }

        private int peek() {
            while (position < input.length() && " \t\r\n".indexOf(input.charAt(position)) >= 0) position++;
            return position == input.length() ? -1 : input.charAt(position);
        }

        private boolean character(char expected) {
            if (position == input.length() || input.charAt(position) != expected) return false;
            position++;
            return true;
        }

        private boolean take(char expected) {
            peek();
            return character(expected);
        }

        private JSONException invalid() { return new JSONException("Invalid extension JSON"); }
    }

    private static Package parseManifest(JSONObject input, boolean enabled) throws JSONException {
        allowed(input, "schema", "id", "name", "nameHe", "description", "descriptionHe",
                "type", "version", "minLauncherBuild", "capability", "payload", "screenshot");
        int minimum = integer(input, "minLauncherBuild");
        if (integer(input, "schema") != 1 || minimum > ADAPTER_BUILD)
            throw new JSONException("Compatibility");
        int version = integer(input, "version");
        if (version < 1 || version > 1_000_000) throw new JSONException("Version");
        String id = label(input, "id", 64);
        if (!id.matches("[a-z][a-z0-9]*(?:\\.[a-z][a-z0-9]*){1,5}")) throw new JSONException("Package ID");
        String type = label(input, "type", 12);
        String capability = label(input, "capability", 32);
        JSONObject payload = input.getJSONObject("payload");
        JSONObject canonical;
        switch (type) {
            case "theme":
                if (!"appearance.apply".equals(capability)) throw new JSONException("Capability");
                canonical = theme(payload,minimum);
                break;
            case "ambient":
                if (!"ambient.apply".equals(capability)) throw new JSONException("Capability");
                canonical = ambient(payload, minimum);
                break;
            case "widgets":
                if (!"widgets.layout".equals(capability)) throw new JSONException("Capability");
                canonical = widgets(payload);
                break;
            case "space":
                if (minimum < 33 || !"space.create".equals(capability)) throw new JSONException("Compatibility or capability");
                canonical = space(payload);
                break;
            case "wallpapers":
                if (minimum < 33 || !"wallpaper.choose".equals(capability)) throw new JSONException("Compatibility or capability");
                canonical = wallpapers(payload);
                break;
            case "controls":
                if (minimum < 33 || !"controls.layout".equals(capability)) throw new JSONException("Compatibility or capability");
                canonical = controls(payload);
                break;
            case "routine":
                if (minimum < 39 || !"routine.create".equals(capability)) throw new JSONException("Compatibility or capability");
                canonical = routine(payload, minimum);
                break;
            case "search":
                if (minimum < 41 || !"search.aliases".equals(capability)) throw new JSONException("Compatibility or capability");
                canonical = search(payload);
                break;
            case "artwork":
                if (minimum<51 || !"artwork.apply".equals(capability)) throw new JSONException("Compatibility or capability");
                canonical=PackDesign.read(payload).json();
                break;
            case "integrations":
                if (minimum < 41 || !"integrations.review".equals(capability)) throw new JSONException("Compatibility or capability");
                canonical = integrations(payload);
                break;
            default: throw new JSONException("Unsupported type");
        }
        JSONObject manifest = new JSONObject()
                .put("schema", 1).put("minLauncherBuild", minimum)
                .put("version", version).put("id", id).put("type", type).put("capability", capability)
                .put("name", label(input, "name", 48)).put("nameHe", label(input, "nameHe", 48))
                .put("description", label(input, "description", 220)).put("descriptionHe", label(input, "descriptionHe", 220))
                .put("payload", canonical);
        if (input.has("screenshot")) {
            if (minimum<51) throw new JSONException("Compatibility");
            manifest.put("screenshot",new PackScreenshot(input.getJSONObject("screenshot")).json());
        }
        return new Package(manifest, enabled);
    }

    private static int integer(JSONObject data, String key) throws JSONException {
        Object value = data.opt(key);
        if (!(value instanceof Integer) || (Integer) value < 1) throw new JSONException("Invalid " + key);
        return (Integer) value;
    }

    private static String label(JSONObject data, String key, int length) throws JSONException {
        Object value = data.opt(key);
        if (!(value instanceof String)) throw new JSONException("Invalid " + key);
        String name = ((String) value).trim();
        if (name.isEmpty() || name.length() > length || name.codePoints().anyMatch(
                c -> Character.isISOControl(c) || Character.getType(c) == Character.FORMAT))
            throw new JSONException("Invalid " + key);
        return name;
    }

    private static void allowed(JSONObject data, String... fields) throws JSONException {
        java.util.Iterator<String> keys = data.keys();
        while (keys.hasNext()) if (!Arrays.asList(fields).contains(keys.next())) throw new JSONException("Unknown field");
    }

    private static JSONObject theme(JSONObject input,int minimum) throws JSONException {
        JSONObject validated = new JSONObject();
        if (minimum>=51) ThemeColors.copy(input,validated);
        if ("custom".equals(validated.optString("accentMode")) && !ThemePalette.validHex(validated.optString("accentHex")))
            throw new JSONException("Missing accent");
        for (String[] entry : THEME_OPTIONS) {
            String key = entry[0];
            if (!input.has(key)) continue;
            String value = label(input, key, 48);
            if (!Arrays.asList(entry).subList(1, entry.length).contains(value)) throw new JSONException("Theme value");
            validated.put(key, value);
        }
        if (validated.length() == 0 || validated.length() != input.length()) throw new JSONException("Theme fields");
        return validated;
    }

    private static JSONObject ambient(JSONObject input, int minimum) throws JSONException {
        allowed(input, "style");
        String style = label(input, "style", 16);
        if (!AMBIENT_STYLES.contains(style) || ("photos".equals(style) && minimum < 38)
                || (minimum<52 && Arrays.asList("gallery","dashboard","music").contains(style)))
            throw new JSONException("Ambient style");
        return new JSONObject().put("style", style);
    }

    private static JSONObject routine(JSONObject input, int minimum) throws JSONException {
        allowed(input, "steps", "conditions");
        JSONArray steps = input.getJSONArray("steps");
        if (steps.length() == 0 || steps.length() > 2) throw new JSONException("Routine step count");
        JSONArray canonical = new JSONArray();
        Set<String> used = new HashSet<>();
        for (int i = 0; i < steps.length(); i++) {
            JSONObject step = steps.getJSONObject(i);
            allowed(step, "action", "value");
            String action = label(step, "action", 16);
            String value = label(step, "value", 16);
            boolean supported;
            if ("wallpaper".equals(action)) supported = BUILT_IN_WALLPAPERS.contains(value) && !"stillwater".equals(value);
            else if ("ambient".equals(action)) supported = AMBIENT_STYLES.contains(value)
                    && (minimum>=52 || !Arrays.asList("gallery","dashboard","music").contains(value));
            else throw new JSONException("Unsupported routine action");
            if (!used.add(action) || !supported) throw new JSONException("Invalid routine target");
            canonical.put(new JSONObject().put("action", action).put("value", value));
        }
        JSONObject result = new JSONObject().put("steps", canonical);
        if (input.has("conditions")) {
            if (minimum < 41) throw new JSONException("Compatibility");
            JSONObject conditions = input.getJSONObject("conditions");
            allowed(conditions, "network", "playback");
            if (conditions.length() == 0) throw new JSONException("Routine conditions");
            JSONObject validated = new JSONObject();
            if (conditions.has("network")) {
                Object value = conditions.get("network");
                if (!"available".equals(value) && !"unavailable".equals(value)) throw new JSONException("Network condition");
                validated.put("network", value);
            }
            if (conditions.has("playback")) {
                Object value = conditions.get("playback");
                if (!"playing".equals(value) && !"idle".equals(value)) throw new JSONException("Playback condition");
                validated.put("playback", value);
            }
            result.put("conditions", validated);
        }
        return result;
    }

    static RoutineEngine.Rule routineTemplate(Package item, boolean hebrew) throws JSONException {
        if (!"routine".equals(item.type) || !item.enabled) throw new JSONException("Inactive routine template");
        JSONObject payload = item.manifest.getJSONObject("payload");
        JSONArray selected = payload.getJSONArray("steps");
        List<RoutineEngine.Step> steps = new ArrayList<>();
        for (int i = 0; i < selected.length(); i++) {
            JSONObject step = selected.getJSONObject(i);
            RoutineEngine.Action action = "wallpaper".equals(step.getString("action"))
                    ? RoutineEngine.Action.WALLPAPER : RoutineEngine.Action.AMBIENT;
            steps.add(new RoutineEngine.Step(action, step.getString("value")));
        }
        RoutineEngine.Rule draft = new RoutineEngine.Rule();
        String title = item.title(hebrew);
        int end = Math.min(42, title.length());
        if (end < title.length() && Character.isHighSurrogate(title.charAt(end - 1))) end--;
        draft.name = title.substring(0, end).trim();
        draft.enabled = false;
        draft.manual = true;
        JSONObject conditions = payload.optJSONObject("conditions");
        if (conditions != null) {
            if (conditions.has("network")) draft.network = "available".equals(conditions.getString("network")) ? 1 : 2;
            if (conditions.has("playback")) draft.playback = "playing".equals(conditions.getString("playback")) ? 1 : 2;
        }
        draft.setSteps(steps);
        return draft;
    }

    private static JSONObject search(JSONObject input) throws JSONException {
        allowed(input, "aliases");
        JSONArray aliases = input.getJSONArray("aliases");
        if (aliases.length() == 0 || aliases.length() > MAX_ALIASES) throw new JSONException("Search alias count");
        JSONArray validated = new JSONArray();
        Set<String> used = new HashSet<>();
        for (int i = 0; i < aliases.length(); i++) {
            JSONObject row = aliases.getJSONObject(i);
            allowed(row, "phrase", "phraseHe", "destination");
            String phrase = aliasPhrase(row, "phrase");
            String phraseHe = aliasPhrase(row, "phraseHe");
            String english = CommandSearch.fold(phrase);
            String hebrew = CommandSearch.fold(phraseHe);
            if (!used.add(english) || (!english.equals(hebrew) && !used.add(hebrew)))
                throw new JSONException("Duplicate search phrase");
            Destination target = Destination.parse(row.get("destination"));
            validated.put(new JSONObject().put("phrase", phrase).put("phraseHe", phraseHe).put("destination", target.id));
        }
        return new JSONObject().put("aliases", validated);
    }

    private static String aliasPhrase(JSONObject input, String key) throws JSONException {
        String phrase = label(input, key, 48);
        if (!phrase.equals(input.get(key)) || !ALIAS_PHRASE.matcher(phrase).matches())
            throw new JSONException("Invalid search phrase");
        return phrase;
    }

    private static JSONObject integrations(JSONObject input) throws JSONException {
        allowed(input, "operations");
        JSONArray operations = input.getJSONArray("operations");
        if (operations.length() == 0 || operations.length() > IntegrationOperation.values().length)
            throw new JSONException("Integration operation count");
        JSONArray validated = new JSONArray();
        Set<IntegrationOperation> used = java.util.EnumSet.noneOf(IntegrationOperation.class);
        for (int i = 0; i < operations.length(); i++) {
            IntegrationOperation operation = IntegrationOperation.parse(operations.get(i));
            if (!used.add(operation)) throw new JSONException("Duplicate integration operation");
            validated.put(operation.id);
        }
        return new JSONObject().put("operations", validated);
    }

    static List<IntegrationOperation> integrationShortcuts(Package item) throws JSONException {
        if (!"integrations".equals(item.type) || !item.enabled) throw new JSONException("Inactive integration shortcuts");
        return item.integrationOperations();
    }

    private static JSONObject space(JSONObject input) throws JSONException {
        allowed(input, "preset");
        String key = label(input, "preset", 16);
        try {
            return new JSONObject().put("preset", SpacePreset.valueOf(key).name());
        } catch (IllegalArgumentException invalid) {
            throw new JSONException("Space template");
        }
    }

    private static List<String> choices(JSONArray input, List<String> whitelist) throws JSONException {
        if (input.length() > whitelist.size()) throw new JSONException("Too many choices");
        List<String> result = new ArrayList<>();
        for (int i = 0; i < input.length(); i++) {
            Object option = input.get(i);
            if (!(option instanceof String) || !whitelist.contains(option) || result.contains(option))
                throw new JSONException("Invalid or repeated choice");
            result.add((String) option);
        }
        return result;
    }

    private static JSONObject wallpapers(JSONObject input) throws JSONException {
        allowed(input, "wallpapers", "light");
        List<String> images = choices(input.getJSONArray("wallpapers"), BUILT_IN_WALLPAPERS);
        String light = input.has("light") ? label(input, "light", 16) : "off";
        if (images.isEmpty() || !LIGHTING.contains(light)) throw new JSONException("Wallpaper collection");
        return new JSONObject().put("wallpapers", new JSONArray(images)).put("light", light);
    }

    private static JSONObject controls(JSONObject input) throws JSONException {
        allowed(input, "tiles", "wide");
        List<String> tiles = choices(input.getJSONArray("tiles"), SAFE_TILES);
        if (tiles.isEmpty()) throw new JSONException("Control tiles");
        List<String> wide = input.has("wide") ? choices(input.getJSONArray("wide"), tiles) : Collections.emptyList();
        return new JSONObject().put("tiles", new JSONArray(tiles)).put("wide", new JSONArray(wide));
    }

    private static JSONObject widgets(JSONObject input) throws JSONException {
        allowed(input, "modules", "cells");
        JSONArray modules = input.getJSONArray("modules");
        JSONObject cells = input.getJSONObject("cells");
        if (modules.length() == 0 || modules.length() > 12 || modules.length() != cells.length())
            throw new JSONException("Widget count");
        Map<String, HomeGrid.Cell> accepted = new LinkedHashMap<>();
        for (int i = 0; i < modules.length(); i++) {
            Object key = modules.get(i);
            if (!(key instanceof String) || !HomeLayouts.MODULES.contains(key)
                    || "shortcut".equals(key) || accepted.containsKey(key)) throw new JSONException("Unknown widget");
            String widget = (String) key;
            HomeGrid.Cell cell = HomeGrid.Cell.parse(label(cells, widget, 16));
            if (!HomeGrid.fits(accepted, widget, cell)) throw new JSONException("Widget placement");
            accepted.put(widget, cell);
        }
        JSONObject result = new JSONObject();
        for (Map.Entry<String, HomeGrid.Cell> cell : accepted.entrySet())
            result.put(cell.getKey(), cell.getValue().encode());
        return new JSONObject().put("modules", new JSONArray(new ArrayList<>(accepted.keySet()))).put("cells", result);
    }

    private boolean inScope() { return scope.equals(LocalProfiles.suffix(context)); }

    private String read(String key, String fallback) throws JSONException {
        try { return store.getString(key, fallback); }
        catch (ClassCastException wrongType) { throw new JSONException("Registry storage"); }
    }

    private LinkedHashMap<String, Package> load() throws JSONException {
        if (!inScope()) throw new JSONException("Profile changed");
        return decode(read(STORE_KEY, "[]"));
    }

    private static LinkedHashMap<String, Package> decode(String raw) throws JSONException {
        if (raw.length() > MAX_STORE_CHARS) throw new JSONException("Registry size");
        RegistryScan scan = scan(raw);
        if (scan.damaged()) throw new JSONException("Invalid registry entry");
        return scan.packages;
    }

    private static final class RegistryScan {
        final LinkedHashMap<String, Package> packages = new LinkedHashMap<>();
        boolean invalidRegistry;
        boolean readableRows;
        int invalidRows;
        int invalidRollbacks;

        boolean damaged() { return invalidRegistry || invalidRows > 0 || invalidRollbacks > 0; }
    }

    private static RegistryScan scan(Object raw) {
        RegistryScan result = new RegistryScan();
        if (!(raw instanceof String) || ((String) raw).length() > MAX_ARCHIVE_CHARS) {
            result.invalidRegistry = true;
            return result;
        }
        String json = (String) raw;
        result.invalidRegistry = json.length() > MAX_STORE_CHARS;
        JSONArray rows;
        try { rows = new RegistryJson(json).readRows(); }
        catch (JSONException malformed) {
            result.invalidRegistry = true;
            return result;
        }
        result.readableRows = true;
        Set<String> seen = new HashSet<>();
        LinkedHashMap<String, Package> candidates = new LinkedHashMap<>();
        for (int i = 0; i < rows.length(); i++) {
            try {
                JSONObject row = rows.getJSONObject(i);
                allowed(row, "manifest", "enabled", "previous");
                Object enabled = row.get("enabled");
                if (!(enabled instanceof Boolean)) throw new JSONException("Invalid enabled state");
                Package item = parseManifest(row.getJSONObject("manifest"), (Boolean) enabled);
                if (!seen.add(item.id)) {
                    result.invalidRows++;
                    if (candidates.remove(item.id) != null) result.invalidRows++;
                    continue;
                }
                if (row.has("previous")) {
                    try { item.previous = parsePrevious(row.getJSONObject("previous"), item); }
                    catch (JSONException invalid) { result.invalidRollbacks++; }
                }
                candidates.put(item.id, item);
            } catch (JSONException invalid) {
                result.invalidRows++;
            }
        }
        for (Package item : candidates.values()) {
            if (result.packages.size() < MAX_PACKAGES) result.packages.put(item.id, item);
            else result.invalidRows++;
        }
        return result;
    }

    private static Package parsePrevious(JSONObject manifest, Package item) throws JSONException {
        Package previous = parseManifest(manifest, false);
        if (!previous.id.equals(item.id) || !previous.type.equals(item.type) || previous.version >= item.version)
            throw new JSONException("Invalid previous package");
        return previous;
    }

    List<Package> list() throws JSONException {
        return Collections.unmodifiableList(new ArrayList<>(load().values()));
    }

    List<SearchAlias> searchAliases() throws JSONException {
        List<SearchAlias> result = new ArrayList<>();
        for (Package item : load().values()) if (item.enabled) result.addAll(item.searchAliases());
        return Collections.unmodifiableList(result);
    }

    boolean isEnabled(String id, int version) {
        try {
            Package item = load().get(id);
            return item != null && item.enabled && item.version == version;
        } catch (JSONException invalid) {
            return false;
        }
    }

    private static String encode(Map<String, Package> packages, boolean preserveEnabled) throws JSONException {
        JSONArray encoded = new JSONArray();
        for (Package item : packages.values()) {
            JSONObject row = new JSONObject().put("enabled", preserveEnabled && item.enabled)
                    .put("manifest", item.manifest);
            if (item.previous != null) row.put("previous", item.previous.manifest);
            encoded.put(row);
        }
        String value = encoded.toString();
        if (value.length() > MAX_STORE_CHARS) throw new JSONException("Registry size");
        return value;
    }

    private void save(Map<String, Package> packages) throws JSONException {
        if (!inScope()) throw new JSONException("Profile changed");
        SharedPreferences.Editor editor = store.edit().putString(STORE_KEY, encode(packages, true));
        if (store.contains(STORE_KEY)) editor.putString(SNAPSHOT, read(STORE_KEY, "[]"));
        if (!editor.commit()) throw new JSONException("Registry write");
    }

    boolean install(Package item) throws JSONException {
        synchronized (store) {
            LinkedHashMap<String, Package> packages = load();
            Package existing = packages.get(item.id);
            if (existing != null && (existing.version >= item.version || !existing.type.equals(item.type))) return false;
            if (existing == null && packages.size() >= MAX_PACKAGES) return false;
            Package installed = new Package(item.manifest, existing != null && existing.enabled);
            installed.previous = existing;
            packages.put(item.id, installed);
            save(packages);
            return true;
        }
    }

    boolean enable(String id, boolean enabled) throws JSONException {
        synchronized (store) {
            LinkedHashMap<String, Package> packages = load();
            Package current = packages.get(id);
            if (current == null) return false;
            if (current.enabled == enabled) return true;
            Package updated = new Package(current.manifest, enabled);
            updated.previous = current.previous;
            packages.put(id, updated);
            save(packages);
            return true;
        }
    }

    boolean remove(String id) throws JSONException {
        synchronized (store) {
            LinkedHashMap<String, Package> packages = load();
            if (packages.remove(id) == null) return false;
            save(packages);
            return true;
        }
    }

    boolean rollback(String id, int expectedVersion) throws JSONException {
        synchronized (store) {
            LinkedHashMap<String, Package> packages = load();
            Package current = packages.get(id);
            if (current == null || current.version != expectedVersion || current.previous == null) return false;
            packages.put(id, new Package(current.previous.manifest, current.enabled));
            save(packages);
            return true;
        }
    }

    int recoveryCount() {
        synchronized (store) {
            if (!inScope()) return -1;
            try {
                String snapshot = read(SNAPSHOT, "");
                return snapshot.isEmpty() ? -1 : decode(snapshot).size();
            } catch (JSONException invalid) { return -1; }
        }
    }

    static final class Diagnostics {
        final boolean damaged, repairAvailable, archiveLimitReached, originalTooLarge, usesSnapshot;
        final int retainedCount, invalidRows, invalidRollbacks, snapshotCount;
        private final ExtensionRegistry registry;
        private final String replacement;
        private final ArchiveEntry archive;

        private Diagnostics(ExtensionRegistry registry, RegistryScan scan, String replacement, int snapshotCount,
                            boolean usesSnapshot, ArchiveEntry archive, boolean archiveLimitReached,
                            boolean originalTooLarge, int retainedCount) {
            damaged = scan.damaged();
            invalidRows = scan.invalidRows;
            invalidRollbacks = scan.invalidRollbacks;
            this.registry = registry;
            this.replacement = replacement;
            this.snapshotCount = snapshotCount;
            this.usesSnapshot = usesSnapshot;
            this.archive = archive;
            this.archiveLimitReached = archiveLimitReached;
            this.originalTooLarge = originalTooLarge;
            this.retainedCount = retainedCount;
            repairAvailable = damaged && archive != null && replacement != null;
        }
    }

    Diagnostics diagnostics() {
        synchronized (store) {
            if (!inScope()) return new Diagnostics(this, new RegistryScan(), null, -1,
                    false, null, false, false, 0);

            Map<String, ?> values = store.getAll();
            Object original = values.containsKey(STORE_KEY) ? values.get(STORE_KEY) : "[]";
            RegistryScan scan = scan(original);
            LinkedHashMap<String, Package> snapshot = null;
            Object previous = values.get(SNAPSHOT);
            if (previous instanceof String) {
                try { snapshot = decode((String) previous); }
                catch (JSONException invalid) { /* The current registry can still be repaired independently. */ }
            }
            int snapshotCount = snapshot == null ? -1 : snapshot.size();
            if (!scan.damaged()) return new Diagnostics(this, scan, null, snapshotCount,
                    false, null, false, false, scan.packages.size());

            boolean usesSnapshot = scan.packages.isEmpty() && snapshot != null && !snapshot.isEmpty()
                    && (!scan.readableRows || scan.invalidRows > 0);
            Map<String, Package> retained = usesSnapshot ? snapshot : scan.packages;
            ArchiveEntry saved = ArchiveEntry.from(original);
            ArchiveEntry archive = saved == null ? null : saved.findSlot(values);
            String replacement = null;
            try { replacement = encode(retained, !usesSnapshot); }
            catch (JSONException invalid) { /* Leave the registry untouched if the result cannot fit. */ }
            return new Diagnostics(this, scan, replacement, snapshotCount, usesSnapshot, archive,
                    saved != null && archive == null, saved == null, retained.size());
        }
    }

    boolean recover() throws JSONException {
        Diagnostics reviewed = diagnostics();
        return reviewed.snapshotCount >= 0 && repair(reviewed);
    }

    boolean repair(Diagnostics reviewed) throws JSONException {
        synchronized (store) {
            if (!inScope() || reviewed == null || reviewed.registry != this || !reviewed.repairAvailable) return false;
            Diagnostics current = diagnostics();
            if (!current.repairAvailable || !current.archive.matches(reviewed.archive)
                    || !current.replacement.equals(reviewed.replacement)
                    || current.usesSnapshot != reviewed.usesSnapshot || !inScope()) return false;
            // Commit the original and its replacement together. Never rotate the recovery copy here.
            SharedPreferences.Editor editor = store.edit()
                    .putString(current.archive.key, current.archive.value)
                    .putString(STORE_KEY, current.replacement);
            if (current.archive.type != null)
                editor.putString(current.archive.key + "_type", current.archive.type);
            return editor.commit();
        }
    }

    private static final class ArchiveEntry {
        final String key, value, type;

        private ArchiveEntry(String key, String value, String type) {
            this.key = key;
            this.value = value;
            this.type = type;
        }

        static ArchiveEntry from(Object original) {
            if (original instanceof String) {
                String raw = (String) original;
                return raw.length() <= MAX_ARCHIVE_CHARS ? new ArchiveEntry(null, raw, null) : null;
            }
            if (original instanceof Float) return new ArchiveEntry(null,
                    Integer.toHexString(Float.floatToRawIntBits((Float) original)), "float-bits");
            if (original instanceof Integer || original instanceof Long || original instanceof Boolean)
                return new ArchiveEntry(null, original.toString(), original.getClass().getSimpleName());
            if (!(original instanceof Set) || ((Set<?>) original).size() > MAX_ARCHIVE_CHARS / 8) return null;
            Set<?> entries = (Set<?>) original;
            List<String> sorted = new ArrayList<>();
            long bound = 2;
            for (Object entry : entries) {
                if (!(entry instanceof String)) return null;
                String string = (String) entry;
                bound += 6L * string.length() + 3;
                if (bound > MAX_ARCHIVE_CHARS) return null;
                sorted.add(string);
            }
            Collections.sort(sorted);
            return new ArchiveEntry(null, new JSONArray(sorted).toString(), "StringSet");
        }

        boolean matches(ArchiveEntry other) {
            return value.equals(other.value) && java.util.Objects.equals(type, other.type);
        }

        ArchiveEntry findSlot(Map<String, ?> values) {
            String available = null;
            for (int i = 0; i < ARCHIVE_SLOTS; i++) {
                String slot = i == 0 ? UNREADABLE : UNREADABLE + "_" + (i + 1);
                String typeKey = slot + "_type";
                Object storedType = values.get(typeKey);
                if (value.equals(values.get(slot)) && (type == null ? !values.containsKey(typeKey)
                        : type.equals(storedType))) return new ArchiveEntry(slot, value, type);
                if (available == null && !values.containsKey(slot) && !values.containsKey(typeKey))
                    available = slot;
            }
            return available == null ? null : new ArchiveEntry(available, value, type);
        }
    }
}
