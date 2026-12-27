package com.almog.nocturnetv;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class FolderRuleFixtures {
    private static final long DAY = 86_400_000L;
    private static final long NOW = 100 * DAY;
    private static final String OLD = "org.game.old";
    private static final String SPOTIFY = "com.spotify.tv.android";
    private static final String DEEZER = "com.deezer.tv";
    private static final String TIDAL = "com.aspiro.tidal";
    private static final String UNSEEN = "org.filtered.hidden";
    private static final String REMOVED = "org.removed.app";
    private static final List<String> EMPTY = Collections.emptyList();
    private static int checks;

    private interface Operation { void run() throws JSONException; }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        checks++;
    }

    private static void rejected(Operation operation, String name) throws JSONException {
        try {
            operation.run();
            throw new AssertionError(name);
        } catch (JSONException expected) {
            checks++;
        }
    }

    private static FolderRules.App app(String id, boolean system, long installed) {
        return new FolderRules.App(new AppFolders.Entry(id, -1, system), installed);
    }

    private static void membership() {
        List<FolderRules.App> catalog = Arrays.asList(
                app(OLD, false, NOW - 31 * DAY),
                app(SPOTIFY, false, NOW - 3 * DAY),
                app(DEEZER, false, NOW - 3 * DAY),
                app(TIDAL, false, NOW - DAY),
                app("org.future.app", false, NOW + DAY),
                app("com.android.settings", true, NOW),
                app("org.unknown.install", false, 0),
                app("org.threshold.app", false, NOW - 30 * DAY),
                app("org.just.inside", false, NOW - 30 * DAY + 1),
                app(SPOTIFY, false, NOW));
        List<String> manual = Arrays.asList(OLD, UNSEEN, SPOTIFY, OLD, REMOVED);
        List<String> first = Arrays.asList(OLD, SPOTIFY);
        List<String> frequent = Arrays.asList(TIDAL, UNSEEN, SPOTIFY, TIDAL);
        List<String> recents = Arrays.asList(DEEZER, SPOTIFY, REMOVED, TIDAL);
        List<String> favorites = Arrays.asList(TIDAL, DEEZER, UNSEEN);
        check(FolderRules.resolve("", manual, catalog, frequent, recents, favorites, NOW).equals(first),
                "unset rule preserves only visible manual app order");
        check(FolderRules.resolve("manual", manual, catalog, frequent, recents, favorites, NOW).equals(first),
                "explicit manual rule matches unset rule");
        check(FolderRules.resolve(null, manual, catalog, frequent, recents, favorites, NOW).equals(first),
                "missing rule falls back to manual");
        check(FolderRules.resolve("kind:invented", manual, catalog, frequent, recents, favorites, NOW).equals(first),
                "unknown kind falls back to manual");
        check(FolderRules.resolve("frequent", manual, catalog, frequent, recents, favorites, NOW)
                .equals(Arrays.asList(OLD, SPOTIFY, TIDAL)), "ranked suggestions follow manual members");
        check(FolderRules.resolve("frequent", manual, catalog, EMPTY, recents, favorites, NOW).equals(first),
                "disabled suggestions leave only manual apps");
        check(FolderRules.resolve("recent", manual, catalog, frequent, recents, favorites, NOW)
                .equals(Arrays.asList(OLD, SPOTIFY, DEEZER, TIDAL)), "recency keeps input order and filters absent apps");
        check(FolderRules.resolve("favorite", manual, catalog, frequent, recents, favorites, NOW)
                .equals(Arrays.asList(OLD, SPOTIFY, TIDAL, DEEZER)), "favorites keep favorite order after manual entries");
        check(FolderRules.resolve("installed", manual, catalog, frequent, recents, favorites, NOW)
                .equals(Arrays.asList(OLD, SPOTIFY, TIDAL, DEEZER, "org.just.inside")),
                "install rule skips expired, future, unknown and system apps");
        check(FolderRules.resolve("installed", EMPTY, catalog, EMPTY, EMPTY, EMPTY, NOW)
                .equals(Arrays.asList(TIDAL, DEEZER, SPOTIFY, "org.just.inside")),
                "install order uses date then package ID and removes duplicate catalog records");
        check(FolderRules.resolve("installed", manual, catalog, EMPTY, EMPTY, EMPTY, 0).equals(first),
                "unavailable clock preserves manual apps only");
        check(FolderRules.resolve("kind:MUSIC", manual, catalog, frequent, recents, favorites, NOW)
                .equals(Arrays.asList(OLD, SPOTIFY, DEEZER, TIDAL)), "kind appends members in catalog order");
        check(FolderRules.resolve("kind:SYSTEM", EMPTY, catalog, EMPTY, EMPTY, EMPTY, NOW)
                .equals(Collections.singletonList("com.android.settings")), "system category can be explicit");
        check(FolderRules.resolve("favorite", manual, Collections.emptyList(), frequent, recents, favorites, NOW)
                .isEmpty(), "empty visible catalog produces no apps");
        check(manual.equals(Arrays.asList(OLD, UNSEEN, SPOTIFY, OLD, REMOVED)) && catalog.size() == 10,
                "resolution does not change stored membership or catalog");
    }

    private static JSONObject metadata(AppFolders folders, String name) throws JSONException {
        return new JSONObject(folders.json()).getJSONObject(AppFolders.DETAILS).getJSONObject(name);
    }

    private static void serialization() throws JSONException {
        AppFolders folders = new AppFolders("{\"version\":2}");
        folders.create("Listen");
        folders.create("Family");
        folders.style("Listen", "smart", "kind:MUSIC");
        folders.style("Listen", "appearance", "poster");
        folders.style("Listen", "pinned", "yes");
        folders.style("Listen", "color", "3");
        String art = "abcdabcdabcdabcdabcdabcdabcdabcd";
        folders.style("Listen", "art", art);
        folders.setMembers("Listen", Arrays.asList(TIDAL, SPOTIFY));
        folders.moveInto("Listen", "Family");
        folders.rename("Listen", "Radio");
        folders.rename("Family", "Home favorites");
        AppFolders reloaded = new AppFolders(folders.json());
        JSONObject detail = metadata(reloaded, "Radio");
        check(!new JSONObject(reloaded.json()).getJSONObject(AppFolders.DETAILS).has("Listen"), "old folder key removed");
        check("kind:MUSIC".equals(detail.getString("smart")), "rule survives rename and reload");
        check("poster".equals(detail.getString("appearance")) && "yes".equals(detail.getString("pinned")),
                "appearance and pin survive rename and reload");
        check("3".equals(detail.getString("color")) && art.equals(detail.getString("art")), "existing style preserved");
        check(reloaded.members("Radio").equals(Arrays.asList(TIDAL, SPOTIFY)), "manual membership retained");
        check(reloaded.parentOf("Radio").equals("Home favorites")
                && reloaded.children("Home favorites").equals(Collections.singletonList("Radio")), "parent references retained");
        String snapshot = reloaded.json();
        rejected(() -> reloaded.style("Radio", "smart", "kind:drop"), "invalid smart rule");
        rejected(() -> reloaded.style("Radio", "appearance", "unknown"), "invalid appearance");
        rejected(() -> reloaded.style("Radio", "pinned", "true"), "invalid pin value");
        rejected(() -> reloaded.style("Radio", "owner", "MUSIC"), "reserved metadata field");
        rejected(() -> reloaded.style("Radio", null, "poster"), "null style field");
        rejected(() -> reloaded.style("Radio", "smart", null), "null style value");
        rejected(() -> reloaded.style("missing", "smart", "frequent"), "missing folder");
        check(snapshot.equals(reloaded.json()), "invalid metadata leaves profile unchanged");
        reloaded.style("Radio", "smart", "manual");
        reloaded.style("Radio", "appearance", "");
        reloaded.style("Radio", "pinned", "");
        JSONObject cleared = metadata(reloaded, "Radio");
        check(!cleared.has("smart") && !cleared.has("pinned") && !cleared.has("appearance"), "reset clears only optional metadata");
        check("3".equals(cleared.getString("color")) && art.equals(cleared.getString("art"))
                && reloaded.parentOf("Radio").equals("Home favorites"), "clearing smart style preserves existing metadata");
        reloaded.moveInto("Radio", "");
        check(reloaded.rootFolders().contains("Radio") && art.equals(metadata(reloaded, "Radio").getString("art")),
                "moving to root preserves artwork");
    }

    private static void organization() throws JSONException {
        AppFolders initial = new AppFolders(new JSONObject().put("version", 2).put("hidden", new JSONArray(
                Collections.singletonList(UNSEEN))).toString());
        List<AppFolders.Entry> apps = Arrays.asList(
                new AppFolders.Entry(SPOTIFY, -1, false),
                new AppFolders.Entry(TIDAL, -1, false),
                new AppFolders.Entry("com.netflix.ninja", -1, false),
                new AppFolders.Entry("com.disney.disneyplus", -1, false));
        AppFolders.Plan both = initial.plan(apps, false, null);
        initial.apply(both, false);
        String untouched = initial.json();
        initial.style("Music", "appearance", "");
        check(untouched.equals(initial.json()), "resetting already absent style preserves undo and ownership");
        rejected(() -> initial.style("Music", "smart", "sort"), "unknown preset");
        check(untouched.equals(initial.json()), "invalid style preserves existing undo and ownership");
        for (boolean auto:new boolean[]{false,true}) {
            AppFolders generated=new AppFolders(untouched);
            if (auto) {
                generated=new AppFolders("{\"version\":2}");
                generated.apply(generated.plan(apps,false,null),true);
            }
            android.content.Context context=new android.content.Context();
            HomeLayouts saved=new HomeLayouts(context);
            HomeLayouts.Layout dock=new HomeLayouts.Layout();
            dock.customDock=true;
            dock.apps.add("folder:Music");
            check(!generated.protectDocks(saved),"draft and canceled pin have no effect");
            check(saved.save("Hand-picked",dock,false),"saved dock");
            check(saved.save("Other",new HomeLayouts.Layout(),false),"another layout active");
            check(generated.protectDocks(new HomeLayouts(context)),"all saved docks are considered");
            check(!generated.protectDocks(saved),"manual ownership is stable");
            check(generated.hasUndo(auto) && generated.undo(auto).equals(Collections.singletonList("Streaming")),
                    "unrelated generated folder remains undoable");
            check(generated.members("Music").equals(Arrays.asList(SPOTIFY,TIDAL))
                    && !generated.hasUndo(auto),"hand-pinned folder kept through undo");
            check(!generated.plan(apps,false,null).after.containsKey("Music"),"auto grouping skips saved folder");
        }
        for (String good:Arrays.asList("","★","♫","A2","שי","app:tv.radio")) {
            initial.style("Music","icon",good);
            check(FolderRules.validIcon(good),"valid folder badge");
        }
        for (String bad:Arrays.asList("app:","app:../path","abc","\n","ab ","★♥"," ")) {
            rejected(()->initial.style("Music","icon",bad),"invalid folder badge");
        }
        initial.style("Music", "smart", "frequent");
        initial.style("Music", "pinned", "yes");
        initial.style("Music", "appearance", "monogram");
        AppFolders reloaded = new AppFolders(initial.json());
        check(reloaded.undo(false).equals(Collections.singletonList("Streaming")), "bulk undo skips customized folder");
        check(reloaded.members("Music").equals(Arrays.asList(SPOTIFY, TIDAL)), "bulk undo preserves manually retained apps");
        JSONObject detail = metadata(reloaded, "Music");
        check(!detail.has("owner") && "frequent".equals(detail.getString("smart"))
                && "yes".equals(detail.getString("pinned")) && "monogram".equals(detail.getString("appearance")),
                "bulk undo preserves smart metadata");
        check(!reloaded.plan(apps, false, null).after.containsKey("Music"), "automatic grouping respects customized folder");
    }

    public static void main(String[] args) throws JSONException {
        for (AppFolders.Kind kind : AppFolders.Kind.values()) {
            check(FolderRules.validRule("kind:" + kind.name()), "kind key " + kind.name());
        }
        for (String key : Arrays.asList("", "manual", "frequent", "recent", "favorite", "installed")) {
            check(FolderRules.validRule(key), "rule key " + key);
        }
        check(!FolderRules.validRule(null) && !FolderRules.validRule("kind:music")
                && !FolderRules.validRule("other"), "malformed rule");
        check(FolderRules.validPinned("") && FolderRules.validPinned("yes")
                && !FolderRules.validPinned(null) && !FolderRules.validPinned("no"), "pin values");
        for (String value : Arrays.asList("", "mosaic", "poster", "monogram")) {
            check(FolderRules.validAppearance(value), "appearance " + value);
        }
        check(!FolderRules.validAppearance(null) && !FolderRules.validAppearance("Poster"), "invalid appearance");
        membership();
        serialization();
        organization();
        System.out.println("Folder rule checks passed (" + checks + " checks)");
    }
}
