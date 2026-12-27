package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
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
            LocalSpaces.Preview preview = presets.preview(preset.hebrew);
            check(preview != null && preview.theme.equals(preset.theme) && preview.wallpaper.equals(preset.wallpaper));
            check(preview.layout.modules.equals(selected.modules) && presets.currentId() == 0);
            check(presets.preview("Absent") == null);
            check(new Profile(fresh).get("lucentMorningLayout","").equals("old"));
        }

        Context empty = new Context();
        LocalSpaces many = new LocalSpaces(empty);
        for (int i = 1; i < LocalSpaces.MAX_SPACES; i++) check(many.duplicate("Space " + i));
        check(!many.duplicate("Overflow"));
        check(many.names().size() == LocalSpaces.MAX_SPACES);
        check(many.select(2));
        int archivedId = many.currentId();
        String archivedName = many.current();
        check(many.archiveCurrent());
        many = new LocalSpaces(empty);
        check(many.currentId() == 0);
        check(many.archivedNames().equals(Collections.singletonList(archivedName)));
        check(!many.select(archivedId));
        check(!many.duplicate(archivedName));
        check(many.duplicate("Replacement"));
        check(many.currentId() != archivedId);
        check(!many.restore(archivedName));
        check(many.archiveCurrent());
        check(many.restore(archivedName));
        check(many.select(archivedId));
        check(many.current().equals(archivedName));

        Context art = new Context();
        LocalSpaces artSpaces = new LocalSpaces(art);
        java.nio.file.Path root = java.nio.file.Files.createDirectories(art.getFilesDir().toPath());
        java.nio.file.Path legacyBanner = java.nio.file.Files.createDirectories(root.resolve("app-artwork")).resolve("test.app.jpg");
        java.nio.file.Files.write(legacyBanner,new byte[]{1});
        check(LocalArtwork.selectedApp(art,"test.app").toPath().equals(legacyBanner));
        java.nio.file.Path banner = LocalArtwork.appArtwork(art,"test.app").toPath();
        java.nio.file.Files.createDirectories(banner.getParent());
        java.nio.file.Files.write(banner,new byte[]{2});
        java.nio.file.Files.write(root.resolve("lucent-wallpaper.jpg.bak"),new byte[]{4});
        java.nio.file.Files.write(root.resolve("lucent-wallpaper.jpg.new"),new byte[]{9});
        check(artSpaces.duplicate("Clone"));
        check(java.nio.file.Files.readAllBytes(root.resolve("lucent-wallpaper_s1.jpg"))[0]==4);
        check(java.nio.file.Files.readAllBytes(LocalArtwork.selectedApp(art,"test.app").toPath())[0]==2);
        java.nio.file.Files.write(LocalArtwork.appArtwork(art,"test.app").toPath(),new byte[0]);
        check(!LocalArtwork.hasCustomApp(art,"test.app"));
        check(artSpaces.select(0) && LocalArtwork.hasCustomApp(art,"test.app"));
        check(java.nio.file.Files.readAllBytes(legacyBanner)[0]==1);
        check(LocalProfiles.select(art,"Independent",true));
        check(LocalArtwork.selectedApp(art,"test.app").toPath().equals(legacyBanner));
        Context protectedFiles = new Context();
        java.nio.file.Path pending = java.nio.file.Files.createDirectories(protectedFiles.getFilesDir().toPath())
                .resolve("phone-wallpaper_s1.jpg.new");
        java.nio.file.Files.write(pending, new byte[]{5});
        LocalSpaces protectedSpaces = new LocalSpaces(protectedFiles);
        check(protectedSpaces.duplicate("Skip pending"));
        check(protectedSpaces.currentId() == 2);
        check(java.nio.file.Files.readAllBytes(pending)[0] == 5);
        protectedFiles.getSharedPreferences("nocturne_backups_s2", 0).edit().putString("history", manualArt).commit();
        check(protectedSpaces.archiveCurrent());
        check(protectedSpaces.referencesArt(manualArt));
        duplicationRollback();

        Context source = new Context();
        LocalSpaces sourceSpaces = new LocalSpaces(source);
        Profile portableSource = new Profile(source);
        portableSource.set("wallpaper", "phone");
        portableSource.set("theme", "violet");
        portableSource.set("lucentTextWeight","medium");
        portableSource.set("liveLight","moonlight");
        portableSource.set("unrelated", "secretFixture");
        HomeLayouts.Layout authored = new HomeLayouts.Layout();
        authored.customDock = true;
        authored.apps.add("tv.player");
        authored.apps.add("folder:Private Label");
        authored.modules.add("analog");
        authored.cells.put("analog", new HomeGrid.Cell(0, 0, 6, 3));
        authored.titles.put("analog", "Private Title");
        authored.colors.put("analog","mint");
        authored.opacity.put("analog","solid");
        authored.stacks.put("analog", Arrays.asList("date", "system", "bad", "date", "text", "countdown", "shortcut"));
        authored.note = "Private note";
        authored.countdown = "2040-01-01";
        // The live UI hands export a detached composition and may use read-only lists.
        String exported = sourceSpaces.exportCurrent(authored);
        for (String excluded : Arrays.asList("secretFixture", "Private", "2040-01-01", "phone"))
            check(!exported.contains(excluded));
        check(authored.note.equals("Private note"));

        Context destination = new Context();
        LocalSpaces targetSpaces = new LocalSpaces(destination);
        Profile targetHome = new Profile(destination);
        targetHome.set("reduceMotion", true);
        targetHome.set("lucentMorningLayout", "Local only");
        JSONObject modified = new JSONObject(exported);
        modified.getJSONObject("appearance").put("reduceMotion", false).put("unrelated", "malicious");
        modified.getJSONObject("appearance").put("wallpaper", "phone");
        check(!targetSpaces.importNew("Home", exported));
        check(!targetSpaces.importNew("Unknown", "{}"));
        check(!targetSpaces.importNew("Invalid", exported + "garbage"));
        check(!targetSpaces.importNew("Oversized", new String(new char[LocalSpaces.MAX_TRANSFER_SIZE+1])));
        check(!targetSpaces.importNew("Nested", new String(new char[100]).replace("\0", "[")));
        check(!targetSpaces.importNew("Bad\u202eName", exported));
        check(targetSpaces.importNew("Portable", modified.toString()));
        check(targetSpaces.current().equals("Portable"));
        Profile imported = new Profile(destination);
        check(imported.enabled("reduceMotion", false));
        check(imported.get("theme", "").equals("violet"));
        check(imported.get("lucentTextWeight","").equals("medium"));
        check(imported.get("liveLight","").equals("moonlight"));
        check(imported.get("wallpaper", "").equals("stillwater"));
        check(imported.get("lucentMorningLayout", "").isEmpty());
        check(imported.get("unrelated", "").isEmpty());
        HomeLayouts.Layout importedLayout = new HomeLayouts(destination).active();
        check(importedLayout.apps.equals(Collections.singletonList("tv.player")));
        check(importedLayout.titles.isEmpty());
        check("mint".equals(importedLayout.colors.get("analog")));
        check("solid".equals(importedLayout.opacity.get("analog")));
        JSONObject malformed=importedLayout.json();
        malformed.getJSONObject("colors").put("analog","invalid");
        check(HomeLayouts.Layout.read(malformed).colors.isEmpty());
        check(importedLayout.stacks.get("analog").equals(Arrays.asList("date", "system")));
        check(importedLayout.cells.get("analog").encode().equals("0,0,6,3"));
        check(targetSpaces.select(0));
        check(new Profile(destination).get("lucentMorningLayout", "").equals("Local only"));
        portableDefaultDock();
        System.out.println("Space fixtures passed (" + checks + " checks)");
    }

    private static void duplicationRollback() throws Exception {
        Context context = new Context();
        LocalSpaces spaces = new LocalSpaces(context);
        SharedPreferences index = context.getSharedPreferences("lucent_spaces", 0);
        Path root = Files.createDirectories(context.getFilesDir().toPath());
        Path video = Files.write(root.resolve("motion-wall.mp4"), new byte[]{1});
        Path wallpaper = Files.write(root.resolve("lucent-wallpaper.jpg"), new byte[]{2});
        Path phone = root.resolve("phone-wallpaper.jpg");
        try (RandomAccessFile oversized = new RandomAccessFile(phone.toFile(), "rw")) {
            oversized.setLength(16_000_001);
        }
        Path banners = Files.createDirectory(root.resolve("space-banners"));
        Path banner = Files.write(banners.resolve("tv.player.jpg"), new byte[]{3});
        PhotoLibrary gallery = new PhotoLibrary(context);
        String photo = gallery.newPhotoId();
        byte[] jpeg = {(byte)0xff, (byte)0xd8, (byte)0xff, 0};
        Files.write(gallery.file(photo).toPath(), jpeg);
        check(gallery.addPhoto(photo, "Original", PhotoLibrary.DEFAULT_ALBUM));

        check(!spaces.duplicate("Broken wallpaper"));
        checkFreshSlot(context, root);
        Files.write(phone, new byte[]{4});
        Files.delete(gallery.file(photo).toPath());
        check(!spaces.duplicate("Missing gallery JPEG"));
        checkFreshSlot(context, root);
        Files.write(gallery.file(photo).toPath(), jpeg);

        for (String store : Arrays.asList("lucent_photo_library_s1", "nocturne_ui_s1",
                "nocturne_layouts_s1", "nocturne_themes_s1", "lucent_spaces")) {
            context.getSharedPreferences(store, 0).failNextCommit();
            check(!spaces.duplicate("Failed commit"));
            check(!index.contains("spaces") && spaces.names().equals(Collections.singletonList("Home")));
            checkFreshSlot(context, root);
        }
        check(spaces.duplicate("Retry") && spaces.currentId() == 1);
        check(Arrays.equals(Files.readAllBytes(video), new byte[]{1}));
        check(Arrays.equals(Files.readAllBytes(wallpaper), new byte[]{2}));
        check(Arrays.equals(Files.readAllBytes(banner), new byte[]{3}));
        check(Arrays.equals(Files.readAllBytes(gallery.file(photo).toPath()), jpeg));
        check(Arrays.equals(Files.readAllBytes(new PhotoLibrary(context).file(photo).toPath()), jpeg));

        String previous = index.getString("spaces", "");
        String transfer = spaces.exportCurrent();
        index.failNextCommit();
        check(!spaces.importNew("Failed import", transfer));
        check(index.getString("spaces", "").equals(previous) && spaces.currentId() == 1);
        check(spaces.importNew("Retry import", transfer) && spaces.currentId() == 2);
    }

    private static void checkFreshSlot(Context context, Path root) {
        for (String name : Arrays.asList("motion-wall_s1.mp4", "lucent-wallpaper_s1.jpg",
                "phone-wallpaper_s1.jpg", "photo-library_s1", "space-banners_s1")) {
            check(!Files.exists(root.resolve(name)));
        }
        for (String store : Arrays.asList("nocturne_ui_s1", "nocturne_layouts_s1",
                "nocturne_themes_s1", "lucent_photo_library_s1")) {
            check(context.getSharedPreferences(store, 0).getAll().isEmpty());
        }
    }

    private static void portableDefaultDock() throws Exception {
        Context source = new Context();
        LocalSpaces sourceSpaces = new LocalSpaces(source);
        List<String> favorites = Arrays.asList("source.first", "hidden.app", "folder:Private Label",
                "source.second", "source.third", "source.fourth", "source.fifth", "source.sixth", "source.seventh");
        Profile profile = new Profile(source);
        profile.setList("favorites", favorites);
        profile.setList("hidden", Collections.singletonList("hidden.app"));
        List<String> expected = Arrays.asList("source.first", "source.second", "source.third",
                "source.fourth", "source.fifth", "source.sixth");
        String untouched = sourceSpaces.exportCurrent();
        Context destination = new Context();
        LocalSpaces targetSpaces = new LocalSpaces(destination);
        new Profile(destination).setList("favorites", Collections.singletonList("destination.only"));
        check(targetSpaces.importNew("Source dock", untouched));
        HomeLayouts.Layout dock = new HomeLayouts(destination).active();
        check(dock.customDock && dock.apps.equals(expected));
        check(new Profile(destination).list("favorites").equals(Collections.singletonList("destination.only")));

        HomeLayouts.Layout defaultLayout = new HomeLayouts.Layout();
        defaultLayout.apps.add("stale.entry");
        defaultLayout.modules.add("date");
        HomeLayouts.Layout exported = SpaceTransfer.read(sourceSpaces.exportCurrent(defaultLayout)).layout;
        check(exported.customDock && exported.apps.equals(expected));
        check(exported.modules.equals(Collections.singletonList("date")));
        check(!defaultLayout.customDock && defaultLayout.apps.equals(Collections.singletonList("stale.entry")));

        profile.setList("favorites", Collections.emptyList());
        check(targetSpaces.importNew("Empty source dock", sourceSpaces.exportCurrent()));
        HomeLayouts.Layout emptyDock = new HomeLayouts(destination).active();
        check(emptyDock.customDock && emptyDock.apps.isEmpty());
        check(new Profile(destination).list("favorites").equals(Collections.singletonList("destination.only")));
    }
}
