package com.almog.nocturnetv;

import java.util.Arrays;
import java.util.List;

public final class DrawerGridFixtures {
    private static int checks;
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        checks++;
    }
    private static List<String> ids(String... values) { return Arrays.asList(values); }
    private static void stale(List<String> visible, List<String> arranged, String name) {
        try {
            DrawerGrid.mergeOrder(ids("a", "b"), visible, arranged);
            throw new AssertionError(name);
        } catch (IllegalArgumentException expected) { checks++; }
    }

    public static void main(String[] args) {
        DrawerGrid grid = new DrawerGrid(4, 2, 12);
        check(grid.rows == 4 && grid.size(0) == 2 && grid.first(1) == 2, "short dock geometry");
        check(grid.row(1) == 0 && grid.row(2) == 1 && grid.size(3) == 2, "row mapping");
        check(grid.enter(3) == 5, "enter lower grid from dock column");
        check(grid.step(5, 0, -1, false, false) == 1, "short dock clamps column");
        check(grid.step(1, 0, 1, false, false) == 5, "column retained after short dock");
        check(grid.step(5, 0, 1, false, false) == 9, "down through full row");
        check(grid.step(9, 0, 1, false, false) == 11, "short last row clamps column");
        check(grid.step(11, 0, -1, false, false) == 9, "column retained after short last row");
        check(grid.step(5, 1, 0, false, false) == 5, "LTR right boundary");
        check(grid.step(5, 1, 0, true, false) == 4, "RTL right moves toward reading edge");
        check(grid.step(4, -1, 0, true, false) == 5, "RTL left moves away from reading edge");
        check(grid.step(2, 1, 0, true, false) == 2, "RTL row boundary");
        check(grid.step(0, 0, -1, false, false) == 0, "top boundary");
        check(grid.step(11, 0, 1, false, false) == 11, "bottom boundary");
        check(grid.step(-1, 1, 0, false, false) == -1 && grid.step(12, 1, 0, false, false) == 12, "invalid selection unchanged");
        grid.select(2);
        check(grid.step(2, 0, -1, false, true) == 2, "arrangement cannot enter dock");
        check(grid.step(2, 0, 1, false, true) == 6, "arrangement moves within grid");
        DrawerGrid noDock = new DrawerGrid(3, 0, 4);
        check(noDock.rows == 2 && noDock.enter(2) == 2 && noDock.step(2, 0, 1, false, true) == 3, "arrangement without dock");
        DrawerGrid empty = new DrawerGrid(4, 0, 0);
        check(empty.rows == 0 && empty.enter(0) == -1 && empty.step(-1, 1, 0, false, false) == -1, "empty grid");
        DrawerGrid dockOnly = new DrawerGrid(4, 2, 2);
        check(dockOnly.enter(3) == 1 && dockOnly.rows == 1, "dock only");
        check(DrawerGrid.mergeOrder(ids("a", "hidden", "b", "missing", "c"), ids("a", "b", "c"), ids("c", "a", "b"))
                .equals(ids("c", "hidden", "a", "missing", "b")), "preserve hidden and unavailable positions");
        check(DrawerGrid.mergeOrder(ids("a", "hidden", "a"), ids("a", "b"), ids("b", "a"))
                .equals(ids("b", "hidden", "a")), "append new visible ids and deduplicate stored order");
        check(DrawerGrid.mergeOrder(ids("a", "hidden", "b"), ids("a", "b"), ids()).equals(ids("a", "hidden", "b")), "empty arrangement");
        stale(ids("a", "b"), ids("a", "gone"), "reject stale id");
        stale(ids("a", "b"), ids("a", "a"), "reject duplicate arranged id");
        android.content.Context context = new android.content.Context();
        Profile profile = new Profile(context);
        profile.set("lucentLibraryOrder", "name");
        List<String> full = new java.util.ArrayList<>();
        for (int i = 0; i < 512; i++) full.add("app." + i);
        check(profile.saveGridOrder(full), "boundary save");
        String before = profile.json();
        check("manual".equals(new Profile(context).get("lucentLibraryOrder", "")), "sort and order saved together");
        full.add("overflow");
        check(!profile.saveGridOrder(full) && before.equals(profile.json())
                && before.equals(new Profile(context).json()), "too many retained apps never damage profile");
        check(!profile.saveGridOrder(ids(String.join("",java.util.Collections.nCopies(301,"x")))),
                "reject invalid package ID before saving");
        android.content.SharedPreferences prefs = context.getSharedPreferences("nocturne_ui", 0);
        java.util.Map<String,?> saved = prefs.getAll();
        prefs.failNextCommit();
        check(!profile.saveGridOrder(ids("reordered")) && before.equals(profile.json())
                && saved.equals(prefs.getAll()), "failed order save restores primary and backup");
        Profile newer = new Profile(context);
        newer.set("language","he");
        check(!profile.saveGridOrder(ids("stale")) && newer.json().equals(new Profile(context).json()),
                "stale move cannot undo unrelated settings");
        System.out.println("Drawer grid checks passed (" + checks + " checks)");
    }
}
