package com.almog.nocturnetv;

import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import org.json.JSONException;
import org.json.JSONObject;

public final class AmbientPlanFixtures {
    private static int count;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Ambient plan "+(count+1));
        count++;
    }
    public static void main(String[] args) throws Exception {
        Context c=new Context();
        Profile p=new Profile(c);
        check("landscape".equals(AmbientPlan.style(p,0)));
        check(new AmbientPlan(p,0,false).cards.equals(Arrays.asList("weather","calendar")));
        for (String style:AmbientPlan.STYLES) {
            p.set(AmbientPlan.KEY,style);
            check(style.equals(AmbientPlan.style(p,88)));
            check(AmbientPlan.valid(AmbientPlan.KEY,style));
            check(AmbientPlan.valid(AmbientPlan.TIMED,style));
        }
        p.set(AmbientPlan.KEY,"dashboard");
        p.set(AmbientPlan.TIMED,"black");
        p.set(AmbientPlan.FROM,"22:15");p.set(AmbientPlan.UNTIL,"05:25");
        for (int i:new int[]{1335,1340,1439,0,20,324}) check("black".equals(AmbientPlan.style(p,i)));
        for (int i:new int[]{325,400,1334}) check("dashboard".equals(AmbientPlan.style(p,i)));
        check(!AmbientPlan.valid(AmbientPlan.FROM,"24:00"));
        check(!AmbientPlan.valid(AmbientPlan.TIMED,"unsupported"));
        p.set(AmbientPlan.UNTIL,"22:15");
        check("dashboard".equals(AmbientPlan.style(p,1335)));
        p.set(AmbientPlan.TIMED,"off");
        for (String[] rule:AmbientPlan.OPTIONS) {
            for (int i=1;i<rule.length;i++) check(AmbientPlan.valid(rule[0],rule[i]));
            check(!AmbientPlan.valid(rule[0],"unsupported"));
        }
        check(AmbientPlan.duration("cut")==0 && AmbientPlan.duration("slow")>AmbientPlan.duration("fade"));
        p.set("ambientTransition","slow");
        check("slow".equals(new AmbientPlan(p,300,false).transition));
        check("cut".equals(new AmbientPlan(p,300,true).transition));
        p.set("reduceMotion",true);
        check("cut".equals(new AmbientPlan(p,300,false).transition));
        p.set("ambientDensity","full");
        for (String card:AmbientPlan.CARDS) {
            p.importJson(AmbientPlan.swap(p,2,card).toString());
            AmbientPlan plan=new AmbientPlan(p,300,false);
            check(plan.cards.get(2).equals(card) && new HashSet<>(plan.cards).size()==4);
        }
        try { AmbientPlan.swap(p,-1,"weather");throw new AssertionError("Invalid slot"); }
        catch (JSONException expected) {count++;}
        try { AmbientPlan.swap(p,0,"unrecognized");throw new AssertionError("Invalid card"); }
        catch (JSONException expected) {count++;}
        for (String layout:new String[]{"row","grid","column"}) {
            p.set("ambientLayout",layout);
            for (String density:new String[]{"minimal","balanced","full"}) {
                p.set("ambientDensity",density);
                AmbientPlan plan=new AmbientPlan(p,300,false);
                check(plan.cards.size()==("minimal".equals(density)?1:"full".equals(density)?4:2));
                check(plan.columns==("column".equals(layout)?1:"row".equals(layout)?plan.cards.size():Math.min(2,plan.cards.size())));
                check(Math.abs(plan.shift(Long.MIN_VALUE,false))<=14 && Math.abs(plan.shift(Long.MAX_VALUE,true))<=15);
            }
        }
        p.set("ambientPosition","end");p.set("ambientBackdrop","gallery");
        byte[] bytes=ProfileArchive.exportCurrent(c);
        check(ProfileArchive.inspect(bytes)!=null);
        String raw=new String(bytes,StandardCharsets.UTF_8);
        check(raw.contains("ambientPosition") && raw.contains("ambientBackdrop") && raw.contains("ambientCard3"));
        JSONObject example=new JSONObject(new String(Files.readAllBytes(Paths.get("examples/quiet-clock.horizon.json")),StandardCharsets.UTF_8));
        for (String key:new String[]{"dashboard","gallery","music"}) {
            example.getJSONObject("payload").put("style",key);
            try {ExtensionRegistry.parse(example.put("minLauncherBuild",51).toString());throw new AssertionError("Old minimum");}
            catch (JSONException expected) {count++;}
            check(key.equals(ExtensionRegistry.parse(example.put("minLauncherBuild",52).toString()).payload.getString("style")));
        }
        System.out.println("Ambient plan checks passed ("+count+" checks)");
    }
}
