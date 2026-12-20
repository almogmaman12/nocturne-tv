package com.almog.nocturnetv;

import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import java.time.ZonedDateTime;
import java.util.Arrays;

/** Runs in the test package's UID. No Android Home component or production preferences. */
public final class DeviceLab extends Instrumentation {
    private int count;
    private String language;
    @Override public void onCreate(Bundle args) {
        language = args == null ? "en" : args.getString("lang","en");
        start();
    }
    private void check(boolean ok, String step) {
        if (!ok) throw new AssertionError(step);
        count++;
    }
    @Override public void onStart() {
        Bundle report = new Bundle();
        try {
            Context c = getTargetContext();
            check("com.almog.nocturnetv.lab".equals(c.getPackageName()),"test package only");
            check("en".equals(language) || "he".equals(language),"language");
            // Earlier interrupted runs can leave isolated Space files behind. Avoid an occupied slot.
            while (LocalProfiles.names(c).size() < 8 && c.getSharedPreferences("lucent_spaces_p"
                    + LocalProfiles.names(c).size(),0).contains("spaces")) {
                check(LocalProfiles.select(c,"Prior " + LocalProfiles.names(c).size(),true),"reserve existing slot");
            }
            String before = c.getSharedPreferences("lucent_local_profiles",0).getAll().toString();
            String name = "Trial " + LocalProfiles.names(c).size();
            check(LocalProfiles.select(c,name,true),"profile creation");
            report.putString("profiles",before + " -> " + c.getSharedPreferences("lucent_local_profiles",0).getAll());
            check(name.equals(LocalProfiles.current(c)), "profile mismatch " + report.getString("profiles"));
            Profile profile = new Profile(c);
            profile.set("language",language);
            profile.set("lucentIsland",true);
            profile.set("lucentIslandPrivacy",true);
            profile.set("wallpaper","aurora");
            LocalSpaces spaces = new LocalSpaces(c);
            check(spaces.create("Studio",SpacePreset.MINIMAL),"Space preset " + LocalProfiles.suffix(c) + " " + LocalSpaces.suffix(c) + " " + spaces.names() + " " + report.getString("profiles"));
            check(spaces.rename("Library"),"rename " + LocalProfiles.suffix(c) + " " + LocalSpaces.suffix(c)
                    + " index=" + c.getSharedPreferences("lucent_spaces"+LocalProfiles.suffix(c),0).getAll()
                    + " profiles=" + c.getSharedPreferences("lucent_local_profiles",0).getAll());
            check(spaces.select(0) && spaces.select("Library"),"switch");
            HomeLayouts.Layout layout = new HomeLayouts(c).active();
            check(layout != null && layout.modules.contains("date"),"widget preset " + LocalSpaces.suffix(c)
                    + " selected=" + new HomeLayouts(c).activeName() + " raw="
                    + c.getSharedPreferences("nocturne_layouts"+LocalSpaces.suffix(c),0).getString("layouts","missing"));
            layout.titles.put("date","Studio");
            layout.stacks.put("date", Arrays.asList("clock","system"));
            check(new HomeLayouts(c).save("Saved",layout,false),"widget configuration");
            check(spaces.archiveCurrent() && spaces.currentId() == 0,"archive");
            check("aurora".equals(new Profile(c).get("wallpaper","")),"isolation");
            check(spaces.restore("Library") && spaces.select("Library"),"restore Space");
            layout = new HomeLayouts(c).active();
            check("Studio".equals(layout.titles.get("date")) && layout.stacks.get("date").size()==2,"widget reload");
            check(spaces.select(0),"original Space");

            ExtensionRegistry registry = new ExtensionRegistry(c);
            ExtensionRegistry.Package sample = ExtensionExamples.all().get(0);
            check(registry.install(sample) && registry.enable(sample.id,true),"extension activation");
            ExtensionRegistry.Package installed = new ExtensionRegistry(c).list().get(0);
            check(installed.enabled,"activation persistence");
            profile.applyAppearance(installed.payload);
            check("violet".equals(new Profile(c).get("theme","")),"apply theme");
            check(registry.install(ExtensionExamples.updateFor(installed)),"extension upgrade");
            check(registry.list().get(0).version == 2 && registry.list().get(0).enabled,"version and state");
            check(registry.rollback(sample.id,2) && registry.list().get(0).version == 1,"rollback");
            check(registry.enable(sample.id,false) && registry.remove(sample.id) && registry.list().isEmpty(),"remove");

            RoutineEngine engine = new RoutineEngine(c);
            RoutineEngine.Rule rule = new RoutineEngine.Rule();
            rule.name = "Gallery";
            rule.enabled = true;
            rule.action = RoutineEngine.Action.WALLPAPER;
            rule.value = "tideline";
            check(engine.save(rule),"save routine");
            RecoveryStore backups = new RecoveryStore(c);
            check(backups.save("manual"),"checkpoint");
            RecoveryStore.Entry entry = backups.list().get(0);
            check(engine.run(rule.id,new RoutineEngine.Snapshot(ZonedDateTime.now(),0,false,true),
                    (action,value) -> { profile.set("wallpaper",value); return true; }) == RoutineEngine.Result.APPLIED,"routine");
            check("tideline".equals(new Profile(c).get("wallpaper","")) && new RoutineEngine(c).history().size()==1,"action persisted");
            check(backups.restore(entry,0) && "dusk".equals(new Profile(c).get("wallpaper","")),"restore appearance");
            check(engine.remove(rule.id) && backups.inspect().previous.has(3),"previous rule");
            check(backups.restore(entry,3),"restore rules");
            RoutineEngine reload = new RoutineEngine(c);
            check(!reload.rules().get(0).enabled && reload.history().isEmpty(),"safe restore");
            report.putString("stream","PASS " + count + " device checks " + language);
            finish(-1,report);
        } catch (Throwable failure) {
            report.putString("stream",report.getString("profiles") + " FAIL after " + count + " checks " + android.util.Log.getStackTraceString(failure));
            finish(0,report);
        }
    }
}
