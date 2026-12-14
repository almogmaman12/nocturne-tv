package com.almog.nocturnetv;

import android.content.pm.ApplicationInfo;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class FolderFixtures {
    private static int checks;
    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
        checks++;
    }
    private static AppFolders.Entry entry(String id) { return new AppFolders.Entry(id, -1, false); }

    public static void main(String[] args) throws Exception {
        HomeLayouts.Layout old = HomeLayouts.Layout.read(new JSONObject()
                .put("modules", new JSONArray(HomeLayouts.MODULES))
                .put("wide", new JSONArray(Arrays.asList("network")))
                .put("bottom", new JSONArray(Arrays.asList("text"))));
        check(old.cells.size() == HomeLayouts.MODULES.size(), "all legacy widgets retained");
        check(old.cells.get("network").width == 6 && old.cells.get("text").y == 4, "legacy sizes and lanes");
        check(HomeGrid.Cell.parse("19,0,4,2") == null, "right boundary");
        check(HomeGrid.Cell.parse("0,23,4,2") == null, "bottom boundary");
        check(!HomeGrid.fits(old.cells, "text", old.cells.get("network")), "collision");
        HomeLayouts.Layout roundTrip = HomeLayouts.Layout.read(old.json());
        for (String key : old.modules) {
            HomeGrid.Cell cell = roundTrip.cells.get(key);
            check(HomeGrid.fits(roundTrip.cells, key, cell) && cell.encode().equals(old.cells.get(key).encode()),
                    "positions survive save and reload");
        }
        HomeLayouts.Layout draft = old.copy();
        draft.cells.clear();
        check(!old.cells.isEmpty(), "independent undo snapshots");
        check(AppFolders.classify(entry("com.limelight")) == AppFolders.Kind.GAME_STREAMING, "package database");
        check(AppFolders.classify(entry("com.example.complex")) == AppFolders.Kind.OTHER, "no substring false positive");
        check(AppFolders.classify(new AppFolders.Entry("tv.test", ApplicationInfo.CATEGORY_GAME, false)) == AppFolders.Kind.GAMES, "metadata");
        check(AppFolders.classify(new AppFolders.Entry("tv.test", -1, true)) == AppFolders.Kind.SYSTEM, "system flag");
        String music = "com.spotify.tv.android";
        String player = "org.videolan.vlc";
        List<AppFolders.Entry> apps = Arrays.asList(entry(music), entry(player), entry("org.jellyfin.androidtv"),
                entry("com.netflix.ninja"), entry("com.disney.disneyplus"), entry("org.example.plex"),
                entry("org.example.kodi"), entry("tv.hbo.go"), entry("com.plexapp.android"));
        JSONObject baseline = new JSONObject().put("version", 2).put("favorites", new JSONArray(Arrays.asList(music, player)))
                .put("hidden", new JSONArray(Collections.singletonList("org.example.plex")))
                .put("lucentFolderExclusions", new JSONArray(Collections.singletonList("org.example.kodi")))
                .put("categories", new JSONObject().put("Media players", new JSONArray(Collections.singletonList(player))))
                .put("hiddenRows", new JSONArray(Arrays.asList("category:Media players", "other")));
        AppFolders state = new AppFolders(baseline.toString());
        AppFolders.Plan plan = state.plan(apps, false, null);
        check(!plan.after.containsKey("Media players"), "preserve manual namespace");
        check(plan.after.get("Media players · 2").equals(Arrays.asList("org.jellyfin.androidtv", "com.plexapp.android")),
                "hidden, excluded and already manual apps");
        check(plan.after.size() == 2, "avoid singleton suggestions");
        check(state.members("Streaming").isEmpty(), "preview does not mutate");
        state.apply(plan, false);
        String saved = state.json();
        check(new JSONObject(saved).get("favorites").toString().equals(baseline.get("favorites").toString()), "favorites preserved");
        state = new AppFolders(saved);
        check(state.plan(apps, true, null).after.isEmpty(), "idempotent across locale changes");
        state.setMembers("Streaming", Arrays.asList("tv.hbo.go", "com.disney.disneyplus", "com.netflix.ninja"));
        state = new AppFolders(state.json());
        check(state.undo(false).equals(Collections.singletonList("Media players · 2")), "undo skips manually reordered folders");
        check(state.members("Streaming").get(0).equals("tv.hbo.go"), "order preserved after undo");
        state.rename("Media players", "Family");
        check(state.members("Family").contains(player), "rename preserves contents");
        check(new JSONObject(state.json()).getJSONArray("hiddenRows").getString(0).equals("category:Family"), "row links renamed");
        state.setOverride(music, "custom:Weekend");
        state.apply(state.plan(apps, false, null), false);
        check(state.members("Weekend").contains(music), "explicit custom assignment");
        state.setOverride(music, "MUSIC");
        state.apply(state.plan(apps, false, null), false);
        check(state.members("Music").contains(music) && state.members("Weekend").isEmpty(), "manual reclassification of owned apps");
        state = new AppFolders(state.json());
        state.undo(false);
        check(state.members("Weekend").contains(music) && state.members("Music").isEmpty(), "durable rollback");
        check(state.trackInstalls(Arrays.asList(player, music)).isEmpty(), "initial baseline no automatic edits");
        state = new AppFolders(state.json());
        check(state.trackInstalls(Arrays.asList(player, music, "com.limelight")).equals(Collections.singleton("com.limelight")), "new install after restart");
        state.apply(state.plan(Arrays.asList(entry("com.limelight"), entry("unknown")), true,
                new HashSet<>(Arrays.asList("com.limelight", "unknown"))), true);
        check(state.members("הזרמת משחקים").contains("com.limelight") && state.members("אחר").isEmpty(), "automatic known-only grouping");
        state = new AppFolders(state.json());
        state.undo(true);
        check(state.members("הזרמת משחקים").isEmpty(), "automatic grouping rollback");
        state = new AppFolders("{\"version\":2}");
        for (int i = 0; i < 20; i++) state.create("Folder " + i);
        check(state.plan(apps, false, null).skipped > 0, "bounded bulk preview");
        try { state.create("Overflow"); throw new AssertionError("limit"); } catch (JSONException expected) { checks++; }
        System.out.println("Folder fixtures passed (" + checks + " checks)");
    }
}
