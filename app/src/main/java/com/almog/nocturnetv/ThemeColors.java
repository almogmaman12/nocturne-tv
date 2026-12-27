package com.almog.nocturnetv;

import java.util.Arrays;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** The portable palette contains only color choices, never pixels, media IDs or photo names. */
final class ThemeColors {
    static final String[] HEX={"accentHex","canvasHex","surfaceHex","textHex","focusHex"};
    static final String MODE="accentMode", WIDTH="focusWidth";
    static final String[] MODES={"base","custom","wall","album"};
    static final String[] WIDTHS={"normal","fine","bold"};
    private ThemeColors() {}

    static boolean key(String key) {
        return MODE.equals(key) || WIDTH.equals(key) || Arrays.asList(HEX).contains(key);
    }

    static boolean valid(String key,Object value) {
        if (!(value instanceof String)) return false;
        if (MODE.equals(key)) return Arrays.asList(MODES).contains(value);
        if (WIDTH.equals(key)) return Arrays.asList(WIDTHS).contains(value);
        return Arrays.asList(HEX).contains(key) && ("".equals(value) || ThemePalette.validHex((String)value));
    }

    static String fallback(String key) {
        return MODE.equals(key) ? "base" : WIDTH.equals(key) ? "normal" : "";
    }

    static JSONObject read(Profile p) throws JSONException {
        JSONObject result=new JSONObject();
        for (String key:HEX) result.put(key,value(p,key));
        return result.put(MODE,value(p,MODE)).put(WIDTH,value(p,WIDTH));
    }

    private static String value(Profile p,String key) {
        String v=p.get(key,fallback(key));
        return valid(key,v)?v:fallback(key);
    }

    static int color(Profile p,String key,int fallback) {
        String v=p.get(key,"");
        return ThemePalette.validHex(v)?ThemePalette.parse(v):fallback;
    }

    static void copy(JSONObject source,JSONObject target) throws JSONException {
        for (String key:HEX) if (valid(key,source.opt(key))) target.put(key,source.getString(key).toUpperCase(Locale.ROOT));
        for (String key:new String[]{MODE,WIDTH}) if (valid(key,source.opt(key))) target.put(key,source.getString(key));
    }

    static int accent(Profile p,int base,int[] pixels,int surface) {
        String mode=p.get(MODE,"base");
        if ("base".equals(mode)) return base;
        int raw="custom".equals(mode)?color(p,"accentHex",base):ThemePalette.derive(pixels,base);
        return ThemePalette.readable(raw,surface,3.0);
    }

    static int focus(Profile p,int accent,int surface) {
        return ThemePalette.readable(color(p,"focusHex",accent),surface,3.0);
    }

    static float stroke(Profile p) {
        String width=p.get(WIDTH,"normal");
        return "bold".equals(width)?3.5f:"fine".equals(width)?1f:1.5f;
    }
}
