package com.almog.nocturnetv;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;
import org.json.JSONException;
import org.json.JSONObject;

public final class VisualPackFixtures {
    private static int checks;
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Visual pack check "+(checks+1));
        checks++;
    }
    private static JSONObject sample() throws Exception {
        return new JSONObject(new String(Files.readAllBytes(Paths.get("examples/afterglow.horizon.json")),StandardCharsets.UTF_8));
    }
    private static void reject(JSONObject manifest) throws Exception {
        try { ExtensionRegistry.parse(manifest.toString()); throw new AssertionError("Invalid visual package accepted"); }
        catch (JSONException expected) { checks++; }
    }
    private static JSONObject shot(int size) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] raw=new byte[size];
        if (size>4) {raw[0]=(byte)248;raw[2]=7;raw[3]=(byte)224;raw[5]=31;}
        try (DeflaterOutputStream z=new DeflaterOutputStream(out)) {z.write(raw);}
        return new JSONObject().put("width",80).put("rgb565",Base64.getEncoder().encodeToString(out.toByteArray()));
    }
    public static void main(String[] args) throws Exception {
        Context c=new Context();
        Profile profile=new Profile(c);
        check(PackDesign.selected(profile)==null);
        ExtensionRegistry.Package item=ExtensionRegistry.parse(sample().toString());
        check("artwork".equals(item.type));
        PackDesign pack=PackDesign.read(item.payload);
        check(pack.banners && pack.icons && pack.ink==0xfffff4e6);
        check("original".equals(pack.markFor("any.app")));
        profile.set(PackDesign.KEY,pack.json().toString());
        check(PackDesign.selected(profile)!=null);
        profile.setSafeMode(true);
        check(PackDesign.selected(profile)==null);
        profile.setSafeMode(false);
        check(new String(ProfileArchive.exportCurrent(c),StandardCharsets.UTF_8).contains("artworkPack"));
        profile.set(PackDesign.KEY,"{");
        check(PackDesign.selected(profile)==null);
        check(!new String(ProfileArchive.exportCurrent(c),StandardCharsets.UTF_8).contains("artworkPack"));
        for (String field:new String[]{"left","right","ink","format","mark","motif","url"}) {
            JSONObject manifest=sample();manifest.getJSONObject("payload").put(field,"invalid");reject(manifest);
        }
        reject(sample().put("minLauncherBuild",50));
        reject(sample().put("capability","appearance.apply"));
        JSONObject manifest=sample();
        JSONObject options=new JSONObject().put("app.player","music");
        manifest.getJSONObject("payload").put("overrides",options);
        PackDesign custom=PackDesign.read(ExtensionRegistry.parse(manifest.toString()).payload);
        check("music".equals(custom.markFor("app.player")));
        options.put("app.player","url");reject(manifest);
        options.remove("app.player");options.put("../file","play");reject(manifest);
        for (String kind:Arrays.asList("icons","banners","both")) {
            JSONObject payload=sample().getJSONObject("payload").put("format",kind);
            PackDesign design=PackDesign.read(payload);
            check(design.icons==!"banners".equals(kind) && design.banners==!"icons".equals(kind));
            check(kind.equals(design.json().getString("format")));
        }
        int length=80*45*2;
        JSONObject preview=shot(length);
        ExtensionRegistry.Package display=ExtensionRegistry.parse(sample().put("screenshot",preview).toString());
        PackScreenshot screenshot=display.screenshot();
        check(screenshot.width==80 && screenshot.height==45);
        int[] rgb=screenshot.pixels();
        check(rgb.length==3600 && rgb[0]==0xffff0000 && rgb[1]==0xff00ff00 && rgb[2]==0xff0000ff);
        check(!ExtensionDocument.same(display,item));
        ExtensionRegistry registry=new ExtensionRegistry(c);
        check(registry.install(display));
        check(Arrays.equals(rgb,registry.list().get(0).screenshot().pixels()));
        reject(sample().put("screenshot",shot(length-1)));
        reject(sample().put("screenshot",shot(length+1)));
        reject(sample().put("screenshot",shot(length).put("width",1000000)));
        reject(sample().put("screenshot",shot(length).put("rgb565","not an image")));
        reject(sample().put("screenshot",shot(length).put("extra",true)));
        reject(sample().put("screenshot",shot(length).put("rgb565",preview.getString("rgb565")+"AAAA")));
        JSONObject twilight=new JSONObject(new String(Files.readAllBytes(Paths.get("examples/twilight.horizon.json")),StandardCharsets.UTF_8));
        twilight.put("screenshot",preview);
        reject(twilight);
        twilight.put("minLauncherBuild",51);
        twilight.getJSONObject("payload").put("accentMode","custom");
        reject(twilight);
        twilight.getJSONObject("payload").put("accentHex","#00fFaA");
        check("#00FFAA".equals(ExtensionRegistry.parse(twilight.toString()).payload.getString("accentHex")));
        System.out.println("Visual pack checks passed ("+checks+" checks)");
    }
}
