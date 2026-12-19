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
        String[] filenames = {"twilight.horizon.json", "quiet-clock.horizon.json", "daily-dashboard.horizon.json"};
        for (int i = 0; i < filenames.length; i++) {
            ExtensionRegistry.Package external = ExtensionRegistry.parse(file(filenames[i]).toString());
            ExtensionRegistry.Package bundled = ExtensionExamples.all().get(i);
            check(external.id.equals(bundled.id));
            check(external.payload.toString().equals(bundled.payload.toString()));
            check(!external.enabled);
            check(registry.install(external));
            check(!registry.install(external));
        }
        check(registry.list().size() == 3);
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
        check(new ExtensionRegistry(c).list().size() == 3);
        check(registry.remove(id));
        check(registry.list().size() == 2);
        check(!registry.remove(id));

        String theme = file(filenames[0]).toString();
        rejects(new JSONObject(theme).put("schema", 2).toString());
        rejects(new JSONObject(theme).put("minLauncherBuild", 32).toString());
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

        Context corrupt = new Context();
        corrupt.getSharedPreferences("horizon_extensions", 0).edit().putString("registry", "bad").commit();
        try { new ExtensionRegistry(corrupt).install(ExtensionRegistry.parse(theme)); check(false); }
        catch (JSONException expected) { check(true); }
        check(corrupt.getSharedPreferences("horizon_extensions", 0).getString("registry", "").equals("bad"));
        System.out.println("Extension fixtures passed (" + checks + " checks)");
    }
}
