package com.almog.nocturnetv;

import android.content.Context;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class ExtensionDocumentFixtures {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Extension document check "+(checks+1));
        checks++;
    }
    private interface Trial { void run() throws Exception; }
    private static void reject(Trial trial) throws Exception {
        try { trial.run(); throw new AssertionError("Invalid document accepted"); }
        catch (JSONException | IOException expected) { checks++; }
    }
    private static JSONObject example(String id) throws JSONException {
        return new JSONObject().put("id",id).put("schema",1).put("version",1).put("minLauncherBuild",31)
                .put("name","Catalog").put("nameHe","קטלוג").put("description","A local example")
                .put("descriptionHe","דוגמה מקומית").put("type","theme").put("capability","appearance.apply")
                .put("payload",new JSONObject().put("theme","mint"));
    }
    public static void main(String[] args) throws Exception {
        String json=example("check.local").toString();
        byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
        check(ExtensionDocument.read(new ByteArrayInputStream(bytes)).equals(json));
        check(ExtensionDocument.read(new ByteArrayInputStream(bytes) {
            private boolean zero=true;
            @Override public int read(byte[] b,int start,int count) {
                if (zero) {zero=false;return 0;}
                return super.read(b,start,Math.min(count,3));
            }
        }).equals(json));
        check(ExtensionDocument.read(new ByteArrayInputStream(new byte[16384])).length()==16384);
        reject(()->ExtensionDocument.read(null));
        reject(()->ExtensionDocument.read(new ByteArrayInputStream(new byte[16385])));
        reject(()->ExtensionDocument.read(new ByteArrayInputStream(new byte[]{-1,-2})));
        reject(()->ExtensionDocument.read(new ByteArrayInputStream(new byte[]{-30,-128})));
        JSONArray rows=new JSONArray().put(example("check.local")).put(example("check.other"));
        JSONObject envelope=new JSONObject().put("catalog",1).put("packages",rows);
        check(ExtensionDocument.isCatalog(envelope.toString()) && !ExtensionDocument.isCatalog(json));
        check(ExtensionDocument.catalog(envelope.toString()).size()==2);
        reject(()->ExtensionDocument.catalog(json));
        reject(()->ExtensionDocument.catalog(envelope.toString()+"!"));
        reject(()->ExtensionDocument.catalog("{\"catalog\":1,\"catalog\":1,\"packages\":"+rows+"}"));
        reject(()->ExtensionDocument.catalog("{\"catalog\":\"1\",\"packages\":"+rows+"}"));
        reject(()->ExtensionDocument.catalog("{\"catalog\":1,\"packages\":[]}"));
        reject(()->ExtensionDocument.catalog("{\"catalog\":1,\"packages\":"+rows+",\"autoInstall\":true}"));
        rows.put(example("check.other"));
        reject(()->ExtensionDocument.catalog(envelope.toString()));
        Context context=new Context();
        ExtensionRegistry registry=new ExtensionRegistry(context);
        ExtensionOptions options=new ExtensionOptions(context);
        ExtensionRegistry.Package source=ExtensionRegistry.parse(json);
        check(ExtensionDocument.current(registry,source)==null);
        check(registry.install(source));
        check(ExtensionDocument.current(registry,source)!=null);
        check(registry.enable(source.id,true));
        check(ExtensionDocument.current(registry,source)==null);
        ExtensionRegistry.Package current=registry.list().get(0);
        check(!options.configure(registry,source,"name","Name"));
        check(options.allowed(current.id) && !options.pinned(current.id));
        check(options.configure(registry,current,"name","My theme"));
        check("My theme".equals(options.title(current,true)));
        check(!options.configure(registry,current,"name","Bad\u202e"));
        check(options.configure(registry,current,"name",""));
        check(current.nameHe.equals(options.title(current,true)));
        check(options.configure(registry,current,"pin","on") && options.pinned(current.id));
        check(!options.configure(registry,current,"unrecognized","on"));
        check(!options.configure(registry,current,"block","?"));
        check(options.configure(registry,current,"block","on") && !options.allowed(current.id));
        LocalSpaces spaces=new LocalSpaces(context);
        check(spaces.create("Other",SpacePreset.CINEMA));
        check(!options.live() && !options.configure(registry,current,"pin","off"));
        ExtensionOptions other=new ExtensionOptions(context);
        check(other.pinned(current.id) && other.allowed(current.id));
        check(spaces.select(0));
        check(!options.allowed(current.id));
        check(registry.install(ExtensionRegistry.parse(example("check.local").put("version",2).toString())));
        check(!options.configure(registry,current,"pin","off"));
        check(ExtensionDocument.current(registry,current)==null);
        ExtensionRegistry.Package update=registry.list().get(0);
        update.payload.put("theme","violet");
        check(ExtensionDocument.current(registry,update)==null);
        check(registry.remove(current.id));
        options.removed(current.id);
        check(!options.pinned(current.id) && options.allowed(current.id));
        System.out.println("Extension document checks passed ("+checks+" checks)");
    }
}
