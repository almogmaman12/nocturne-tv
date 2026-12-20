package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.ZonedDateTime;
import org.json.*;

public final class RecoveryFixtures {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Recovery check " + (checks + 1));
        checks++;
    }

    public static void main(String[] args) throws Exception {
        Context c = new Context();
        RecoveryStore store = new RecoveryStore(c);
        RoutineEngine engine = new RoutineEngine(c);
        RoutineEngine.Rule rule = new RoutineEngine.Rule();
        rule.name = "Evening";
        rule.enabled = true;
        rule.manual = true;
        rule.action = RoutineEngine.Action.WALLPAPER;
        rule.value = "dusk";
        check(engine.save(rule));
        engine.run(rule.id, new RoutineEngine.Snapshot(ZonedDateTime.parse("2026-12-21T22:30+02:00"),
                0,false,true), (action,value) -> true);
        check(engine.history().size() == 1);
        SharedPreferences routines = c.getSharedPreferences("lucent_routines",0);
        String raw = routines.getString("rules_v1","");
        JSONObject snapshot = RoutineEngine.checkpoint(raw,false);
        check(snapshot.getJSONArray("history").length() == 0);
        JSONArray rules = snapshot.getJSONArray("rules");
        rules.put(rules.getJSONObject(0));
        try { RoutineEngine.checkpoint(snapshot.toString(),true); throw new AssertionError("Duplicate"); }
        catch (JSONException expected) { checks++; }

        new Profile(c).set("test", "original");
        check(store.save("manual"));
        RecoveryStore.Entry entry = store.list().get(0);
        check(entry.has(3) && entry.count(3) == 1);
        check(entry.names(3).get(0).equals("Evening"));
        check(engine.remove(rule.id));
        new Profile(c).set("test", "new");
        check(store.restore(entry,3));
        RoutineEngine restored = new RoutineEngine(c);
        check(restored.history().isEmpty());
        check(restored.rules().size() == 1 && !restored.rules().get(0).enabled);
        check(restored.rules().get(0).value.equals("dusk"));
        check(new Profile(c).json().contains("new"));
        check(store.list().get(0).count(3) == 0);
        check(store.restore(entry,0));
        check(new Profile(c).json().contains("original"));
        routines.edit().putInt("rules_v1",7).apply();
        check(!store.restore(entry,3));
        check(routines.getInt("rules_v1",0) == 7);
        SharedPreferences ui = c.getSharedPreferences("nocturne_ui",0);
        ui.edit().putString("profile","damaged").apply();
        check(new Profile(c).recovered());
        check(ui.getString("unreadable","").equals("damaged"));
        ui.edit().putInt("profile",17).apply();
        Profile fallback = new Profile(c);
        check(fallback.recovered());
        fallback.set("test","ignore");
        check(ui.getInt("profile",0) == 17);
        SharedPreferences backups = c.getSharedPreferences("nocturne_backups",0);
        JSONArray rows = new JSONArray(backups.getString("history",""));
        rows.getJSONObject(0).put("body","broken");
        backups.edit().putString("history",rows.toString()).apply();
        check(store.list().get(0) == null && store.list().get(1) != null);
        routines.edit().putString("rules_v1",raw).apply();
        ui.edit().putString("profile",fallback.json()).apply();
        new LocalSpaces(c).duplicate("Cinema");
        check(!store.save("manual"));
        check(!store.restore(entry,3));
        check(!new RecoveryStore(c).restore(entry,3));
        System.out.println("Recovery checks passed: " + checks);
    }
}
