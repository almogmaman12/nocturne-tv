package com.almog.nocturnetv;

import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class ExtensionFixtures {
    private static int checks;

    private static void check(boolean value) {
        if (!value) throw new AssertionError("Extension check failed at " + (checks + 1));
        checks++;
    }

    private static void rejects(String value) throws Exception {
        try { ExtensionRegistry.parse(value); }
        catch (JSONException expected) { check(true); return; }
        throw new AssertionError("Accepted invalid extension");
    }

    private static JSONObject file(String name) throws Exception {
        return new JSONObject(new String(Files.readAllBytes(Paths.get("examples", name)), StandardCharsets.UTF_8));
    }

    public static void main(String[] args) throws Exception {
        Context c = new Context();
        ExtensionRegistry registry = new ExtensionRegistry(c);
        check(registry.list().isEmpty());
        String[] filenames = {"twilight.horizon.json", "quiet-clock.horizon.json", "daily-dashboard.horizon.json",
                "cinema-space.horizon.json", "lakeside-light.horizon.json", "everyday-controls.horizon.json", "evening-scene.horizon.json"};
        for (int i = 0; i < filenames.length; i++) {
            ExtensionRegistry.Package external = ExtensionRegistry.parse(file(filenames[i]).toString());
            ExtensionRegistry.Package bundled = ExtensionExamples.all().get(i);
            check(external.id.equals(bundled.id));
            check(external.payload.toString().equals(bundled.payload.toString()));
            check(!external.enabled);
            check(registry.install(external));
            check(!registry.install(external));
        }
        check(registry.list().size() == filenames.length);
        String id = "sample.twilight";
        check(registry.enable(id, true));
        check(new ExtensionRegistry(c).list().get(0).enabled);
        JSONObject update = file(filenames[0]).put("version", 2);
        check(registry.install(ExtensionRegistry.parse(update.toString())));
        check(registry.list().get(0).enabled);
        check(registry.list().get(0).version == 2);
        check(!registry.install(ExtensionRegistry.parse(file(filenames[1]).put("id", id).put("version", 3).toString())));
        check(registry.enable(id, false));
        check(!registry.list().get(0).enabled);
        check(LocalProfiles.select(c, "Guest", true));
        check(new ExtensionRegistry(c).list().isEmpty());
        check(LocalProfiles.select(c, "Home", false));
        check(new ExtensionRegistry(c).list().size() == filenames.length);
        check(registry.remove(id));
        check(registry.list().size() == filenames.length - 1);
        check(!registry.remove(id));

        String theme = file(filenames[0]).toString();
        rejects(new JSONObject(theme).put("schema", 2).toString());
        rejects(new JSONObject(theme).put("minLauncherBuild", 10000).toString());
        rejects(new JSONObject(theme).put("version", "2").toString());
        rejects(new JSONObject(theme).put("url", "https://example.invalid").toString());
        rejects(new JSONObject(theme).put("id", "../sample").toString());
        rejects(new JSONObject(theme).put("capability", "network.fetch").toString());
        rejects(new JSONObject(theme).put("name", "hidden\u202e").toString());
        rejects(new JSONObject(theme).put("payload", new JSONObject().put("wallpaper", "phone")).toString());
        rejects(new JSONObject(theme).put("payload", new JSONObject().put("motion", "slow")).toString());
        rejects(new JSONObject(theme).put("payload", new JSONObject().put("wallpaper", "../../image")).toString());
        rejects(new JSONObject(theme).put("payload", new JSONObject().put("script", "run")).toString());
        rejects(theme + "{}");
        rejects(theme + "\u0000");
        rejects(new String(new char[20_000]).replace('\0', ' '));
        rejects("[[[[[[[[[[[[[[]]]]]]]]]]]]]]");
        JSONObject widgets = file(filenames[2]);
        widgets.getJSONObject("payload").getJSONObject("cells").put("system", "0,1,8,4");
        rejects(widgets.toString());
        widgets = file(filenames[2]);
        widgets.getJSONObject("payload").put("modules", new JSONArray().put("weather").put("weather").put("system"));
        rejects(widgets.toString());
        widgets = file(filenames[2]);
        widgets.getJSONObject("payload").getJSONObject("cells").put("system", "19,1,6,4");
        rejects(widgets.toString());

        JSONObject space = file(filenames[3]);
        rejects(new JSONObject(space.toString()).put("minLauncherBuild", 32).toString());
        rejects(new JSONObject(space.toString()).put("capability", "appearance.apply").toString());
        rejects(new JSONObject(space.toString()).put("payload", new JSONObject().put("preset", "unknown")).toString());
        rejects(new JSONObject(space.toString()).put("payload", new JSONObject().put("preset", "CINEMA")
                .put("script", "import")).toString());
        JSONObject walls = file(filenames[4]);
        rejects(new JSONObject(walls.toString()).put("payload", new JSONObject()
                .put("wallpapers", new JSONArray().put("phone"))).toString());
        rejects(new JSONObject(walls.toString()).put("payload", new JSONObject()
                .put("wallpapers", new JSONArray().put("aurora").put("aurora"))).toString());
        rejects(new JSONObject(walls.toString()).put("payload", new JSONObject()
                .put("wallpapers", new JSONArray().put("dusk")).put("light", "https://invalid.example")).toString());
        walls.getJSONObject("payload").remove("light");
        check(ExtensionRegistry.parse(walls.toString()).payload.getString("light").equals("off"));
        JSONObject tiles = file(filenames[5]);
        for (String invalid : new String[]{"dream", "android", "power", "launch"}) {
            rejects(new JSONObject(tiles.toString()).put("payload", new JSONObject()
                    .put("tiles", new JSONArray().put(invalid))).toString());
        }
        rejects(new JSONObject(tiles.toString()).put("payload", new JSONObject()
                .put("tiles", new JSONArray().put("wifi")).put("wide", new JSONArray().put("ambient"))).toString());
        rejects(new JSONObject(tiles.toString()).put("payload", new JSONObject()
                .put("tiles", new JSONArray().put("wifi").put("wifi"))).toString());
        tiles.getJSONObject("payload").remove("wide");
        check(ExtensionRegistry.parse(tiles.toString()).payload.getJSONArray("wide").length() == 0);
        check(ExtensionRegistry.parse(tiles.toString()).payload.getJSONArray("tiles").getString(1).equals("audio"));

        Context maintenance = new Context();
        ExtensionRegistry maintained = new ExtensionRegistry(maintenance);
        ExtensionRegistry.Package first = ExtensionRegistry.parse(theme);
        ExtensionRegistry.Package bundledUpdate = ExtensionExamples.updateFor(first);
        ExtensionRegistry.Package externalUpdate = ExtensionRegistry.parse(file("updates/twilight-v2.horizon.json").toString());
        check(bundledUpdate.id.equals(externalUpdate.id) && bundledUpdate.version == externalUpdate.version);
        check(bundledUpdate.minLauncherBuild == 35 && externalUpdate.minLauncherBuild == 35);
        check(bundledUpdate.payload.toString().equals(externalUpdate.payload.toString()));
        check(ExtensionExamples.updateFor(bundledUpdate) == null);
        check(maintained.recoveryCount() == -1);
        check(maintained.install(first));
        check(maintained.enable(first.id, true));
        check(maintained.install(bundledUpdate));
        check(maintained.list().get(0).previousVersion() == 1);
        check(maintained.recoveryCount() == 1);
        check(!maintained.recover());
        check(maintained.enable(first.id, false));
        check(!maintained.rollback(first.id, 1));
        check(maintained.rollback(first.id, 2));
        ExtensionRegistry.Package rolledBack = maintained.list().get(0);
        check(rolledBack.version == 1 && rolledBack.previousVersion() == 0 && !rolledBack.enabled);
        check(rolledBack.payload.getString("wallpaper").equals("dusk"));
        check(!maintained.rollback(first.id, 1));
        check(maintained.install(externalUpdate));
        check(LocalProfiles.select(maintenance, "Guest", true));
        check(maintained.recoveryCount() == -1);
        check(!maintained.recover());
        try { maintained.remove(first.id); check(false); }
        catch (JSONException expected) { check(true); }
        check(LocalProfiles.select(maintenance, "Home", false));
        android.content.SharedPreferences persisted = maintenance.getSharedPreferences("horizon_extensions", 0);
        String latest = persisted.getString("registry", "");
        persisted.edit().putString("registry", "bad original").commit();
        check(maintained.recoveryCount() == 1 && maintained.recover());
        check(maintained.list().get(0).version == 1);
        check(persisted.getString("unreadable_registry", "").equals("bad original"));
        persisted.edit().putString("registry", "bad again").commit();
        check(!maintained.recover());
        check(persisted.getString("registry", "").equals("bad again"));
        JSONArray tampered = new JSONArray(latest);
        tampered.getJSONObject(0).getJSONObject("previous").put("id", "sample.other");
        persisted.edit().putString("registry", tampered.toString()).commit();
        try { maintained.list(); check(false); }
        catch (JSONException expected) { check(true); }

        JSONObject template = file("evening-scene.horizon.json");
        rejects(new JSONObject(template.toString()).put("minLauncherBuild", 38).toString());
        for (String action : new String[]{"app", "space", "network", "power"}) {
            JSONObject bad = new JSONObject(template.toString());
            bad.getJSONObject("payload").getJSONArray("steps").getJSONObject(0).put("action", action);
            rejects(bad.toString());
        }
        JSONObject bad = new JSONObject(template.toString());
        bad.getJSONObject("payload").getJSONArray("steps").getJSONObject(0).put("value", "stillwater");
        rejects(bad.toString());
        bad = new JSONObject(template.toString());
        bad.getJSONObject("payload").put("schedule", "daily");
        rejects(bad.toString());
        bad = new JSONObject(template.toString());
        bad.getJSONObject("payload").getJSONArray("steps").getJSONObject(1)
                .put("action", "wallpaper").put("value", "porcelain");
        rejects(bad.toString());
        JSONObject photoPreset = file("quiet-clock.horizon.json");
        photoPreset.getJSONObject("payload").put("style", "photos");
        rejects(photoPreset.toString());
        check("photos".equals(ExtensionRegistry.parse(photoPreset.put("minLauncherBuild", 38).toString())
                .payload.getString("style")));
        Context templateContext = new Context();
        ExtensionRegistry templates = new ExtensionRegistry(templateContext);
        ExtensionRegistry.Package routine = ExtensionRegistry.parse(template.toString());
        check(templates.install(routine));
        try { ExtensionRegistry.routineTemplate(templates.list().get(0), false); check(false); }
        catch (JSONException expected) { check(true); }
        check(templates.enable(routine.id, true));
        RoutineEngine.Rule draft = ExtensionRegistry.routineTemplate(templates.list().get(0), true);
        check(!draft.enabled && draft.manual && draft.name.equals(routine.nameHe));
        check(draft.steps().size() == 2 && draft.steps().get(0).action == RoutineEngine.Action.WALLPAPER
                && draft.steps().get(0).value.equals("dusk") && draft.steps().get(1).action == RoutineEngine.Action.AMBIENT);
        check(!draft.id.equals(ExtensionRegistry.routineTemplate(templates.list().get(0), false).id));
        check(new RoutineEngine(templateContext).rules().isEmpty());

        Context corrupt = new Context();
        corrupt.getSharedPreferences("horizon_extensions", 0).edit().putString("registry", "bad").commit();
        try { new ExtensionRegistry(corrupt).install(ExtensionRegistry.parse(theme)); check(false); }
        catch (JSONException expected) { check(true); }
        check(corrupt.getSharedPreferences("horizon_extensions", 0).getString("registry", "").equals("bad"));
        System.out.println("Extension fixtures passed (" + checks + " checks)");
    }
}
