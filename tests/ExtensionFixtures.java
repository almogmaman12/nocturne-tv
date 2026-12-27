package com.almog.nocturnetv;

import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.ZonedDateTime;
import java.util.List;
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

    private static void searchPackages() throws Exception {
        JSONObject sample = file("launcher-search.horizon.json");
        ExtensionRegistry.Package provider = ExtensionRegistry.parse(sample.toString());
        rejects(new JSONObject(sample.toString()).put("minLauncherBuild", 40).toString());
        rejects(new JSONObject(sample.toString()).put("minLauncherBuild", ExtensionRegistry.ADAPTER_BUILD+1).toString());
        rejects(new JSONObject(sample.toString()).put("capability", "integrations.review").toString());
        for (Object destination : new Object[]{"https://server", "../gallery", "open-app", "serverStatus", true}) {
            JSONObject bad = new JSONObject(sample.toString());
            bad.getJSONObject("payload").getJSONArray("aliases").getJSONObject(0).put("destination", destination);
            rejects(bad.toString());
        }
        for (Object phrase : new Object[]{"", "    ", "\tNo", "https://host", "..\\file", "com.example.app",
                "abc\u202exyz", "abcdefghijklmnopqrstuvwxyzabcdefghijklmnopqrstuvwxyz", 42}) {
            JSONObject bad = new JSONObject(sample.toString());
            bad.getJSONObject("payload").getJSONArray("aliases").getJSONObject(0).put("phraseHe", phrase);
            rejects(bad.toString());
        }
        JSONObject bad = new JSONObject(sample.toString());
        bad.getJSONObject("payload").getJSONArray("aliases").getJSONObject(1).put("phrase", "SWÍTCH–ROOMS");
        rejects(bad.toString());
        bad = new JSONObject(sample.toString());
        bad.getJSONObject("payload").getJSONArray("aliases").getJSONObject(1).put("intent", "open");
        rejects(bad.toString());
        bad = new JSONObject(sample.toString());
        bad.getJSONObject("payload").put("url", "https://host");
        rejects(bad.toString());
        bad = new JSONObject(sample.toString());
        bad.getJSONObject("payload").put("aliases", new JSONArray());
        rejects(bad.toString());
        for (int i = 0; i < 13; i++) bad.getJSONObject("payload").getJSONArray("aliases").put(new JSONObject()
                .put("phrase", "Rooms " + i).put("phraseHe", "חדרים " + i).put("destination", "spaces"));
        rejects(bad.toString());

        Context context = new Context();
        ExtensionRegistry registry = new ExtensionRegistry(context);
        check(registry.install(provider));
        check(registry.searchAliases().isEmpty());
        check(!registry.isEnabled(provider.id, provider.version));
        check(registry.enable(provider.id, true));
        List<ExtensionRegistry.SearchAlias> aliases = registry.searchAliases();
        check(aliases.size() == ExtensionRegistry.Destination.values().length);
        for (int i = 0; i < aliases.size(); i++) {
            ExtensionRegistry.SearchAlias alias = aliases.get(i);
            check(alias.destination == ExtensionRegistry.Destination.values()[i]);
            check(alias.matches(alias.phrase(false)) && alias.matches(alias.phrase(true)));
        }
        ExtensionRegistry.SearchAlias alias = aliases.get(0);
        check(alias.phrase(true).equals("החלפת חדרים") && alias.phrase(false).equals("Switch rooms"));
        check(alias.matches("  ROOMS–SWÍTCH  ") && alias.matches("חֲדָרִים"));
        check(!alias.matches("") && !alias.matches(null) && !alias.matches("switch settings"));
        check(!alias.matches("switch חדרים"));
        check(registry.isEnabled(alias.sourceId, alias.sourceVersion));
        check(LocalProfiles.select(context, "Guest", true));
        check(!registry.isEnabled(alias.sourceId, alias.sourceVersion));
        check(new ExtensionRegistry(context).searchAliases().isEmpty());
        try { registry.searchAliases(); check(false); }
        catch (JSONException expected) { check(true); }
        check(LocalProfiles.select(context, "Home", false));
        check(registry.install(ExtensionRegistry.parse(sample.put("version", 2).toString())));
        check(!registry.isEnabled(alias.sourceId, alias.sourceVersion));
        check(registry.isEnabled(alias.sourceId, 2));
        check(registry.searchAliases().get(0).sourceVersion == 2);
        check(registry.enable(alias.sourceId, false) && registry.searchAliases().isEmpty());
        check(registry.enable(alias.sourceId, true) && registry.remove(alias.sourceId));
        check(registry.searchAliases().isEmpty() && !registry.isEnabled(alias.sourceId, 2));
    }

    private static void integrationPackages() throws Exception {
        JSONObject sample = file("integration-shortcuts.horizon.json");
        ExtensionRegistry.Package item = ExtensionRegistry.parse(sample.toString());
        rejects(new JSONObject(sample.toString()).put("minLauncherBuild", 40).toString());
        rejects(new JSONObject(sample.toString()).put("capability", "search.aliases").toString());
        for (Object operation : new Object[]{"app-launch", "network-request", "https://server", "password",
                " home-assistant", true, new JSONObject().put("operation", "server-status").put("token", "hidden")}) {
            JSONObject bad = new JSONObject(sample.toString());
            bad.getJSONObject("payload").put("operations", new JSONArray().put(operation));
            rejects(bad.toString());
        }
        JSONObject bad = new JSONObject(sample.toString());
        bad.getJSONObject("payload").put("endpoint", "https://host");
        rejects(bad.toString());
        bad = new JSONObject(sample.toString());
        bad.getJSONObject("payload").put("operations", new JSONArray());
        rejects(bad.toString());
        bad.getJSONObject("payload").put("operations", new JSONArray().put("music").put("music"));
        rejects(bad.toString());

        ExtensionRegistry registry = new ExtensionRegistry(new Context());
        check(registry.install(item));
        try { ExtensionRegistry.integrationShortcuts(registry.list().get(0)); check(false); }
        catch (JSONException expected) { check(true); }
        check(registry.enable(item.id, true));
        List<ExtensionRegistry.IntegrationOperation> operations = ExtensionRegistry.integrationShortcuts(registry.list().get(0));
        check(operations.equals(java.util.Arrays.asList(ExtensionRegistry.IntegrationOperation.values())));
        check(registry.searchAliases().isEmpty());
    }

    private static void routineConditions() throws Exception {
        JSONObject sample = file("quiet-night.horizon.json");
        ExtensionRegistry.Package conditioned = ExtensionRegistry.parse(sample.toString());
        rejects(new JSONObject(sample.toString()).put("minLauncherBuild", 40).toString());
        for (Object conditions : new Object[]{new JSONObject(), new JSONArray(), JSONObject.NULL,
                new JSONObject().put("network", true), new JSONObject().put("network", "ssid"),
                new JSONObject().put("playback", 1), new JSONObject().put("playback", "any"),
                new JSONObject().put("network", "available").put("schedule", "daily")}) {
            JSONObject bad = new JSONObject(sample.toString());
            bad.getJSONObject("payload").put("conditions", conditions);
            rejects(bad.toString());
        }
        Context context = new Context();
        ExtensionRegistry registry = new ExtensionRegistry(context);
        check(registry.install(conditioned) && registry.enable(conditioned.id, true));
        RoutineEngine.Rule draft = ExtensionRegistry.routineTemplate(registry.list().get(0), false);
        RoutineEngine engine = new RoutineEngine(context);
        check(draft.manual && !draft.enabled && draft.name.equals(conditioned.name));
        check(!draft.hasWindow() && draft.returnedFrom.isEmpty() && draft.spaceId == -1);
        check(draft.network == 1 && draft.playback == 2 && engine.rules().isEmpty());
        check(engine.save(draft));
        ZonedDateTime now = ZonedDateTime.parse("2026-12-20T20:00+02:00");
        RoutineEngine.Snapshot idle = new RoutineEngine.Snapshot(now, 0, false, true);
        RoutineEngine.Snapshot offline = new RoutineEngine.Snapshot(now, 0, false, false);
        RoutineEngine.Snapshot playing = new RoutineEngine.Snapshot(now, 0, true, true);
        RoutineEngine.Snapshot unknown = new RoutineEngine.Snapshot(now, 0, false, true, false, false);
        java.util.List<String> applied = new java.util.ArrayList<>();
        RoutineEngine.Applier apply = (action, value) -> applied.add(value);
        check(engine.run(draft.id, idle, apply) == RoutineEngine.Result.BLOCKED);
        draft.enabled = true;
        check(engine.save(draft));
        check(engine.evaluate(idle, apply) == RoutineEngine.Result.NONE);
        check(engine.run(draft.id, offline, apply) == RoutineEngine.Result.BLOCKED);
        check(engine.run(draft.id, playing, apply) == RoutineEngine.Result.BLOCKED);
        check(engine.run(draft.id, unknown, apply) == RoutineEngine.Result.BLOCKED && applied.isEmpty());
        check(engine.run(draft.id, idle, apply) == RoutineEngine.Result.APPLIED);
        check(applied.equals(java.util.Arrays.asList("obsidian", "black")));

        sample.put("version", 2).getJSONObject("payload").put("conditions", new JSONObject().put("network", "unavailable"));
        check(registry.install(ExtensionRegistry.parse(sample.toString())));
        RoutineEngine.Rule offlineDraft = ExtensionRegistry.routineTemplate(registry.list().get(0), true);
        check(offlineDraft.network == 2 && offlineDraft.playback == 0 && !offlineDraft.enabled && offlineDraft.manual);
        sample.put("version", 3).getJSONObject("payload").put("conditions", new JSONObject().put("playback", "playing"));
        check(registry.install(ExtensionRegistry.parse(sample.toString())));
        RoutineEngine.Rule playbackDraft = ExtensionRegistry.routineTemplate(registry.list().get(0), true);
        check(playbackDraft.network == 0 && playbackDraft.playback == 1 && !playbackDraft.enabled && playbackDraft.manual);
        check(registry.remove(conditioned.id) && engine.rules().size() == 1);
    }

    private static JSONObject registryRow(JSONObject manifest, Object enabled) throws JSONException {
        return new JSONObject().put("manifest", manifest).put("enabled", enabled);
    }

    private static android.content.SharedPreferences extensionPreferences(Context context) {
        return context.getSharedPreferences("horizon_extensions", 0);
    }

    private static void repairPackages() throws Exception {
        Context context = new Context();
        ExtensionRegistry registry = new ExtensionRegistry(context);
        android.content.SharedPreferences prefs = extensionPreferences(context);
        JSONObject theme = file("twilight.horizon.json");
        JSONObject search = file("launcher-search.horizon.json");
        JSONObject update = file("updates/twilight-v2.horizon.json");
        JSONObject duplicate = file("quiet-clock.horizon.json");
        String mixed = "[" + registryRow(update, true).put("previous", theme)
                + "," + registryRow(search, true).put("previous", false)
                + ",{broken:true}," + registryRow(file("daily-dashboard.horizon.json"), "true")
                + "," + registryRow(duplicate, true) + "," + registryRow(duplicate, false) + "]";
        prefs.edit().putString("registry", mixed).commit();

        ExtensionRegistry.Diagnostics reviewed = registry.diagnostics();
        check(reviewed.damaged && reviewed.repairAvailable && !reviewed.usesSnapshot && reviewed.snapshotCount == -1);
        check(reviewed.retainedCount == 2 && reviewed.invalidRows == 4 && reviewed.invalidRollbacks == 1);
        check(mixed.equals(prefs.getString("registry", "")) && !prefs.contains("unreadable_registry"));
        check(!registry.isEnabled(update.getString("id"), 2));
        try { registry.list(); check(false); } catch (JSONException expected) { check(true); }
        try { registry.searchAliases(); check(false); } catch (JSONException expected) { check(true); }
        try { registry.enable(update.getString("id"), false); check(false); } catch (JSONException expected) { check(true); }
        check(!new ExtensionRegistry(context).repair(reviewed));
        prefs.edit().putString("registry", mixed + " ").commit();
        check(!registry.repair(reviewed) && !prefs.contains("unreadable_registry"));
        prefs.edit().putString("registry", mixed).commit();
        check(LocalProfiles.select(context, "Guest", true));
        check(!registry.repair(reviewed));
        check(LocalProfiles.select(context, "Home", false));
        check(registry.repair(reviewed));
        check(mixed.equals(prefs.getString("unreadable_registry", "")));
        List<ExtensionRegistry.Package> repaired = registry.list();
        check(repaired.size() == 2 && repaired.get(0).enabled && repaired.get(0).previousVersion() == 1);
        check(repaired.get(1).enabled && repaired.get(1).previousVersion() == 0);
        check(!registry.searchAliases().isEmpty());
        check(!registry.diagnostics().damaged && !registry.repair(reviewed));

        String snapshot = prefs.getString("registry", "");
        prefs.edit().putString("previous_registry", snapshot).putInt("registry", 27).commit();
        reviewed = registry.diagnostics();
        check(reviewed.damaged && reviewed.repairAvailable && reviewed.usesSnapshot);
        check(reviewed.snapshotCount == 2 && reviewed.retainedCount == 2 && registry.repair(reviewed));
        check("27".equals(prefs.getString("unreadable_registry_2", "")));
        check("Integer".equals(prefs.getString("unreadable_registry_2_type", "")));
        check(snapshot.equals(prefs.getString("previous_registry", "")));
        check(registry.list().size() == 2 && !registry.list().get(0).enabled && !registry.list().get(1).enabled);
        check(registry.searchAliases().isEmpty());

        String oversized = new String(new char[550_000]).replace('\0', ' ') + snapshot;
        prefs.edit().putString("registry", oversized).commit();
        reviewed = registry.diagnostics();
        check(reviewed.repairAvailable && !reviewed.usesSnapshot && reviewed.retainedCount == 2);
        check(registry.repair(reviewed) && oversized.equals(prefs.getString("unreadable_registry_3", "")));
        check(registry.list().get(0).enabled && registry.list().get(1).enabled);

        String tooLarge = new String(new char[1_080_000]).replace('\0', ' ');
        prefs.edit().putString("registry", tooLarge).commit();
        reviewed = registry.diagnostics();
        check(reviewed.originalTooLarge && !reviewed.repairAvailable && !registry.repair(reviewed));
        check(tooLarge.equals(prefs.getString("registry", "")));

        prefs.edit().putString("registry", "broken fourth").commit();
        check(registry.repair(registry.diagnostics()));
        prefs.edit().putString("registry", "broken fifth").commit();
        reviewed = registry.diagnostics();
        check(reviewed.archiveLimitReached && !reviewed.repairAvailable && !registry.repair(reviewed));
        check("broken fifth".equals(prefs.getString("registry", "")));
        prefs.edit().putString("registry", mixed).commit();
        check(registry.repair(registry.diagnostics()));
        check(mixed.equals(prefs.getString("unreadable_registry", "")));
        check("broken fourth".equals(prefs.getString("unreadable_registry_4", "")));

        Context empty = new Context();
        ExtensionRegistry emptyRegistry = new ExtensionRegistry(empty);
        prefs = extensionPreferences(empty);
        prefs.edit().putBoolean("previous_registry", true).putString("registry", "{}").commit();
        reviewed = emptyRegistry.diagnostics();
        check(reviewed.damaged && reviewed.repairAvailable && !reviewed.usesSnapshot && reviewed.snapshotCount == -1);
        check(emptyRegistry.repair(reviewed) && emptyRegistry.list().isEmpty());
        check("{}".equals(prefs.getString("unreadable_registry", "")) && prefs.getBoolean("previous_registry", false));

        JSONArray overCapacity = new JSONArray();
        for (int i = 0; i <= ExtensionRegistry.MAX_PACKAGES; i++)
            overCapacity.put(registryRow(new JSONObject(theme.toString()).put("id", "sample.package" + i), false));
        prefs.edit().putString("registry", overCapacity.toString()).commit();
        reviewed = emptyRegistry.diagnostics();
        check(reviewed.retainedCount == ExtensionRegistry.MAX_PACKAGES && reviewed.invalidRows == 1);
        check(emptyRegistry.repair(reviewed) && emptyRegistry.list().size() == ExtensionRegistry.MAX_PACKAGES);
        check(overCapacity.toString().equals(prefs.getString("unreadable_registry_2", "")));
    }


    public static void main(String[] args) throws Exception {
        Context c = new Context();
        ExtensionRegistry registry = new ExtensionRegistry(c);
        check(registry.list().isEmpty());
        String[] filenames = {"twilight.horizon.json", "quiet-clock.horizon.json", "daily-dashboard.horizon.json",
                "cinema-space.horizon.json", "lakeside-light.horizon.json", "everyday-controls.horizon.json", "evening-scene.horizon.json",
                "launcher-search.horizon.json", "integration-shortcuts.horizon.json", "quiet-night.horizon.json","afterglow.horizon.json"};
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
        rejects("{\"version\":7," + theme.substring(1));
        rejects("{\"ver\\u0073ion\":7," + theme.substring(1));
        rejects(theme.substring(0, theme.length() - 1) + ",}");
        rejects(theme.replace("\"schema\":1", "\"schema\":01"));
        rejects(theme.replace("\"schema\":1", "\"schema\":+1"));
        rejects(theme.replace("\"schema\":1", "\"schema\":1.0"));
        rejects(theme.replace("\"schema\":1", "\"schema\":1e0"));
        rejects(theme.replace("\"schema\":1", "schema:1"));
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
        check(maintained.recover());
        check(persisted.getString("unreadable_registry", "").equals("bad original"));
        check(persisted.getString("unreadable_registry_2", "").equals("bad again"));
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
        check(draft.network == 0 && draft.playback == 0);
        check(new RoutineEngine(templateContext).rules().isEmpty());

        Context corrupt = new Context();
        corrupt.getSharedPreferences("horizon_extensions", 0).edit().putString("registry", "bad").commit();
        try { new ExtensionRegistry(corrupt).install(ExtensionRegistry.parse(theme)); check(false); }
        catch (JSONException expected) { check(true); }
        check(corrupt.getSharedPreferences("horizon_extensions", 0).getString("registry", "").equals("bad"));
        repairPackages();
        searchPackages();
        integrationPackages();
        routineConditions();
        System.out.println("Extension fixtures passed (" + checks + " checks)");
    }
}
