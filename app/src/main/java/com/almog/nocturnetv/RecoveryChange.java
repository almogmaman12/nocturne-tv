package com.almog.nocturnetv;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One reviewable, reversible change to a single checkpoint component. */
final class RecoveryChange {
    enum Module {
        GLASS("glassOpacity","lucentReflection","lucentQuality","lucentCorners","lucentShadow","lucentDepth"),
        COLORS("theme","accentMode","accentHex","canvasHex","surfaceHex","textHex","focusHex","focusWidth"),
        TYPE("lucentType","lucentTextScale","lucentTextWeight"),
        MOTION("motion","motionProfile","liveLight","dynamicArtwork"),
        SOUNDS("lucentSound","lucentNavigationSound","lucentSoundVolume","lucentSoundMuted"),
        CONTROLS("controlTiles","wideTiles","controlStyle","tileOrderCustom","controlCatalog","lucentControlApps"),
        QUICK("shortcuts","shortcutsConfigured"),
        AMBIENT("ambient","lucentAmbientStyle","ambientTimedStyle","ambientTimedFrom","ambientTimedUntil",
                "ambientPhotosInterval","ambientPhotosAllSpaces","ambientPhotoAlbum"),
        SCHEDULE("lucentMorningLayout","lucentDayLayout","lucentDuskLayout","lucentEveningLayout");
        final List<String> keys=new ArrayList<>();
        Module(String... values) { keys.addAll(Arrays.asList(values)); }
    }

    final int kind, count;
    final String before, after;
    private RecoveryChange(int kind, String before, JSONObject after, int count) {
        this.kind=kind;
        this.before=before;
        this.after=after.toString();
        this.count=count;
    }

    static RecoveryChange reset(String before, Module module) throws JSONException {
        JSONObject profile=Profile.validate(before);
        int count=0;
        for (String key:module.keys) if (profile.remove(key)!=null) count++;
        if (module==Module.AMBIENT) {
            for (String[] option:AmbientPlan.OPTIONS) if (profile.remove(option[0])!=null) count++;
        }
        return new RecoveryChange(0,before,profile,count);
    }

    static Map<String,Integer> missing(int kind,String before,Collection<String> installed) throws JSONException {
        Map<String,Integer> result=new LinkedHashMap<>();
        walk(kind,before,null,null,result);
        result.keySet().removeAll(installed);
        return result;
    }

    static RecoveryChange replace(int kind,String before,String from,String to,
                                  Set<String> installed,Set<String> visible) throws JSONException {
        if (installed.contains(from) || !app(from) || !app(to) || !installed.contains(to) || !visible.contains(to))
            throw new JSONException("Application list changed");
        Map<String,Integer> totals=new LinkedHashMap<>();
        JSONObject after=walk(kind,before,from,to,totals);
        return new RecoveryChange(kind,before,after,totals.getOrDefault(from,0));
    }

    private static boolean app(String id) {
        return id!=null && id.matches("[a-zA-Z0-9_]+(?:[.][a-zA-Z0-9_]+)*") && id.length()<=210;
    }
    private static void count(Map<String,Integer> counts,String id) {
        if (app(id)) counts.put(id,counts.getOrDefault(id,0)+1);
    }

    /** Never remap permissions, account data, hidden status, recents, automation or learned history. */
    private static JSONObject walk(int kind,String raw,String from,String to,Map<String,Integer> counts)
            throws JSONException {
        if (kind==0) {
            JSONObject value=Profile.validate(raw);
            for (String key:Arrays.asList("favorites","lucentControlApps","shortcuts")) {
                JSONArray list=value.optJSONArray(key);
                if (list==null) continue;
                String prefix="shortcuts".equals(key)?"app:":"";
                List<String> updated=replaceList(list,prefix,from,to,counts);
                if (updated!=null) value.put(key,new JSONArray(updated));
            }
            JSONObject metadata=value.optJSONObject(AppFolders.DETAILS);
            if (metadata!=null) {
                for (java.util.Iterator<String> it=metadata.keys();it.hasNext();) {
                    JSONObject detail=metadata.getJSONObject(it.next());
                    String selected=detail.optString("icon");
                    if (!selected.startsWith("app:")) continue;
                    count(counts,selected.substring(4));
                    if (from!=null && selected.equals("app:"+from)) detail.put("icon","app:"+to);
                }
            }
            JSONObject folders=value.optJSONObject("categories");
            if (folders==null) return value;
            AppFolders edited=null;
            for (java.util.Iterator<String> it=folders.keys();it.hasNext();) {
                String name=it.next();
                List<String> updated=replaceList(folders.getJSONArray(name),"",from,to,counts);
                if (updated!=null) {
                    if (edited==null) edited=new AppFolders(value.toString());
                    edited.setMembers(name,updated);
                }
            }
            return edited==null?value:Profile.validate(edited.json());
        }
        if (kind!=1) throw new JSONException("Unsupported component");
        JSONObject value=new JSONObject(raw);
        JSONObject layouts=value.getJSONObject("layouts");
        for (java.util.Iterator<String> it=layouts.keys();it.hasNext();) {
            JSONObject layout=layouts.getJSONObject(it.next());
            String shortcut=layout.optString("shortcut");
            count(counts,shortcut);
            if (shortcut.equals(from)) layout.put("shortcut",to);
            JSONArray apps=layout.optJSONArray("apps");
            if (apps==null) continue;
            List<String> updated=replaceList(apps,"",from,to,counts);
            if (updated!=null) layout.put("apps",new JSONArray(updated));
        }
        return value;
    }

    private static List<String> replaceList(JSONArray list,String prefix,String from,String to,Map<String,Integer> counts)
            throws JSONException {
        List<String> old=new ArrayList<>();
        for (int i=0;i<list.length();i++) {
            String token=list.getString(i);
            old.add(token);
            if (token.startsWith(prefix)) count(counts,token.substring(prefix.length()));
        }
        if (from==null || !old.contains(prefix+from)) return null;
        // If the replacement is already pinned, keep its original position and all unrelated entries.
        boolean exists=old.contains(prefix+to);
        List<String> result=new ArrayList<>();
        for (String entry:old) {
            if (!entry.equals(prefix+from)) result.add(entry);
            else if (!exists) {result.add(prefix+to);exists=true;}
        }
        return result;
    }
}
