package com.almog.nocturnetv;

import java.util.Arrays;
import java.util.Iterator;
import org.json.JSONException;
import org.json.JSONObject;

/** Named native tile designs. Packages supply no program, font, file path or executable drawing data. */
final class PackDesign {
    static final String KEY="artworkPack";
    final String motif,format,mark;
    final int left,right,ink;
    final boolean icons,banners;
    private final JSONObject overrides;

    private PackDesign(JSONObject value) throws JSONException {
        motif=choice(value,"motif","halo","ribbons","steps");
        format=choice(value,"format","icons","banners","both");
        mark=choice(value,"mark","original","letter");
        left=color(value,"left");
        right=color(value,"right");
        ink=color(value,"ink");
        icons=!"banners".equals(format);
        banners=!"icons".equals(format);
        overrides=new JSONObject();
        if (value.has("overrides")) {
            JSONObject source=value.getJSONObject("overrides");
            if (source.length()>32) throw new JSONException("Too many artwork targets");
            for (Iterator<String> it=source.keys();it.hasNext();) {
                String app=it.next();
                if (app.length()>160 || !app.matches("[A-Za-z][A-Za-z0-9_]*(?:[.][A-Za-z][A-Za-z0-9_]*)+"))
                    throw new JSONException("Invalid artwork target");
                overrides.put(app,choice(source,app,"original","letter","play","star","screen","music"));
            }
        }
        if (value.length()!=(value.has("overrides")?7:6)) throw new JSONException("Artwork fields");
    }

    static PackDesign read(JSONObject value) throws JSONException { return new PackDesign(value); }
    static PackDesign selected(Profile profile) {
        if (profile==null || profile.safeMode()) return null;
        String raw=profile.get(KEY,"");
        if (raw.isEmpty() || raw.length()>8192) return null;
        try {
            Object value=new ExtensionRegistry.RegistryJson(raw).read();
            return value instanceof JSONObject?read((JSONObject)value):null;
        } catch (JSONException invalid) { return null; }
    }
    String markFor(String app) { return overrides.optString(app,mark); }
    JSONObject json() throws JSONException {
        JSONObject out=new JSONObject().put("format",format).put("motif",motif).put("mark",mark)
                .put("left",ThemePalette.hex(left)).put("right",ThemePalette.hex(right)).put("ink",ThemePalette.hex(ink));
        if (overrides.length()>0) out.put("overrides",new JSONObject(overrides.toString()));
        return out;
    }
    private static String choice(JSONObject value,String key,String...choices) throws JSONException {
        Object choice=value.opt(key);
        if (!(choice instanceof String) || !Arrays.asList(choices).contains(choice)) throw new JSONException("Artwork choice");
        return (String)choice;
    }
    private static int color(JSONObject value,String key) throws JSONException {
        if (!(value.opt(key) instanceof String) || !ThemePalette.validHex(value.getString(key)))
            throw new JSONException("Invalid artwork color");
        return ThemePalette.parse(value.getString(key));
    }
}
