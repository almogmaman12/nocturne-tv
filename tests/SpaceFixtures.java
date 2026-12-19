package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.Collections;
import org.json.JSONObject;

public final class SpaceFixtures {
    private static int checks;

    private static void check(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("Space check " + checks + " failed");
    }

    public static void main(String[] args) throws Exception {
        Context context = new Context();
        LocalSpaces spaces = new LocalSpaces(context);
        check(spaces.names().equals(Collections.singletonList("Home")));
        check(LocalSpaces.suffix(context).isEmpty());
        check(!spaces.rename("Start"));
        check(!spaces.move(1));
        check(!spaces.select("Missing"));
        check(!spaces.duplicate("HOME"));
        check(!spaces.duplicate("A\u202eB"));

        Profile home = new Profile(context);
        home.set("reduceMotion", true);
        home.setList("hidden", Collections.singletonList("hidden.package"));
        home.set("theme", "mint");
        String artwork = "fedcba9876543210fedcba9876543210";
        home.set(AppFolders.DETAILS, new JSONObject().put("Cinema", new JSONObject().put("art", artwork)));
        String original = home.json();
        HomeLayouts originalLayouts = new HomeLayouts(context);
        HomeLayouts.Layout layout = new HomeLayouts.Layout();
        layout.apps.add("tv.player");
        check(originalLayouts.save("Evening", layout, false));
        check(new LucentThemes(context).save("Mint", LucentThemes.fromProfile(home)));
        context.getSharedPreferences("lucent_companion_trust", 0).edit().putString("fixture", "private").commit();

        check(spaces.duplicate("  Cinema  "));
        check(LocalSpaces.suffix(context).equals("_s1"));
        check(spaces.current().equals("Cinema"));
        check(spaces.names().equals(Arrays.asList("Home", "Cinema")));
        check(new Profile(context).json().equals(original));
        check(new HomeLayouts(context).activeName().equals("Evening"));
        check(new HomeLayouts(context).active().apps.equals(Collections.singletonList("tv.player")));
        check(new LucentThemes(context).get("Mint").optString("theme").equals("mint"));
        check(!context.getSharedPreferences("lucent_companion_trust_s1", 0).contains("fixture"));
        check(spaces.referencesArt(artwork));
        check(!spaces.referencesArt("dddddddddddddddddddddddddddddddd"));

        new Profile(context).set("theme", "violet");
        check(spaces.duplicate("Game"));
        check(LocalSpaces.suffix(context).equals("_s2"));
        check(new Profile(context).get("theme", "").equals("violet"));
        check(spaces.move(-1));
        check(spaces.names().equals(Arrays.asList("Home", "Game", "Cinema")));
        check(!spaces.move(-1));
        check(spaces.rename("Gaming"));
        check(!spaces.rename("cinema"));
        check(LocalSpaces.suffix(context).equals("_s2"));
        check(spaces.select("Home"));
        check(new Profile(context).json().equals(original));

        check(LocalProfiles.select(context, "Guest", true));
        LocalSpaces guestSpaces = new LocalSpaces(context);
        check(guestSpaces.names().equals(Collections.singletonList("Home")));
        check(!spaces.duplicate("Stale"));
        check(guestSpaces.duplicate("Gaming"));
        check(LocalSpaces.suffix(context).equals("_p1_s1"));
        check(new Profile(context).list("hidden").isEmpty());
        check(new HomeLayouts(context).names().isEmpty());
        check(guestSpaces.referencesArt(artwork));
        String manualArt = "cccccccccccccccccccccccccccccccc";
        String manual = new JSONObject().put(AppFolders.DETAILS, new JSONObject()
                .put("Saved", new JSONObject().put("art", manualArt))).toString();
        context.getSharedPreferences("nocturne_backups_p1_s1", 0).edit().putString("manual", manual).commit();
        check(guestSpaces.referencesArt(manualArt));
        check(LocalProfiles.select(context, "Home", false));

        SharedPreferences index = context.getSharedPreferences("lucent_spaces", 0);
        index.edit().putString("spaces", "corrupt").commit();
        check(spaces.names().equals(Collections.singletonList("Home")));
        check(LocalSpaces.suffix(context).isEmpty());
        check(!spaces.duplicate("Temporary"));
        check(index.getString("spaces", "").equals("corrupt"));
        check(spaces.referencesArt("dddddddddddddddddddddddddddddddd"));
        check(new Profile(context).json().equals(original));

        Context orphan = new Context();
        orphan.getSharedPreferences("nocturne_ui_s1",0).edit().putString("profile","preserve").commit();
        check(new LocalSpaces(orphan).duplicate("Do not overwrite"));
        check(LocalSpaces.suffix(orphan).equals("_s2"));
        Context photos = new Context();
        java.nio.file.Path dir = java.nio.file.Files.createDirectories(photos.getFilesDir().toPath());
        for (String prefix : Arrays.asList("lucent-wallpaper","phone-wallpaper"))
            java.nio.file.Files.write(dir.resolve(prefix + ".jpg"),new byte[]{1,2,3});
        check(new LocalSpaces(photos).duplicate("Independent"));
        for (String prefix : Arrays.asList("lucent-wallpaper","phone-wallpaper")) {
            java.nio.file.Path copy = dir.resolve(prefix + "_s1.jpg");
            check(java.nio.file.Files.readAllBytes(copy).length == 3);
            java.nio.file.Files.write(copy,new byte[]{4});
            check(java.nio.file.Files.readAllBytes(dir.resolve(prefix + ".jpg")).length == 3);
        }
        check(orphan.getSharedPreferences("nocturne_ui_s1",0).getString("profile","").equals("preserve"));
        for (SpacePreset preset : SpacePreset.values()) {
            Context fresh = new Context();
            LocalSpaces presets = new LocalSpaces(fresh);
            new Profile(fresh).set("lucentMorningLayout","old");
            check(presets.create(preset.hebrew, preset));
            HomeLayouts.Layout selected = new HomeLayouts(fresh).active();
            check(selected.modules.equals(Arrays.asList(preset.widgets)));
            for (String key : selected.modules)
                check(HomeGrid.fits(selected.cells,key,selected.cells.get(key)));
            check(new Profile(fresh).get("lucentMorningLayout","").isEmpty());
            check(presets.select("Home"));
            check(new Profile(fresh).get("lucentMorningLayout","").equals("old"));
        }

        Context empty = new Context();
        LocalSpaces many = new LocalSpaces(empty);
        for (int i = 1; i < LocalSpaces.MAX_SPACES; i++) check(many.duplicate("Space " + i));
        check(!many.duplicate("Overflow"));
        check(many.names().size() == LocalSpaces.MAX_SPACES);
        System.out.println("Space fixtures passed (" + checks + " checks)");
    }
}
