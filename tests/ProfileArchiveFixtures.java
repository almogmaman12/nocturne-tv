package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.zip.CRC32;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class ProfileArchiveFixtures {
    private static int checks;

    private interface Operation { void run() throws Exception; }
    private interface Mutation { void edit(JSONObject archive) throws Exception; }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Profile archive check " + (checks + 1) + " failed");
        checks++;
    }

    private static void rejected(Operation action) throws Exception {
        try { action.run(); }
        catch (IOException | JSONException expected) { checks++; return; }
        throw new AssertionError("Profile archive check " + (checks + 1) + " accepted invalid data");
    }

    private static SharedPreferences prefs(Context context, String name) { return context.getSharedPreferences(name, 0); }
    private static byte[] bytes(String value) { return value.getBytes(StandardCharsets.UTF_8); }

    private static JSONObject envelope(byte[] raw) throws JSONException {
        return new JSONObject(new String(raw, StandardCharsets.UTF_8));
    }

    private static JSONObject payload(byte[] raw) throws JSONException {
        return new JSONObject(envelope(raw).getString("payload"));
    }

    private static byte[] edited(byte[] raw, Mutation mutation) throws Exception {
        JSONObject payload = payload(raw);
        mutation.edit(payload);
        return withPayload(raw, payload.toString());
    }

    private static byte[] withPayload(byte[] raw, String text) throws Exception {
        CRC32 crc = new CRC32();
        crc.update(bytes(text));
        return bytes(envelope(raw).put("payload", text).put("crc32", Long.toHexString(crc.getValue())).toString());
    }

    private static JSONObject space(JSONObject archive, int i) throws JSONException {
        return archive.getJSONArray("spaces").getJSONObject(i);
    }

    public static void main(String[] args) throws Exception {
        Context context = new Context();
        check(LocalProfiles.select(context, "Living Room", true));
        Profile home = new Profile(context);
        home.set("theme", "mint");
        home.set("lucentLibraryOrder","newest");
        home.set("dimmingLevel", "130");
        home.set("unknown", "private-setting");
        home.set("jellyfinToken", "private-token");
        home.set("recents", new JSONArray().put("private.history"));
        home.set("wallpaper", "phone");
        home.set("appName.tv.player", "Player");
        home.setList("favorites", Arrays.asList("tv.player", "tv.game"));
        home.setList("rowOrder", Arrays.asList("category:Movies", "module:network", "favorites"));
        home.set("moduleSize.category:Movies", "large");
        home.set("preset", "zenith");
        check(home.addCategory("Movies"));
        home.categoryMembership("Movies", "tv.player", true);
        home.set(AppFolders.DETAILS, new JSONObject().put("Movies",
                new JSONObject().put("art", "01234567890123456789012345678901").put("color", "2")
                        .put("smart","kind:MUSIC").put("icon","♫").put("appearance","poster").put("pinned","yes")));
        HomeLayouts.Layout layout = new HomeLayouts.Layout();
        layout.apps.addAll(Arrays.asList("folder:Movies", "tv.game"));
        layout.modules.addAll(Arrays.asList("clock", "text"));
        layout.stacks.put("clock", Arrays.asList("weather", "date"));
        layout.titles.put("clock", "Local time");
        layout.note = "private-widget-note";
        HomeLayouts layouts = new HomeLayouts(context);
        check(layouts.save("Evening", layout, false));
        check(layouts.save("Morning", layout, false));
        LucentThemes themes = new LucentThemes(context);
        check(themes.save("Mint", new JSONObject().put("theme", "mint").put("lucentType", "serif")));
        LocalSpaces spaces = new LocalSpaces(context);
        check(spaces.duplicate("Archived Space"));
        new Profile(context).set("theme", "amber");
        check(spaces.archiveCurrent());
        check(spaces.duplicate("Game Space"));
        new Profile(context).set("theme", "violet");
        RoutineEngine.Rule routine = new RoutineEngine.Rule();
        routine.enabled = true;
        routine.name = "Schedule game";
        routine.manual = false;
        routine.spaceId = 2;
        routine.action = RoutineEngine.Action.SPACE;
        routine.value = "0";
        RoutineEngine engine = new RoutineEngine(context);
        check(engine.save(routine));
        prefs(context, "lucent_companion_trust_p1").edit().putString("session", "private-device").commit();
        prefs(context, "horizon_extensions_p1").edit().putString("url", "https://secret.invalid").commit();
        prefs(context, "nocturne_home_assistant_p1").edit().putString("token", "private-credential").commit();
        Map<String, ?> originalHome = prefs(context, "nocturne_ui_p1").getAll();
        Map<String, ?> originalRoutines = prefs(context, "lucent_routines_p1").getAll();

        byte[] raw = ProfileArchive.exportCurrent(context);
        check(Arrays.equals(raw, ProfileArchive.read(new ByteArrayInputStream(raw))));
        ProfileArchive.Preview preview = ProfileArchive.inspect(raw);
        check("Living Room".equals(preview.sourceName));
        check(preview.spaceCount == 2 && preview.archivedCount == 1 && preview.routineCount == 1);
        String portable = envelope(raw).getString("payload");
        for (String forbidden : Arrays.asList("private-", "secret.invalid", "private.history",
                "01234567890123456789012345678901", "\"phone\"", "\"enabled\":true")) {
            check(!portable.contains(forbidden));
        }
        check("Game Space".equals(spaces.current()));
        check(LocalProfiles.names(context).equals(Arrays.asList("Home", "Living Room")));

        rejected(() -> ProfileArchive.inspect(bytes(envelope(raw).put("schema", 2).toString())));
        rejected(() -> ProfileArchive.inspect(bytes(envelope(raw).put("schema", "1").toString())));
        rejected(() -> ProfileArchive.inspect(bytes(envelope(raw).put("payload", portable.replace("Living", "Dining")).toString())));
        rejected(() -> ProfileArchive.inspect(bytes("{\"schema\":1," +
                new String(raw, StandardCharsets.UTF_8).substring(1))));
        rejected(() -> ProfileArchive.inspect(bytes(new String(raw, StandardCharsets.UTF_8) + "false")));
        rejected(() -> ProfileArchive.inspect(Arrays.copyOf(raw, raw.length - 1)));
        rejected(() -> ProfileArchive.inspect(new byte[]{(byte) 0xff}));
        rejected(() -> ProfileArchive.inspect(new byte[ProfileArchive.MAX_BYTES + 1]));
        rejected(() -> ProfileArchive.read(new ByteArrayInputStream(new byte[ProfileArchive.MAX_BYTES + 1])));
        rejected(() -> ProfileArchive.inspect(withPayload(raw, "{\"nest\":" + String.join("", Collections.nCopies(20, "["))
                + "0" + String.join("", Collections.nCopies(20, "]")) + "}")));
        rejected(() -> ProfileArchive.inspect(withPayload(raw, portable.replace("\"name\":", "'name':"))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> a.put("activeSpace", 1))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> space(a, 1).put("id", 0))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> space(a, 1).put("name", "https://bad.invalid"))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> space(a, 1).getJSONObject("settings").put("token", "secret"))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> space(a, 0).getJSONObject("themes")
                .getJSONObject("Mint").put("wallpaper", "https://bad.invalid"))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> a.getJSONArray("routines").getJSONObject(0).put("enabled", true))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> a.getJSONArray("routines").getJSONObject(0).put("value", "64"))));
        rejected(() -> ProfileArchive.inspect(edited(raw, a -> {
            JSONArray list = new JSONArray();
            for (int i = 0; i < 513; i++) list.put("tv.app" + i);
            space(a, 0).getJSONObject("settings").put("hidden", list);
        })));
        rejected(() -> ProfileArchive.importAsNew(context, raw, "living room"));
        rejected(() -> ProfileArchive.importAsNew(context, raw, "https://invalid.test"));
        check(prefs(context, "nocturne_ui_p1").getAll().equals(originalHome));

        Context orphan = new Context();
        prefs(orphan, "nocturne_home_assistant_p1").edit().putString("token", "orphan").commit();
        check(ProfileArchive.importAsNew(orphan, raw, "Copy") == 2);
        check(LocalProfiles.select(orphan,"Copy",false));
        check(LocalProfiles.suffix(orphan).equals("_p2"));
        check(prefs(orphan, "nocturne_home_assistant_p1").getString("token", "").equals("orphan"));
        Context disk = new Context();
        Path dir = Files.createDirectories(disk.getFilesDir().toPath());
        Path orphanFile = Files.write(dir.resolve("profile-copy_p1-previous.json"), new byte[]{42});
        try {
            check(ProfileArchive.importAsNew(disk, raw, "Copy") == 2);
            check(Files.readAllBytes(orphanFile)[0] == 42);
        } finally {
            Files.delete(orphanFile);
            Files.delete(dir);
        }

        SharedPreferences destination = prefs(context, "nocturne_themes_p2_s2");
        destination.failNextCommit();
        rejected(() -> ProfileArchive.importAsNew(context, raw, "Restored"));
        check(LocalProfiles.names(context).size() == 2);
        check(prefs(context, "nocturne_ui_p2").getAll().isEmpty());
        check(prefs(context, "nocturne_themes_p2_s2").getAll().isEmpty());
        prefs(context, "lucent_local_profiles").failNextCommit();
        rejected(() -> ProfileArchive.importAsNew(context, raw, "Restored"));
        check(LocalProfiles.names(context).size() == 2);
        check(prefs(context, "lucent_routines_p2").getAll().isEmpty());

        check(ProfileArchive.importAsNew(context, raw, "Restored") == 2);
        check(LocalProfiles.current(context).equals("Living Room"));
        check(new LocalSpaces(context).current().equals("Game Space"));
        check(prefs(context, "nocturne_ui_p1").getAll().equals(originalHome));
        check(prefs(context, "lucent_routines_p1").getAll().equals(originalRoutines));
        check(prefs(context, "lucent_companion_trust_p2").getAll().isEmpty());
        check(prefs(context, "horizon_extensions_p2").getAll().isEmpty());
        check(prefs(context, "nocturne_home_assistant_p2").getAll().isEmpty());
        check(LocalProfiles.select(context, "Restored", false));
        LocalSpaces restored = new LocalSpaces(context);
        check(restored.current().equals("Game Space"));
        check(new Profile(context).get("theme", "").equals("violet"));
        check(restored.archivedNames().equals(Collections.singletonList("Archived Space")));
        check(restored.select("Home"));
        check(new Profile(context).categoryApps("Movies").equals(Collections.singletonList("tv.player")));
        check(new Profile(context).get("appName.tv.player", "").equals("Player"));
        check(new Profile(context).get("preset", "").equals("zenith"));
        check(new Profile(context).get("moduleSize.category:Movies", "").equals("large"));
        check(new Profile(context).list("rowOrder").equals(Arrays.asList("category:Movies", "module:network", "favorites")));
        check(new Profile(context).folderDetail("Movies", "color").equals("2"));
        check(new Profile(context).folderDetail("Movies","smart").equals("kind:MUSIC"));
        check(new Profile(context).folderDetail("Movies","appearance").equals("poster"));
        check(new Profile(context).folderDetail("Movies","pinned").equals("yes"));
        check(new Profile(context).folderDetail("Movies","icon").equals("♫"));
        check(new Profile(context).get("lucentLibraryOrder","").equals("newest"));
        check(new HomeLayouts(context).names().containsAll(Arrays.asList("Evening", "Morning")));
        HomeLayouts.Layout restoredLayout = new HomeLayouts(context).active();
        check(restoredLayout.stacks.get("clock").equals(Arrays.asList("weather", "date")));
        check(restoredLayout.apps.equals(Arrays.asList("folder:Movies", "tv.game")));
        check(restoredLayout.titles.get("clock").equals("Local time"));
        check(new LucentThemes(context).get("Mint").getString("lucentType").equals("serif"));
        check(restored.restore("Archived Space"));
        check(restored.select("Archived Space"));
        check(new Profile(context).get("theme", "").equals("amber"));
        RoutineEngine restoredEngine = new RoutineEngine(context);
        check(restoredEngine.available() && restoredEngine.rules().size() == 1);
        check(!restoredEngine.rules().get(0).enabled && restoredEngine.history().isEmpty());
        System.out.println("Profile archive fixtures passed: " + checks + " checks");
    }
}
