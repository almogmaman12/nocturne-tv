package com.almog.nocturnetv;

import android.content.pm.ApplicationInfo;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** A short-lived transaction over a copy of the UI profile. No network access or package mutations. */
final class AppFolders {
    static final String DETAILS = "lucentFolderDetails";
    static final String OVERRIDES = "lucentFolderOverrides";
    static final String KNOWN = "lucentFolderKnown";
    static final String UNDO = "lucentFolderUndo";
    static final String AUTO_UNDO = "lucentFolderAutoUndo";
    static final String CUSTOM = "custom:";
    static final int MAX_FOLDERS = 20;

    enum Kind {
        STREAMING("Streaming", "סטרימינג", "com.netflix.ninja", "com.netflix.mediaclient",
                "com.disney.disneyplus", "com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient",
                "com.hbo.hbonow", "com.wbd.stream", "com.apple.atve.androidtv.appletv",
                "com.hulu.livingroomplus", "com.crunchyroll.crunchyroid", "com.paramount.plus"),
        LIVE("Live TV", "טלוויזיה חיה", "il.co.partnertv.atv", "com.google.android.tv",
                "com.google.android.apps.youtube.tvunplugged", "ar.tvplayer.tv", "com.silicondust.view",
                "tv.pluto.android", "com.sling"),
        MUSIC("Music", "מוזיקה", "com.spotify.tv.android", "com.spotify.music", "com.google.android.youtube.tvmusic",
                "com.google.android.apps.youtube.music", "com.deezer.tv", "com.aspiro.tidal", "tunein.player"),
        GAMES("Games", "משחקים"),
        GAME_STREAMING("Game streaming", "הזרמת משחקים", "com.limelight", "com.valvesoftware.steamlink",
                "com.nvidia.geforcenow", "com.grill.stream", "com.grill.psplay", "com.microsoft.xcloud"),
        ENTERTAINMENT("Entertainment", "בידור", "com.google.android.youtube.tv", "com.google.android.youtube",
                "com.amazon.twitch.tv", "tv.twitch.android.app", "com.liskovsoft.smarttubetv.beta",
                "com.liskovsoft.smarttubetv"),
        PLAYERS("Media players", "נגני מדיה", "org.jellyfin.androidtv", "com.plexapp.android",
                "org.videolan.vlc", "org.xbmc.kodi", "tv.emby.embyatv", "com.mxtech.videoplayer.ad",
                "org.courville.nova", "com.stremio.one"),
        UTILITIES("Utilities", "כלי עזר", "flar2.homebutton", "com.spocky.projengmenu",
                "com.neilturner.aerialviews", "com.lonelycatgames.xplore", "org.blokada.alarm",
                "jp.snowlife01.android.appkiller2", "com.google.android.tvlauncher"),
        NETWORK("Network tools", "כלי רשת", "com.rma.speedtesttv", "org.zwanoo.android.speedtest",
                "com.tailscale.ipn", "com.wireguard.android", "net.openvpn.openvpn", "com.nordvpn.android",
                "com.expressvpn.vpn", "com.protonvpn.android"),
        DOWNLOADS("Downloads", "הורדות", "com.esaba.downloader", "com.yablio.sendfilestotv"),
        PRODUCTIVITY("Productivity", "פרודוקטיביות", "com.google.android.calendar", "com.google.android.apps.docs",
                "com.android.chrome", "org.mozilla.firefox", "com.google.android.apps.meetings"),
        SYSTEM("System apps", "יישומי מערכת", "com.android.vending", "com.android.tv.settings", "com.android.settings"),
        OTHER("Other", "אחר");

        final String english, hebrew;
        final List<String> packages;
        Kind(String english, String hebrew, String... ids) {
            this.english = english;
            this.hebrew = hebrew;
            packages = Arrays.asList(ids);
        }
        String label(boolean he) { return he ? hebrew : english; }
    }

    static final class Entry {
        final String id;
        final int category;
        final boolean system;
        Entry(String id, int category, boolean system) {
            this.id = id;
            this.category = category;
            this.system = system;
        }
    }

    /** Keep package rules specific. Short substrings such as "plex" also match unrelated apps. */
    static Kind classify(Entry app) {
        String id = app.id.toLowerCase(Locale.ROOT);
        for (Kind kind : Kind.values()) if (kind.packages.contains(id)) return kind;
        for (String part : id.split("\\.")) {
            switch (part) {
                case "netflix": case "primevideo": case "disneyplus": case "hbo": return Kind.STREAMING;
                case "iptv": case "tivimate": case "partnertv": return Kind.LIVE;
                case "spotify": case "deezer": case "music": return Kind.MUSIC;
                case "moonlight": case "steamlink": case "psplay": return Kind.GAME_STREAMING;
                case "jellyfin": case "plex": case "videolan": case "kodi": return Kind.PLAYERS;
                case "speedtest": case "tailscale": case "wireguard": case "vpn": return Kind.NETWORK;
                case "downloader": return Kind.DOWNLOADS;
                case "filemanager": case "calculator": return Kind.UTILITIES;
            }
        }
        switch (app.category) {
            case ApplicationInfo.CATEGORY_GAME: return Kind.GAMES;
            case ApplicationInfo.CATEGORY_AUDIO: return Kind.MUSIC;
            case ApplicationInfo.CATEGORY_VIDEO: case ApplicationInfo.CATEGORY_IMAGE: return Kind.ENTERTAINMENT;
            case ApplicationInfo.CATEGORY_PRODUCTIVITY: return Kind.PRODUCTIVITY;
            default: return app.system ? Kind.SYSTEM : Kind.OTHER;
        }
    }

    static String label(String key, boolean he) {
        if (key.startsWith(CUSTOM)) return key.substring(CUSTOM.length());
        for (Kind kind : Kind.values()) if (kind.name().equals(key)) return kind.label(he);
        return Kind.OTHER.label(he);
    }

    static final class Plan {
        final Map<String,List<String>> before = new LinkedHashMap<>();
        final Map<String,List<String>> after = new LinkedHashMap<>();
        final Map<String,String> types = new LinkedHashMap<>();
        int skipped;
        boolean matches(Plan other) {
            return before.equals(other.before) && after.equals(other.after) && types.equals(other.types);
        }
    }

    private final JSONObject root;
    private final JSONObject folders;
    private final JSONObject details;
    private final JSONObject overrides;

    AppFolders(String source) throws JSONException {
        root = new JSONObject(source);
        folders = object(root, "categories");
        details = object(root, DETAILS);
        overrides = object(root, OVERRIDES);
    }

    private static JSONObject object(JSONObject parent, String key) {
        JSONObject item = parent.optJSONObject(key);
        return item == null ? new JSONObject() : item;
    }

    private static List<String> list(JSONArray values) {
        Set<String> unique = new LinkedHashSet<>();
        if (values != null) for (int i = 0; i < values.length(); i++) {
            String id = values.optString(i);
            if (!id.isEmpty()) unique.add(id);
        }
        return new ArrayList<>(unique);
    }

    private static List<String> keys(JSONObject value) {
        List<String> names = new ArrayList<>();
        for (Iterator<String> i = value.keys(); i.hasNext();) names.add(i.next());
        return names;
    }

    private static boolean validName(String value) {
        return value != null && !value.isEmpty() && value.length() <= 36 && value.equals(value.trim())
                && !value.matches("(?s).*\\p{Cntrl}.*");
    }

    private static boolean validType(String key) {
        if (key.startsWith(CUSTOM)) return validName(key.substring(CUSTOM.length()));
        for (Kind kind : Kind.values()) if (kind.name().equals(key)) return true;
        return false;
    }

    String override(String id) { return overrides.optString(id); }
    Set<String> customTypes() {
        Set<String> types = new LinkedHashSet<>();
        for (String id : keys(overrides)) if (override(id).startsWith(CUSTOM)) types.add(override(id));
        for (String name : keys(folders)) if (owner(name).startsWith(CUSTOM)) types.add(owner(name));
        return types;
    }
    void setOverride(String id, String type) throws JSONException {
        if (type.isEmpty()) overrides.remove(id);
        else if (validType(type)) overrides.put(id, type);
        else throw new JSONException("Invalid classification");
        List<String> excluded = list(root.optJSONArray("lucentFolderExclusions"));
        if (excluded.remove(id)) root.put("lucentFolderExclusions", new JSONArray(excluded));
    }

    private String owner(String name) { return object(details, name).optString("owner"); }
    List<String> members(String name) { return list(folders.optJSONArray(name)); }

    private String uniqueName(String base, Set<String> used) {
        String name = base;
        for (int n = 2; used.contains(name.toLowerCase(Locale.ROOT)); n++) {
            String suffix = " · " + n;
            int end = Math.min(36 - suffix.length(), base.length());
            if (Character.isHighSurrogate(base.charAt(end - 1))) end--;
            name = base.substring(0, end) + suffix;
        }
        return name;
    }

    /** A null added set means a user-requested bulk preview. Only owned groups may ever change. */
    Plan plan(List<Entry> apps, boolean he, Set<String> added) {
        Plan plan = new Plan();
        Set<String> protectedApps = new HashSet<>(list(root.optJSONArray("lucentFolderExclusions")));
        protectedApps.addAll(list(root.optJSONArray("hidden")));
        Set<String> used = new HashSet<>();
        Map<String,String> byType = new HashMap<>();
        Map<String,List<String>> managed = new LinkedHashMap<>();
        FolderTree tree = tree();
        for (String name : keys(folders)) {
            used.add(name.toLowerCase(Locale.ROOT));
            String type = owner(name);
            if (!validType(type) || byType.containsKey(type) || !tree.parentOf(name).isEmpty()
                    || !tree.children(name).isEmpty()) {
                protectedApps.addAll(members(name));
                continue;
            }
            byType.put(type, name);
            managed.put(name, members(name));
        }
        Map<String,List<String>> candidates = new LinkedHashMap<>();
        Set<String> force = new HashSet<>();
        for (Entry app : apps) {
            if (protectedApps.contains(app.id) || (added != null && !added.contains(app.id))) continue;
            String type = override(app.id);
            if (!validType(type)) {
                Kind kind = classify(app);
                if (added != null && kind == Kind.OTHER) continue;
                type = kind.name();
            } else force.add(type);
            candidates.computeIfAbsent(type, key -> new ArrayList<>()).add(app.id);
        }
        for (Map.Entry<String,List<String>> group : candidates.entrySet()) {
            String type = group.getKey();
            List<String> ids = group.getValue();
            String target = byType.get(type);
            if (target == null) {
                if (added == null && ids.size() < 2 && !force.contains(type)) continue;
                if (used.size() >= MAX_FOLDERS) { plan.skipped += ids.size(); continue; }
                target = uniqueName(label(type, he), used);
                used.add(target.toLowerCase(Locale.ROOT));
                managed.put(target, new ArrayList<>());
            }
            List<String> dest = managed.get(target);
            for (String id : ids) {
                if (!dest.contains(id)) {
                    if (dest.size() >= 512) { plan.skipped++; continue; }
                    dest.add(id);
                }
                for (List<String> other : managed.values()) if (other != dest) other.remove(id);
            }
            plan.types.put(target, type);
        }
        for (Map.Entry<String,List<String>> item : managed.entrySet()) {
            String name = item.getKey();
            List<String> initial = members(name);
            if (initial.equals(item.getValue())) continue;
            if (folders.has(name)) plan.before.put(name, initial);
            if (!plan.types.containsKey(name)) plan.types.put(name, owner(name));
            plan.after.put(name, item.getValue());
        }
        plan.types.keySet().retainAll(plan.after.keySet());
        return plan;
    }

    void apply(Plan plan, boolean auto) throws JSONException {
        if (plan.after.isEmpty()) return;
        JSONObject history = new JSONObject();
        for (String name : plan.after.keySet()) {
            String type = plan.types.get(name);
            if (folders.has(name) && (!owner(name).equals(type) || !members(name).equals(plan.before.get(name)))) {
                throw new JSONException("Stale folder preview");
            }
            JSONArray after = new JSONArray(plan.after.get(name));
            JSONObject change = new JSONObject().put("after", after).put("type", type);
            if (plan.before.containsKey(name)) change.put("before", new JSONArray(plan.before.get(name)));
            history.put(name, change);
            details.put(name, object(details, name).put("owner", type));
            folders.put(name, after);
        }
        root.put(auto ? AUTO_UNDO : UNDO, history);
    }

    /** Atomic undo. A subsequent manual edit protects the folder, including its app ordering. */
    List<String> undo(boolean auto) throws JSONException {
        String key = auto ? AUTO_UNDO : UNDO;
        JSONObject history = object(root, key);
        if (history.length() == 0) throw new JSONException("Empty history");
        for (String name : keys(history)) {
            JSONObject change = history.getJSONObject(name);
            if (!folders.has(name) || owner(name).isEmpty() || !owner(name).equals(change.getString("type"))
                    || !members(name).equals(list(change.getJSONArray("after")))) {
                throw new JSONException("Folder changed");
            }
        }
        List<String> removed = new ArrayList<>();
        root.remove(key);
        for (String name : keys(history)) {
            JSONObject change = history.getJSONObject(name);
            if (change.has("before")) folders.put(name, change.getJSONArray("before"));
            else { remove(name); removed.add(name); }
        }
        return removed;
    }

    Set<String> trackInstalls(List<String> ids) throws JSONException {
        Set<String> added = new LinkedHashSet<>(ids);
        if (!root.has(KNOWN)) added.clear();
        else added.removeAll(list(root.optJSONArray(KNOWN)));
        root.put(KNOWN, new JSONArray(ids));
        return added;
    }

    /** Persisted dock links are manual decisions even when an older version saved them as automatic. */
    boolean protectDocks(HomeLayouts layouts) throws JSONException {
        boolean changed=false;
        for (String label:layouts.names()) {
            HomeLayouts.Layout layout=layouts.snapshot(label);
            if (layout==null || !layout.customDock) continue;
            for (String token:layout.apps) {
                if (!token.startsWith("folder:")) continue;
                String name=token.substring(7);
                if (folders.has(name) && !owner(name).isEmpty()) {
                    makeManual(name);
                    changed=true;
                }
            }
        }
        return changed;
    }

    boolean hasUndo(boolean automatic) {
        return object(root,automatic?AUTO_UNDO:UNDO).length()>0;
    }

    private void makeManual(String name) throws JSONException {
        if (!folders.has(name)) throw new JSONException("Missing folder");
        object(details, name).remove("owner");
        for (String key : Arrays.asList(UNDO, AUTO_UNDO)) {
            JSONObject history = object(root, key);
            history.remove(name);
            if (history.length() == 0) root.remove(key);
        }
    }

    void setMembers(String name, List<String> ids) throws JSONException {
        if (!folders.has(name)) throw new JSONException("Missing folder");
        if (members(name).equals(ids)) return;
        makeManual(name);
        folders.put(name, new JSONArray(new LinkedHashSet<>(ids)));
    }

    void style(String name, String field, String value) throws JSONException {
        if (!folders.has(name)) throw new JSONException("Missing folder");
        if (!validStyle(field, value)) throw new JSONException("Invalid folder style");
        JSONObject style = object(details, name);
        if ("manual".equals(value) && "smart".equals(field)) value = "";
        if (value.equals(style.opt(field)) || (value.isEmpty() && !style.has(field))) return;
        makeManual(name);
        if (value.isEmpty()) style.remove(field);
        else style.put(field, value);
        if (style.length() == 0) details.remove(name);
        else details.put(name, style);
    }

    private static boolean validStyle(String field, String value) {
        if (field == null || value == null) return false;
        switch (field) {
            case "smart": return FolderRules.validRule(value);
            case "pinned": return FolderRules.validPinned(value);
            case "icon": return FolderRules.validIcon(value);
            case "appearance": return FolderRules.validAppearance(value);
            case "color": return value.isEmpty() || value.matches("[0-4]");
            case "art": return value.isEmpty() || value.matches("[a-f0-9]{32}");
            default: return false;
        }
    }

    private FolderTree tree() { return new FolderTree(keys(folders), details); }

    List<String> rootFolders() { return tree().roots(); }
    List<String> children(String name) { return tree().children(name); }
    String parentOf(String name) { return tree().parentOf(name); }
    boolean canNest(String child, String parent) {
        return parent != null && (parent.isEmpty() || details.has(child) || details.length() < MAX_FOLDERS)
                && tree().canNest(child,parent);
    }

    void moveInto(String child, String parent) throws JSONException {
        if (!canNest(child,parent)) throw new JSONException("Invalid parent folder");
        JSONObject childDetails = object(details,child);
        if (parent.isEmpty() && !childDetails.has(FolderTree.PARENT)) return;
        if (parent.equals(childDetails.opt(FolderTree.PARENT))) return;
        makeManual(child);
        if (parent.isEmpty()) childDetails.remove(FolderTree.PARENT);
        else {
            makeManual(parent);
            childDetails.put(FolderTree.PARENT,parent);
        }
        if (childDetails.length() == 0) details.remove(child);
        else details.put(child,childDetails);
    }

    void create(String name) throws JSONException {
        if (!validName(name) || folders.has(name) || folders.length() >= MAX_FOLDERS) throw new JSONException("Invalid folder name");
        folders.put(name, new JSONArray());
    }
    void rename(String name, String to) throws JSONException {
        if (name.equals(to)) return;
        if (!validName(to) || folders.has(to)) throw new JSONException("Invalid folder name");
        makeManual(name);
        folders.put(to, folders.remove(name));
        if (details.has(name)) details.put(to, details.remove(name));
        FolderTree.updateReferences(details, name, to);
        updateRows(name, to);
    }
    void remove(String name) throws JSONException {
        makeManual(name);
        folders.remove(name);
        details.remove(name);
        FolderTree.updateReferences(details, name, "");
        updateRows(name, "");
    }
    private void updateRows(String name, String to) throws JSONException {
        for (String key : Arrays.asList("rowOrder", "hiddenRows")) {
            List<String> ids = list(root.optJSONArray(key));
            if (!ids.contains("category:" + name)) continue;
            if (to.isEmpty()) ids.remove("category:" + name);
            else Collections.replaceAll(ids, "category:" + name, "category:" + to);
            root.put(key, new JSONArray(ids));
        }
    }

    String json() throws JSONException {
        root.put("categories", folders).put(DETAILS, details).put(OVERRIDES, overrides);
        return root.toString();
    }
}
