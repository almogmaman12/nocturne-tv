package com.almog.nocturnetv;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Shared file boundary for the TV and the offline SDK. The caller owns the stream. */
final class ExtensionDocument {
    private ExtensionDocument() {}
    static String read(InputStream input) throws IOException {
        if (input==null) throw new IOException("Document unavailable");
        byte[] bytes=new byte[ExtensionRegistry.MAX_BYTES+1];
        int position=0;
        while (position<bytes.length) {
            int n=input.read(bytes,position,bytes.length-position);
            if (n<0) break;
            if (n==0) {
                int value=input.read();
                if (value<0) break;
                bytes[position++]=(byte)value;
            } else position+=n;
        }
        if (position==bytes.length) throw new IOException("Package size");
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes,0,position)).toString();
    }

    static boolean same(ExtensionRegistry.Package expected,ExtensionRegistry.Package now) {
        return expected!=null && now!=null && expected.id.equals(now.id) && expected.type.equals(now.type)
                && expected.version==now.version && expected.enabled==now.enabled
                && expected.minLauncherBuild==now.minLauncherBuild && expected.name.equals(now.name)
                && expected.nameHe.equals(now.nameHe) && expected.description.equals(now.description)
                && expected.descriptionHe.equals(now.descriptionHe)
                && expected.screenshotData().equals(now.screenshotData())
                && expected.payload.toString().equals(now.payload.toString());
    }

    static ExtensionRegistry.Package current(ExtensionRegistry registry,ExtensionRegistry.Package expected) {
        try {
            for (ExtensionRegistry.Package item:registry.list()) if (same(expected,item)) return item;
        } catch (JSONException unreadable) { /* Suppress stale actions until the manager can review the registry. */ }
        return null;
    }

    static boolean isCatalog(String raw) throws JSONException {
        if (raw==null || raw.length()>ExtensionRegistry.MAX_BYTES
                || raw.getBytes(StandardCharsets.UTF_8).length>ExtensionRegistry.MAX_BYTES)
            throw new JSONException("Package size");
        Object value=new ExtensionRegistry.RegistryJson(raw).read();
        return value instanceof JSONObject && ((JSONObject)value).has("catalog");
    }

    static List<ExtensionRegistry.Package> catalog(String raw) throws JSONException {
        if (raw==null || raw.length()>ExtensionRegistry.MAX_BYTES
                || raw.getBytes(StandardCharsets.UTF_8).length>ExtensionRegistry.MAX_BYTES)
            throw new JSONException("Package size");
        Object value=new ExtensionRegistry.RegistryJson(raw).read();
        if (!(value instanceof JSONObject)) throw new JSONException("Catalog");
        JSONObject envelope=(JSONObject)value;
        if (envelope.length()!=2 || !(envelope.opt("catalog") instanceof Number)
                || !"1".equals(envelope.optString("catalog"))) throw new JSONException("Catalog schema");
        JSONArray rows=envelope.getJSONArray("packages");
        if (rows.length()<1 || rows.length()>ExtensionRegistry.MAX_PACKAGES) throw new JSONException("Catalog count");
        Set<String> ids=new HashSet<>();
        List<ExtensionRegistry.Package> result=new ArrayList<>();
        for (int i=0;i<rows.length();i++) {
            ExtensionRegistry.Package item=ExtensionRegistry.parse(rows.getJSONObject(i).toString());
            if (!ids.add(item.id)) throw new JSONException("Duplicate package");
            result.add(item);
        }
        return result;
    }
}
