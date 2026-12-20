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

    private static void images() throws Exception {
        Context c=new Context();
        ArtworkRecovery photos=new ArtworkRecovery(c);
        java.nio.file.Path root=java.nio.file.Files.createDirectories(c.getFilesDir().toPath());
        java.nio.file.Path image=root.resolve("phone-wallpaper.jpg");
        java.nio.file.Path banner=java.nio.file.Files.createDirectories(root.resolve("app-artwork")).resolve("tv.app.jpg");
        java.nio.file.Files.write(image,new byte[]{1,2});
        java.nio.file.Files.write(banner,new byte[]{3});
        photos.save(file -> true);
        check(photos.list(false).size()==2);
        ArtworkRecovery.Entry wall=photos.list(false).stream().filter(i->i.id.equals("phone")).findFirst().get();
        ArtworkRecovery.Entry app=photos.list(false).stream().filter(i->i.id.startsWith("app-")).findFirst().get();
        java.nio.file.Files.write(image,new byte[]{4});
        try { photos.restore(wall,file -> false); check(false); } catch (java.io.IOException expected) { checks++; }
        check(java.nio.file.Files.readAllBytes(image)[0]==4);
        photos.restore(wall,file -> true);
        check(java.nio.file.Files.readAllBytes(image)[0]==1);
        photos.restore(photos.list(true).get(0),file -> true);
        check(java.nio.file.Files.readAllBytes(image)[0]==4);
        check(photos.list(true).size()==2);
        check(photos.list(true).stream().anyMatch(i->i.bytes==1));
        check(photos.list(true).stream().anyMatch(i->i.bytes==2));
        java.nio.file.Files.write(banner,new byte[]{7});
        photos.restore(app,file -> true);
        check(java.nio.file.Files.readAllBytes(banner)[0]==7);
        check(java.nio.file.Files.readAllBytes(LocalArtwork.selectedApp(c,"tv.app").toPath())[0]==3);
        java.nio.file.Files.write(root.resolve("phone-wallpaper.jpg.new"),new byte[]{9});
        try { photos.restore(wall,file -> true); check(false); } catch (java.io.IOException expected) { checks++; }
        check(java.nio.file.Files.readAllBytes(image)[0]==4);
        check(new LocalSpaces(c).duplicate("Another"));
        try { photos.restore(app,file -> true); check(false); } catch (java.io.IOException expected) { checks++; }
        Context bad=new Context();
        java.nio.file.Path path=java.nio.file.Files.createDirectories(bad.getFilesDir().toPath()).resolve("images.zip");
        try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(path))) {
            zip.putNextEntry(new java.util.zip.ZipEntry("../outside"));
            zip.write(1); zip.closeEntry();
        }
        try { new ArtworkRecovery(bad).list(false); check(false); } catch(java.io.IOException expected) { checks++; }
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
        previousKnownGood();
        corruptHistory();
        protectedProfile();
        images();
        System.out.println("Recovery checks passed: " + checks);
    }

    private static void previousKnownGood() throws Exception {
        Context c = new Context();
        Profile profile = new Profile(c);
        profile.set("theme", "mint");
        profile.set("theme", "amber");
        profile.set("theme", "amber");
        HomeLayouts library = new HomeLayouts(c);
        check(library.save("Original layout", new HomeLayouts.Layout(), false));
        check(library.save("Next layout", new HomeLayouts.Layout(), false));
        LucentThemes themes = new LucentThemes(c);
        check(themes.save("Mint", new JSONObject().put("theme", "mint")));
        check(themes.save("Amber", new JSONObject().put("theme", "amber")));

        RecoveryStore store = new RecoveryStore(c);
        RecoveryStore.Entry previous = store.inspect().previous;
        check(previous != null && previous.has(0) && previous.has(1) && previous.has(2) && !previous.has(3));
        check(previous.activeLayout().equals("Original layout"));
        check(previous.names(2).size() == 1 && previous.names(2).contains("Mint"));
        check(store.restore(previous, 0));
        check(new Profile(c).get("theme","").equals("mint"));
        check(new HomeLayouts(c).activeName().equals("Next layout"));
        check(store.restore(store.list().get(0), 0));
        check(new Profile(c).get("theme","").equals("amber"));
    }

    private static void corruptHistory() throws Exception {
        Context c = new Context();
        Profile profile = new Profile(c);
        profile.set("theme", "mint");
        RecoveryStore store = new RecoveryStore(c);
        check(store.save("manual"));
        check(store.automatic(true));
        SharedPreferences backups = c.getSharedPreferences("nocturne_backups",0);
        backups.edit().putString("history", "truncated").apply();
        RecoveryStore.Inspection state = store.inspect();
        check(state.damagedHistory && !state.readOnlyHistory);
        check(state.checkpoints.size() == 1 && state.checkpoints.get(0).has(0));
        check(!store.save("daily"));
        check(backups.getString("history","").equals("truncated"));
        profile.set("theme","ice");
        check(store.restore(state.checkpoints.get(0), 0));
        check(new Profile(c).get("theme","").equals("mint"));
        check(backups.getString("history_unreadable","").equals("truncated"));
        check(!store.inspect().damagedHistory && store.list().size() == 2);

        backups.edit().putInt("history", 42).putInt("daily", 1).apply();
        state = store.inspect();
        check(state.damagedHistory && state.readOnlyHistory && state.readOnlyAutomatic);
        check(state.checkpoints.size() == 1);
        check(!store.save("manual") && !store.automatic(false));
        check(!store.restore(state.checkpoints.get(0),0));
        check(backups.getInt("history",0) == 42 && backups.getInt("daily",0) == 1);

        backups.edit().putString("history","also truncated").putString("history_unreadable_1","older 1")
                .putString("history_unreadable_2","older 2").putString("history_unreadable_3","older 3").apply();
        check(store.inspect().readOnlyHistory && !store.save("manual"));
        check(backups.getString("history","").equals("also truncated"));
    }

    private static void protectedProfile() throws Exception {
        Context c = new Context();
        RecoveryStore store = new RecoveryStore(c);
        SharedPreferences ui = c.getSharedPreferences("nocturne_ui", 0);
        ui.edit().putString("profile","broken primary").putString("last_good","broken backup").apply();
        Profile fallback = new Profile(c);
        check(fallback.readOnly() && store.inspect().readOnlySettings);
        fallback.set("theme", "amber");
        check(fallback.get("theme","").equals("amber"));
        check(ui.getString("profile","").equals("broken primary"));
        check(ui.getString("last_good","").equals("broken backup"));

        ui.edit().putString("last_good", new JSONObject().put("version", 2).put("theme","mint").toString())
                .putString("unreadable","older").putString("unreadable_1","older 1")
                .putString("unreadable_2","older 2").putString("unreadable_3","older 3").apply();
        fallback = new Profile(c);
        check(fallback.readOnly() && fallback.get("theme","").equals("mint"));
        check(store.inspect().readOnlySettings);
        RecoveryStore.Entry previous = store.inspect().previous;
        check(previous != null && previous.has(0) && !store.restore(previous, 0));
        check(ui.getString("profile","").equals("broken primary"));

        ui.edit().remove("unreadable_2").apply();
        check(store.restore(previous, 0));
        check(ui.getString("unreadable_2","").equals("broken primary"));
        check(!new Profile(c).readOnly());
        check(new Profile(c).get("theme","").equals("mint"));
    }
}
