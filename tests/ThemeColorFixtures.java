package com.almog.nocturnetv;

import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.json.JSONException;
import org.json.JSONObject;

public final class ThemeColorFixtures {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Theme color check "+(checks+1));
        checks++;
    }
    private interface Change { void run() throws Exception; }
    private static void reject(Change invalid) throws Exception {
        try { invalid.run(); throw new AssertionError("Invalid theme accepted"); }
        catch (JSONException expected) { checks++; }
    }
    public static void main(String[] args) throws Exception {
        Context c=new Context();
        Profile p=new Profile(c);
        LucentThemes store=new LucentThemes(c);
        JSONObject defaults=ThemeColors.read(p);
        check("base".equals(defaults.getString("accentMode")));
        check("normal".equals(defaults.getString("focusWidth")));
        check(defaults.length()==7);
        for (String key:ThemeColors.HEX) {
            check("".equals(defaults.getString(key)));
            check(ThemeColors.valid(key,"#aBc012"));
            check(!ThemeColors.valid(key,"#ABC012CD"));
            check(!ThemeColors.valid(key,57));
            check(!ThemeColors.valid(key,"url(https://example.test)"));
        }
        check(!ThemeColors.valid("unknown","#000000"));
        check(!ThemeColors.valid("accentMode","thing"));
        check(!ThemeColors.valid("focusWidth","0"));
        check(ThemeColors.accent(p,0xff887755,null,0xff182433)==0xff887755);
        JSONObject theme=new JSONObject().put("accentMode","custom").put("accentHex","#ff9B33")
                .put("surfaceHex","#252527").put("textHex","#ffffff").put("focusWidth","bold")
                .put("focusHex","#222222").put("wallpaper","gallery").put("wallSelected","private")
                .put("personal","unused").put("theme","amber");
        JSONObject portable=LucentThemes.filter(theme);
        check(!portable.has("wallpaper") && !portable.has("personal") && !portable.has("wallSelected"));
        check("#FF9B33".equals(portable.getString("accentHex")));
        check(!LucentThemes.filter(new JSONObject().put("wallpaper","photo-00000000000000000000000000000000")).has("wallpaper"));
        check(!LucentThemes.filter(new JSONObject().put("accentHex","#xyz")).has("accentHex"));
        check(store.save("Amber",theme));
        check(!store.save("Amber",defaults));
        check(!store.save("Line\nBreak",theme));
        check(!store.manage("Amber","bad\u202e"));
        check(store.names().size()==1);
        p.applyAppearance(store.get("Amber"));
        check(ThemeColors.stroke(p)==3.5f);
        check(ThemeColors.accent(p,0xff111122,null,0xff111111)==0xffff9b33);
        check(ThemePalette.contrast(ThemeColors.focus(p,0xffffffff,0xff222222),0xff222222)>=3);
        p.set("accentMode","wall");
        check(ThemeColors.accent(p,0xffcccccc,new int[]{0xff00ff00,0xff00ff00,0xff808080},0xff111111)==0xff00ff00);
        p.set("accentMode","album");
        check(ThemeColors.accent(p,0xffcccccc,null,0xff111111)==0xffcccccc);
        p.set("wallpaper","gallery");
        String space=SpaceTransfer.export("Sunrise",p,null);
        check(!space.contains("gallery") && space.contains("#FF9B33"));
        check("album".equals(new JSONObject(space).getJSONObject("appearance").getString("accentMode")));
        for (String time:new String[]{"22","24:01","02:60","07:00","-1:30"}) reject(()->LucentThemes.schedule("Amber",time,"07:00",theme));
        reject(()->LucentThemes.schedule("Amber","21:00","07:00",new JSONObject()));
        reject(()->LucentThemes.schedule("","21:00","07:00",theme));
        JSONObject schedule=LucentThemes.schedule("Amber","22:00","07:00",store.get("Amber"));
        check(LucentThemes.active(schedule,1319)==null);
        check(LucentThemes.active(schedule,1320)!=null);
        check(LucentThemes.active(schedule,419)!=null);
        check(LucentThemes.active(schedule,420)==null);
        p.set("themeSchedule",schedule);
        p.set("theme","mint");
        String before=p.json();
        check(p.scheduleAppearance(true,0));
        check(!p.scheduleAppearance(true,10));
        check("amber".equals(p.get("theme","ice")));
        check("custom".equals(p.get("accentMode","")));
        p.preview(new JSONObject().put("theme","violet"));
        check("violet".equals(p.get("theme","")));
        check("album".equals(p.get("accentMode","")));
        p.preview(null);
        check("amber".equals(p.get("theme","ice")));
        check(p.scheduleAppearance(false,10) && "mint".equals(p.get("theme","")));
        check(p.json().equals(before) && new Profile(c).json().equals(before));
        byte[] archive=ProfileArchive.exportCurrent(c);
        check(ProfileArchive.inspect(archive)!=null);
        String raw=new String(archive,StandardCharsets.UTF_8);
        check(raw.contains("themeSchedule") && raw.contains("accentMode") && !raw.contains("gallery"));
        JSONObject settings=PhoneDraft.read(p);
        JSONObject request=new JSONObject().put("settings",settings).put("name","Test").put("layout",new HomeLayouts.Layout().json());
        HomeLayouts layouts=new HomeLayouts(c);
        JSONObject palette=settings.getJSONObject("palette");
        palette.put("accentMode","custom").put("accentHex","#ccbbaa");
        PhoneDraft edit=new PhoneDraft(request,p,layouts,Collections.emptySet(),store);
        check("#CCBBAA".equals(edit.settings.getString("accentHex")));
        palette.put("accentHex","");
        reject(()->new PhoneDraft(request,p,layouts,Collections.emptySet(),store));
        palette.put("accentHex","#123456").put("unknown",true);
        reject(()->new PhoneDraft(request,p,layouts,Collections.emptySet(),store));
        settings.remove("palette");
        PhoneDraft legacy=new PhoneDraft(request,p,layouts,Collections.emptySet(),store);
        check("album".equals(legacy.settings.getString("accentMode")));
        System.out.println("Theme color checks passed ("+checks+" checks)");
    }
}
