package com.almog.nocturnetv;

import android.content.Context;
import android.media.session.PlaybackState;
import java.util.*;
import org.json.*;

public final class CompanionFixtures {
    private static int checks;
    static void check(boolean value) {
        checks++;
        if (!value) throw new AssertionError("Companion check " + checks);
    }
    public static void main(String[] args) throws Exception {
        check(CommandSearch.fold("  FULL-Screen  PLAYER ").equals("full screen player"));
        check(CommandSearch.fold("שָׁעוֹן").equals("שעון"));
        check(CommandSearch.fold("Café").equals("cafe"));
        check(CommandSearch.matches("sound studio settings", new String[]{"settings","sound"}));
        check(!CommandSearch.matches("sound studio settings", new String[]{"studio","wallpaper"}));
        check(CommandSearch.matches("שעון ותאריך רכיבים", new String[]{"רכיב","שעון"}));
        for (String speed : Arrays.asList("fast","standard","slow","unknown")) {
            check(LucentMotion.duration(410,LucentMotion.cadence(true,speed))==0);
        }
        check(LucentMotion.duration(245,LucentMotion.cadence(false,"fast"))==155);
        check(LucentMotion.duration(245,LucentMotion.cadence(false,"slow"))==368);
        check(LucentMotion.duration(245,LucentMotion.cadence(false,"unknown"))==245);
        List<String> controllers = Arrays.asList("a1","b1","c1");
        check("c1".equals(PlaybackMath.next(controllers,new String("b"),x->x.substring(0,1))));
        check("a1".equals(PlaybackMath.next(controllers,"c",x->x.substring(0,1))));
        check("a1".equals(PlaybackMath.next(controllers,"gone",x->x.substring(0,1))));
        check(!PlaybackMath.hasTimeline(PlaybackState.STATE_NONE));
        check(!PlaybackMath.hasTimeline(PlaybackState.STATE_ERROR));
        check(!PlaybackMath.hasTimeline(PlaybackState.STATE_STOPPED));
        check(!PlaybackMath.hasTimeline(PlaybackState.STATE_CONNECTING));
        check(PlaybackMath.hasTimeline(PlaybackState.STATE_PAUSED));
        check(PlaybackMath.hasTimeline(PlaybackState.STATE_PLAYING));
        check(PlaybackMath.priority(PlaybackState.STATE_NONE) < PlaybackMath.priority(PlaybackState.STATE_PAUSED));
        check(PlaybackMath.priority(PlaybackState.STATE_PAUSED) < PlaybackMath.priority(PlaybackState.STATE_PLAYING));
        check(PlaybackMath.status(PlaybackState.STATE_NONE,false).equals("Inactive"));
        check(PlaybackMath.status(PlaybackState.STATE_ERROR,true).equals("שגיאת הפעלה"));
        check(PlaybackMath.status(PlaybackState.STATE_PLAYING,true).equals("מתנגן"));
        check(PlaybackMath.status(-10,false).equals("Inactive"));
        check(PlaybackMath.extrapolate(500,1000,100,1.5f)==650);
        check(PlaybackMath.extrapolate(500,1000,600,1)==1000);
        check(PlaybackMath.extrapolate(500,1000,600,-1)==0);
        check(PlaybackMath.extrapolate(500,1000,100,Float.NaN)==500);
        check(PlaybackMath.extrapolate(-1,1000,100,1)==-1);
        Context rc = new Context();
        Profile rp = new Profile(rc);
        rp.set("theme","mint");
        RecoveryStore rs = new RecoveryStore(rc);
        check(!rs.save("daily"));
        rs.automatic(true);
        check(rs.save("daily") && !rs.save("daily"));
        rp.set("theme","amber");
        RecoveryStore.Entry entry = rs.list().get(0);
        check(entry.has(0) && !entry.has(1));
        check(rs.restore(entry,0));
        check(new Profile(rc).get("theme","").equals("mint"));
        check(rs.restore(rs.list().get(0),0));
        check(new Profile(rc).get("theme","").equals("amber"));
        android.content.SharedPreferences rawUi=rc.getSharedPreferences("nocturne_ui",0);
        rawUi.edit().putString("profile","bad data").commit();
        check(rs.restore(entry,0));
        check(rawUi.getString("unreadable","").equals("bad data"));
        check(new Profile(rc).get("theme","").equals("mint"));
        rp.set("theme","amber");
        for(int i=0;i<6;i++) check(rs.save("manual"));
        check(rs.list().size()==5);
        android.content.SharedPreferences history=rc.getSharedPreferences("nocturne_backups",0);
        history.edit().putString("history",history.getString("history","").replace("amber","changed")).apply();
        check(rs.list().get(0)==null);
        check(!rs.restore(null,0));
        Context c = new Context();
        LocalSuggestions home = new LocalSuggestions(c);
        home.record("original");
        check(home.ranked().equals(Collections.singletonList("original")));
        check(Arrays.stream(home.counts("original")).sum()==1);
        Profile original = new Profile(c);
        original.setList("mutedSources",Collections.singletonList("private.source"));
        check(!PhoneDraft.read(original).toString().contains("private.source"));
        try {
            original.importJson(new JSONObject(original.json()).put("mutedSources",new JSONArray().put(1)).toString());
            check(false);
        } catch (JSONException expected) { check(true); }
        check(original.list("mutedSources").equals(Collections.singletonList("private.source")));
        original.set("unrelatedKey","privateFixture");
        original.setList("favorites",Arrays.asList("tv.player"));
        HomeLayouts library = new HomeLayouts(c);
        LucentThemes themes = new LucentThemes(c);
        HomeLayouts.Layout layout = new HomeLayouts.Layout();
        layout.modules.add("analog");
        layout.cells.put("analog",new HomeGrid.Cell(6,0,6,3));
        layout.stacks.put("analog",new ArrayList<>(Arrays.asList("date","weather")));
        layout.titles.put("analog","Time");
        HomeLayouts.Layout independent = layout.copy();
        independent.stacks.get("analog").clear();
        check(layout.stacks.get("analog").size()==2);
        HomeLayouts.Layout restoredStack = HomeLayouts.Layout.read(layout.json());
        check(restoredStack.stacks.get("analog").equals(Arrays.asList("date","weather")));
        check(restoredStack.titles.get("analog").equals("Time"));
        JSONObject malformed = layout.json();
        malformed.getJSONObject("stacks").put("analog",new JSONArray(Arrays.asList("analog","fake","clock","clock","date","network","storage")));
        check(HomeLayouts.Layout.read(malformed).stacks.get("analog").equals(Arrays.asList("clock","date")));
        layout.colors.put("analog","ice");
        layout.opacity.put("analog","soft");
        check(library.save("Evening",layout,false));
        check(PhoneDraft.cleanName("  Cinema  ").equals("Cinema"));
        check(PhoneDraft.cleanName("TV\u202etest").isEmpty());
        String data = original.json();
        JSONObject settings = PhoneDraft.read(original);
        check(!settings.toString().contains("privateFixture"));
        settings.put("theme","mint").put("unrelatedKey","bad").put("lucentControlApps",new JSONArray().put("tv.player"));
        settings.getJSONObject("folders").put("Cinema",new JSONArray().put("tv.player"));
        JSONObject payload=new JSONObject().put("settings",settings).put("layout",layout.json()).put("name","Test");
        Set<String> allowed=Collections.singleton("tv.player");
        PhoneDraft changes=new PhoneDraft(payload,original,library,allowed,themes);
        JSONObject legacy=new JSONObject(payload.toString()).put("name","Evening").put("replace",true);
        legacy.getJSONObject("layout").remove("colors");
        legacy.getJSONObject("layout").remove("opacity");
        PhoneDraft oldClient=new PhoneDraft(legacy,original,library,allowed,themes);
        check(oldClient.layout.colors.equals(layout.colors));
        check(oldClient.layout.opacity.equals(layout.opacity));
        legacy.getJSONObject("layout").put("opacity",new JSONObject());
        check(new PhoneDraft(legacy,original,library,allowed,themes).layout.opacity.isEmpty());
        JSONObject studio = new JSONObject(payload.toString());
        JSONObject appearance = studio.getJSONObject("settings");
        check(appearance.getString("lucentTextScale").equals("100"));
        appearance.put("lucentTextScale","120").put("liveLight","moonlight").put("lucentHighContrast",true)
                .put("reduceMotion",true).put("lucentIsland",true).put("lucentIslandPrivacy",true);
        PhoneDraft custom = new PhoneDraft(studio,original,library,allowed,themes);
        check(custom.settings.getBoolean("reduceMotion") && custom.settings.getBoolean("lucentIslandPrivacy"));
        check(custom.settings.getString("liveLight").equals("moonlight"));
        check(custom.settings.getString("lucentTextScale").equals("120"));
        check(original.json().equals(data));
        for (String key : Arrays.asList("liveLight","lucentTextScale","lucentTextWeight","lucentRotation","reduceMotion","lucentIsland")) {
            Object before = appearance.get(key);
            appearance.put(key,"unsupported");
            try { new PhoneDraft(studio,original,library,allowed,themes); check(false); }
            catch (JSONException expected) {check(true);}
            appearance.put(key,before);
        }
        JSONObject edit=new JSONObject(payload.toString());
        edit.getJSONObject("settings").put("names",new JSONObject().put("tv.player","Cinema")).put("stars",new JSONArray());
        PhoneDraft named=new PhoneDraft(edit,original,library,allowed,themes);
        check(named.settings.getString("appName.tv.player").equals("Cinema"));
        check(named.settings.getJSONArray("favorites").length()==0);
        edit.getJSONObject("settings").getJSONObject("names").put("unauthorized","Extra");
        try{new PhoneDraft(edit,original,library,allowed,themes);check(false);}catch(JSONException expected){check(true);}
        check(original.json().equals(data));
        check(changes.settings.getString("unrelatedKey").equals("privateFixture"));
        original.preview(changes.settings);
        check(original.get("theme","ice").equals("mint"));
        original.preview(null);
        check(original.get("theme","ice").equals("ice"));
        for (int i=0;i<9;i++) {
            JSONObject invalid=new JSONObject(payload.toString());
            if(i==0) invalid.put("name","Evening");
            if(i==1) invalid.getJSONObject("layout").getJSONObject("cells").put("analog","20,6,6,3");
            if(i==2) invalid.getJSONObject("settings").put("theme","unknown");
            if(i==3) invalid.getJSONObject("settings").put("zoom",101);
            if(i==4) invalid.getJSONObject("settings").getJSONArray("lucentControlApps").put("not.installed");
            if(i==5) invalid.getJSONObject("layout").getJSONArray("apps").put("unknown");
            if(i==6) invalid.getJSONObject("layout").getJSONObject("stacks").put("analog",new JSONArray().put("analog"));
            if(i==7) invalid.getJSONObject("layout").getJSONObject("stacks").put("analog",new JSONArray().put("text"));
            if(i==8) invalid.getJSONObject("layout").getJSONObject("titles").put("analog","invalid\u202etitle");
            boolean rejected=false;
            try { new PhoneDraft(invalid,original,library,allowed,themes); }
            catch(JSONException expected){rejected=true;}
            check(rejected);
        }
        original.importJson(changes.settings.toString());
        check(library.save(changes.name,changes.layout,false));
        check(themes.save("Mint",LucentThemes.fromProfile(original)));
        check(!themes.get("Mint").toString().contains("privateFixture"));
        check(LocalProfiles.select(c,"Guest",true));
        check(new Profile(c).list("mutedSources").isEmpty());
        LocalSuggestions guest = new LocalSuggestions(c);
        check(guest.ranked().isEmpty());
        guest.record("guest");
        check(guest.ranked().equals(Collections.singletonList("guest")));
        guest.reset();
        check(guest.ranked().isEmpty());
        check(new Profile(c).list("favorites").isEmpty());
        check(new HomeLayouts(c).names().isEmpty());
        check(new LucentThemes(c).names().isEmpty());
        check(!LocalProfiles.select(c,"Guest",true));
        check(!LocalProfiles.select(c,"Missing",false));
        check(LocalProfiles.select(c,"Home",false));
        check(new LocalSuggestions(c).ranked().equals(Collections.singletonList("original")));
        Profile returned=new Profile(c);
        check(returned.get("theme","ice").equals("mint"));
        check(returned.categoryApps("Cinema").equals(Arrays.asList("tv.player")));
        check(returned.list("lucentControlApps").equals(Arrays.asList("tv.player")));
        check(new LucentThemes(c).names().contains("Mint"));
        check(new HomeLayouts(c).active().cells.get("analog").encode().equals("6,0,6,3"));
        check(new HomeLayouts(c).names().contains("Evening"));
        c.getSharedPreferences("nocturne_layouts",0).edit().putString("layouts","{broken").apply();
        check(new HomeLayouts(c).names().contains("Evening"));
        c.getSharedPreferences("nocturne_themes",0).edit().putString("themes","{broken").apply();
        check(new LucentThemes(c).names().contains("Mint"));
        c.getSharedPreferences("lucent_local_profiles",0).edit().putInt("current",90).apply();
        check(LocalProfiles.current(c).equals("Home"));
        check(LocalProfiles.suffix(c).isEmpty());
        c.getSharedPreferences("lucent_local_profiles",0).edit().putString("current","bad").apply();
        check(LocalProfiles.current(c).equals("Home"));
        System.out.println("Companion and profile fixtures passed ("+checks+" checks)");
    }
}
