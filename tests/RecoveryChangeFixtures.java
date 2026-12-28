package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;
import org.json.*;

public final class RecoveryChangeFixtures {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Recovery change " + (checks+1));
        checks++;
    }
    private interface Invalid {void run() throws Exception;}
    private static void reject(Invalid test) throws Exception {
        try {test.run();throw new AssertionError("accepted invalid change");}
        catch (JSONException expected) {checks++;}
    }
    private static JSONArray list(String... ids) {return new JSONArray(Arrays.asList(ids));}

    public static void main(String[] args) throws Exception {
        for (RecoveryChange.Module module:RecoveryChange.Module.values()) {
            JSONObject initial=new JSONObject().put("version",2).put("language","he").put("unrelated","keep")
                    .put("reduceMotion",true).put("lucentHighContrast",true).put("lucentIslandPrivacy",true);
            String key=module.keys.get(0);
            initial.put(key,key.equals("shortcuts")?list("ambient"):"chosen");
            if (module==RecoveryChange.Module.AMBIENT) initial.put("ambientCard2","playing");
            RecoveryChange change=RecoveryChange.reset(initial.toString(),module);
            JSONObject after=Profile.validate(change.after);
            check(change.count==(module==RecoveryChange.Module.AMBIENT?2:1));
            check(!after.has(key) && !after.has("ambientCard2"));
            check(after.getBoolean("reduceMotion") && after.getBoolean("lucentHighContrast")
                    && after.getBoolean("lucentIslandPrivacy") && "he".equals(after.getString("language"))
                    && "keep".equals(after.getString("unrelated")));
            check(RecoveryChange.reset(change.after,module).count==0);
        }
        Context c=new Context();
        RecoveryStore store=new RecoveryStore(c);
        SharedPreferences settings=c.getSharedPreferences("nocturne_ui",0);
        SharedPreferences backups=c.getSharedPreferences("nocturne_backups",0);
        String old="gone.app", now="new.app";
        Set<String> available=new LinkedHashSet<>(Arrays.asList(now,"visible","hidden.app"));
        Set<String> visible=new LinkedHashSet<>(Arrays.asList(now,"visible"));
        check(store.editable(0)==null && store.editable(1)==null);
        JSONObject config=new JSONObject().put("version",2).put("favorites",list(old,"visible",now))
                .put("shortcuts",list("network","app:"+old)).put("lucentControlApps",list(old))
                .put("categories",new JSONObject().put("A",list(old,"visible")).put("B",list("hidden.app")))
                .put(AppFolders.DETAILS,new JSONObject().put("A",new JSONObject().put("icon","app:"+old)))
                .put("hidden",list("hidden.app")).put("recents",list(old)).put("mutedSources",list(old))
                .put("appName."+old,"Old label").put("lucentSound","clear");
        String original=config.toString();
        settings.edit().putString("profile",original).commit();
        Map<String,Integer> lost=RecoveryChange.missing(0,store.editable(0),available);
        check(lost.size()==1 && lost.get(old)==5);
        check(RecoveryChange.missing(0,original,Arrays.asList(old,now,"visible","hidden.app")).isEmpty());
        reject(()->RecoveryChange.replace(0,original,now,"visible",available,visible));
        reject(()->RecoveryChange.replace(0,original,old,"hidden.app",available,visible));
        reject(()->RecoveryChange.replace(0,original,old,"missing",available,visible));
        reject(()->RecoveryChange.replace(0,original,"folder:A",now,available,visible));
        RecoveryChange change=RecoveryChange.replace(0,original,old,now,available,visible);
        check(change.kind==0 && change.count==5);
        JSONObject updated=new JSONObject(change.after);
        check(updated.getJSONArray("favorites").toString().equals(list("visible",now).toString()));
        check(updated.getJSONArray("lucentControlApps").getString(0).equals(now));
        check(updated.getJSONArray("shortcuts").toString().equals(list("network","app:"+now).toString()));
        check(updated.getJSONObject("categories").getJSONArray("A").getString(0).equals(now));
        check(updated.getJSONObject(AppFolders.DETAILS).getJSONObject("A").getString("icon").equals("app:"+now));
        check(updated.getJSONArray("recents").getString(0).equals(old) && updated.getJSONArray("mutedSources").getString(0).equals(old));
        check(updated.has("appName."+old) && !updated.has("appName."+now));
        backups.failNextCommit();
        check(!store.apply(change) && store.list().isEmpty() && store.editable(0).equals(original));
        settings.failNextCommit();
        check(!store.apply(change) && store.editable(0).equals(original));
        check(!settings.contains("last_good"));
        check(store.apply(change) && !store.apply(change));
        check(original.equals(settings.getString("last_good","")));
        check(store.list().get(0).reason.equals("before"));
        check(store.restore(store.list().get(0),0));
        check(new Profile(c).list("favorites").get(0).equals(old));
        RecoveryChange reset=RecoveryChange.reset(store.editable(0),RecoveryChange.Module.SOUNDS);
        check(store.apply(reset) && !new JSONObject(store.editable(0)).has("lucentSound"));
        check(!store.apply(reset));
        check(store.restore(store.list().get(0),0) && new Profile(c).get("lucentSound","").equals("clear"));

        HomeLayouts layouts=new HomeLayouts(c);
        HomeLayouts.Layout layout=new HomeLayouts.Layout();
        layout.customDock=true;
        layout.apps.addAll(Arrays.asList(old,"folder:A","visible"));
        layout.shortcut=old;
        check(layouts.save("A",layout,false));
        check(layouts.save("B",layout,false));
        String raw=store.editable(1);
        Map<String,Integer> missing=RecoveryChange.missing(1,raw,available);
        check(missing.size()==1 && missing.get(old)==4);
        RecoveryChange dock=RecoveryChange.replace(1,raw,old,now,available,visible);
        c.getSharedPreferences("nocturne_layouts",0).failNextCommit();
        check(!store.apply(dock) && store.editable(1).equals(raw));
        check(store.apply(dock));
        HomeLayouts restored=new HomeLayouts(c);
        check(restored.snapshot("B").apps.equals(Arrays.asList(now,"folder:A","visible")));
        check(restored.snapshot("A").shortcut.equals(now));
        check(new Profile(c).list("favorites").get(0).equals(old));
        check(store.restore(store.list().get(0),1));
        check(new HomeLayouts(c).active().shortcut.equals(old));
        check(new LocalSpaces(c).create("Other",SpacePreset.CINEMA));
        check(!store.apply(dock));
        reject(()->store.editable(1));
        check(new LocalSpaces(c).select(0));
        settings.edit().putString("profile","broken").commit();
        reject(()->store.editable(0));
        check(settings.getString("profile","").equals("broken"));
        System.out.println("Recovery change fixtures passed: "+checks);
    }
}
