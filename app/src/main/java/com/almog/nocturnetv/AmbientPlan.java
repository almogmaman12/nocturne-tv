package com.almog.nocturnetv;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Space-local, wall-clock Ambient choices. All time windows are half open. */
final class AmbientPlan {
    static final String[] STYLES={"landscape","black","glass","playing","weather","calendar","analog","photos","gallery","dashboard","music"};
    static final String[] CARDS={"weather","calendar","playing","network","ram","storage","server","note","countdown","analog"};
    static final String[][] OPTIONS={
        {"ambientDensity","balanced","minimal","full"},
        {"ambientLayout","grid","row","column"},
        {"ambientPosition","center","start","end"},
        {"ambientTransition","fade","cut","slow"},
        {"ambientBackdrop","wall","gallery","photos","black"},
        {"ambientCard1","weather","calendar","playing","network","ram","storage","server","note","countdown","analog"},
        {"ambientCard2","calendar","weather","playing","network","ram","storage","server","note","countdown","analog"},
        {"ambientCard3","playing","calendar","weather","network","ram","storage","server","note","countdown","analog"},
        {"ambientCard4","network","weather","calendar","playing","ram","storage","server","note","countdown","analog"}
    };
    static final String KEY="lucentAmbientStyle",TIMED="ambientTimedStyle",FROM="ambientTimedFrom",UNTIL="ambientTimedUntil";
    final String style,density,layout,position,transition,backdrop;
    final List<String> cards;
    final int columns;
    final boolean low;
    AmbientPlan(Profile p,int now,boolean efficient) {
        style=style(p,now);
        low=efficient;
        density=value(p,0);
        layout=value(p,1);
        position=value(p,2);
        transition=efficient || p.enabled("reduceMotion",false)?"cut":value(p,3);
        backdrop="dashboard".equals(style)?value(p,4):"photos".equals(style) || "gallery".equals(style)
                || "black".equals(style)?style:"wall";
        List<String> visible=new ArrayList<>();
        int count="minimal".equals(density)?1:"full".equals(density)?4:2;
        for (int i=0;i<4 && visible.size()<count;i++) {
            String card=value(p,5+i);
            if (!visible.contains(card)) visible.add(card);
        }
        cards=Collections.unmodifiableList(visible);
        columns="row".equals(layout)?cards.size():"column".equals(layout)?1:Math.min(2,cards.size());
    }
    static boolean has(String[] options,String value) { return Arrays.asList(options).contains(value); }
    static String value(Profile p,int index) {
        String[] rule=OPTIONS[index];
        String raw=p.get(rule[0],rule[1]);
        return Arrays.asList(rule).subList(1,rule.length).contains(raw)?raw:rule[1];
    }
    static String style(Profile p,int minute) {
        String timed=p.get(TIMED,"off");
        if (has(STYLES,timed) && WallpaperCycle.active(minute,WallpaperCycle.minutes(p.get(FROM,"22:00"),-1),
                WallpaperCycle.minutes(p.get(UNTIL,"07:00"),-1))) return timed;
        String raw=p.get(KEY,STYLES[0]);
        return has(STYLES,raw)?raw:STYLES[0];
    }
    static boolean valid(String key,String value) {
        if (TIMED.equals(key)) return "off".equals(value) || has(STYLES,value);
        if (KEY.equals(key)) return has(STYLES,value);
        if (FROM.equals(key) || UNTIL.equals(key)) return WallpaperCycle.minutes(value,-1)>=0;
        for (String[] rule:OPTIONS)
            if (rule[0].equals(key)) return Arrays.asList(rule).subList(1,rule.length).contains(value);
        return false;
    }
    static JSONObject swap(Profile p,int index,String chosen) throws JSONException {
        if (index<0 || index>=4 || !has(CARDS,chosen)) throw new JSONException("Invalid ambient card");
        JSONObject draft=new JSONObject(p.json());
        String before=value(p,5+index);
        for (int n=0;n<4;n++)
            if (n!=index && chosen.equals(value(p,5+n))) draft.put(OPTIONS[5+n][0],before);
        return draft.put(OPTIONS[5+index][0],chosen);
    }
    int shift(long minute,boolean horizontal) {
        return horizontal ? ((int)Math.floorMod(minute,7L)-3)*5 : ((int)Math.floorMod(minute,5L)-2)*7;
    }
    static int duration(String transition) { return "cut".equals(transition)?0:"slow".equals(transition)?1400:460; }
}
