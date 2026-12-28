package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public final class LayoutPersistenceFixtures {
    private static int checks;

    public static void main(String[] args) throws Exception {
        layoutFailures();
        layoutRecovery();
        themeFailures();
        themeRecovery();
        oversizedLibrary();
        System.out.println("Layout and theme persistence checks passed: " + checks);
    }

    private static void layoutFailures() throws Exception {
        Context context = new Context();
        SharedPreferences preferences = context.getSharedPreferences("nocturne_layouts", 0);
        HomeLayouts layouts = new HomeLayouts(context);
        HomeLayouts.Layout start = new HomeLayouts.Layout();
        start.apps.add("folder:Old");
        start.modules.add("weather");

        preferences.failNextCommit();
        check(!layouts.save("First", start, false), "first layout commit failed");
        check(preferences.getAll().isEmpty() && layouts.names().isEmpty(), "first layout failure keeps storage empty");
        check(layouts.save("First", start, false), "retry first layout");
        String first = preferences.getString("layouts", "");
        check(first.equals(preferences.getString("previous", "")), "first layout has a recovery copy");
        check(layouts.active().cells.containsKey("weather"), "saved layout resolves legacy slots");

        check(layouts.save("Second", new HomeLayouts.Layout(), false), "save second layout");
        Map<String, ?> before = preferences.getAll();
        check(first.equals(before.get("previous")), "layout previous keeps the first revision");
        preferences.failNextCommit();
        check(!layouts.rename("Second", "Renamed"), "rename reports disk failure");
        preferences.failNextCommit();
        check(!layouts.activate("First"), "activation reports disk failure");
        preferences.failNextCommit();
        check(!layouts.delete("Second"), "deletion reports disk failure");
        preferences.failNextCommit();
        check(!layouts.renameFolder("Old", "New"), "folder links report disk failure");
        check(layouts.names().equals(Arrays.asList("First", "Second")), "failed mutations retain layout names");
        check(layouts.activeName().equals("Second"), "failed mutations retain active layout");
        check(layouts.snapshot("First").apps.equals(Collections.singletonList("folder:Old")), "failed link retains folder");
        check(preferences.getAll().equals(before), "failed layout mutations restore both slots");
        check(new HomeLayouts(context).activeName().equals("Second"), "fresh reader observes prior active layout");

        HomeLayouts stale = new HomeLayouts(context);
        check(layouts.renameFolder("Old", "New"), "folder link retry succeeds");
        check(layouts.snapshot("First").apps.equals(Collections.singletonList("folder:New")), "updated folder is published");
        check(layouts.activate("First"), "activation retry succeeds");
        check(layouts.rename("Second", "Renamed"), "rename retry succeeds");
        check(!stale.save("Stale", start, false) && !stale.delete("Second") && !stale.activate("First"), "stale layouts cannot overwrite current revisions");
        check(stale.activeName().equals("Second"), "failed stale mutation retains its original selection");
        check(layouts.delete("Renamed"), "delete retry succeeds");
        check(new HomeLayouts(context).names().equals(Collections.singletonList("First")), "newest layout survives stale attempts");
    }

    private static void layoutRecovery() throws Exception {
        Context context = new Context();
        SharedPreferences preferences = context.getSharedPreferences("nocturne_layouts", 0);
        JSONObject legacyLayout = new JSONObject().put("apps", new JSONArray().put("tv.music"))
                .put("modules", new JSONArray().put("clock"));
        String previous = new JSONObject().put("schema", 1).put("active", "Legacy")
                .put("layouts", new JSONObject().put("Legacy", legacyLayout)).toString();
        preferences.edit().putString("layouts", "{broken").putString("previous", previous).commit();
        HomeLayouts layouts = new HomeLayouts(context);
        check(layouts.active().apps.equals(Collections.singletonList("tv.music")), "legacy layout remains readable");
        check(layouts.active().cells.containsKey("clock"), "legacy layout without positions is resolved");
        Map<String, ?> before = preferences.getAll();
        preferences.failNextCommit();
        check(!layouts.save("New", new HomeLayouts.Layout(), false), "layout repair reports disk failure");
        check(preferences.getAll().equals(before), "failed repair retains broken primary and valid backup");
        check(layouts.activeName().equals("Legacy"), "failed repair keeps the fallback active");
        check(layouts.save("New", new HomeLayouts.Layout(), false), "layout repair succeeds");
        check(preferences.getString("unreadable", "").equals("{broken"), "layout repair quarantines original bytes");
        check(preferences.getString("previous", "").equals(previous), "layout repair retains valid backup exactly");
        check(new HomeLayouts(context).snapshot("Legacy").apps.contains("tv.music"), "repaired library retains legacy data");

        fillQuarantine(preferences, "layouts");
        layouts = new HomeLayouts(context);
        before = preferences.getAll();
        check(!layouts.delete("Legacy"), "a full layout quarantine blocks mutation");
        check(preferences.getAll().equals(before), "full layout quarantine retains all settings");
        preferences.edit().putInt("layouts", 17).commit();
        layouts = new HomeLayouts(context);
        check(!layouts.save("Other", new HomeLayouts.Layout(), false), "typed layout primary blocks mutation");
        check(preferences.getInt("layouts", 0) == 17, "typed layout remains untouched");
    }

    private static void themeFailures() throws Exception {
        Context context = new Context();
        SharedPreferences preferences = context.getSharedPreferences("nocturne_themes", 0);
        LucentThemes themes = new LucentThemes(context);
        LucentThemes another = new LucentThemes(context);
        JSONObject mint = new JSONObject().put("theme", "mint").put("account", "private");
        preferences.failNextCommit();
        check(!themes.save("Mint", mint), "first theme commit failed");
        check(preferences.getAll().isEmpty() && themes.names().isEmpty(), "first theme failure keeps storage empty");
        check(themes.save("Mint", mint), "theme save retry succeeds");
        String first = preferences.getString("themes", "");
        check(first.equals(preferences.getString("previous", "")), "first theme has a recovery copy");
        check(!themes.get("Mint").has("account"), "new themes store only supported data");
        check(!themes.save("Empty", new JSONObject().put("account", "private")), "theme with no supported settings is rejected");
        check(another.save("Amber", new JSONObject().put("theme", "amber")), "an existing theme object merges current settings");
        check(themes.names().containsAll(Arrays.asList("Amber", "Mint")), "both themes survive independent writers");
        Map<String, ?> before = preferences.getAll();
        preferences.failNextCommit();
        check(!themes.manage("Amber", "Gold"), "failed theme rename is reported");
        preferences.failNextCommit();
        check(!themes.manage("Mint", null), "failed theme deletion is reported");
        check(preferences.getAll().equals(before), "failed theme mutations restore both slots");
        check(another.get("Gold") == null && another.get("Mint") != null, "other readers observe unchanged themes");
        check(themes.manage("Amber", "Gold"), "theme rename retry succeeds");
        check(another.manage("Mint", null), "theme deletion retry succeeds");
        check(themes.names().equals(Collections.singletonList("Gold")), "theme writers retain current entries");
    }

    private static void themeRecovery() throws Exception {
        Context context = new Context();
        SharedPreferences preferences = context.getSharedPreferences("nocturne_themes", 0);
        String previous = "{ \"Legacy\": {\"theme\": \"amber\", \"oldKey\": \"old value\"} }";
        preferences.edit().putString("themes", "[]").putString("previous", previous).commit();
        LucentThemes themes = new LucentThemes(context);
        check(themes.names().equals(Collections.singletonList("Legacy")), "theme uses its readable backup");
        Map<String, ?> before = preferences.getAll();
        preferences.failNextCommit();
        check(!themes.manage("Legacy", "Restored"), "theme repair reports disk failure");
        check(preferences.getAll().equals(before), "failed theme repair restores all slots");
        check(themes.get("Legacy") != null, "failed theme repair retains fallback");
        check(themes.manage("Legacy", "Restored"), "theme repair succeeds");
        check(preferences.getString("unreadable", "").equals("[]"), "theme repair quarantines original bytes");
        check(preferences.getString("previous", "").equals(previous), "theme repair retains valid backup exactly");
        check(themes.get("Restored").getString("oldKey").equals("old value"), "existing theme retains legacy fields");

        fillQuarantine(preferences, "themes");
        before = preferences.getAll();
        check(!themes.manage("Legacy", null), "full theme quarantine blocks mutation");
        check(preferences.getAll().equals(before), "full theme quarantine retains all settings");
        preferences.edit().putInt("themes", 17).commit();
        check(!themes.save("Other", new JSONObject().put("theme", "mint")), "typed theme primary blocks mutation");
        check(preferences.getInt("themes", 0) == 17, "typed theme remains untouched");
    }

    private static void oversizedLibrary() throws Exception {
        Context context = new Context();
        SharedPreferences preferences = context.getSharedPreferences("nocturne_themes", 0);
        String prefix = "{\"Legacy\":{\"padding\":\"";
        String suffix = "\"}}";
        char[] padding = new char[HomeLayouts.MAX_LIBRARY_SIZE - prefix.length() - suffix.length()];
        Arrays.fill(padding, 'x');
        String limit = prefix + new String(padding) + suffix;
        preferences.edit().putString("themes", limit).putString("previous", "{}").commit();
        LucentThemes themes = new LucentThemes(context);
        Map<String, ?> before = preferences.getAll();
        check(themes.names().equals(Collections.singletonList("Legacy")), "theme library at the size limit is readable");
        check(!themes.save("Mint", new JSONObject().put("theme", "mint")), "oversized write is rejected");
        check(preferences.getAll().equals(before), "oversized write retains both valid revisions");
        check(themes.manage("Legacy", null), "an edit that reduces library size can succeed");
    }

    private static void fillQuarantine(SharedPreferences preferences, String key) {
        SharedPreferences.Editor edit = preferences.edit().putString(key, "new damage");
        for (int i = 0; i < 4; i++) edit.putString(i == 0 ? "unreadable" : "unreadable_" + i, "older " + i);
        edit.commit();
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }
}
