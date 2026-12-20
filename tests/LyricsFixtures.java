package com.almog.nocturnetv;

import org.json.JSONArray;
import org.json.JSONObject;

public final class LyricsFixtures {
    private static int count;

    private static void check(boolean condition) {
        count++;
        if (!condition) throw new AssertionError("Lyrics check " + count);
    }

    private static JSONObject range(int from, int to, long start, long end) throws Exception {
        return new JSONObject().put("from",from).put("to",to).put("startMs",start).put("endMs",end);
    }

    private static JSONObject line(String text, long start, long end) throws Exception {
        return new JSONObject().put("text",text).put("startMs",start).put("endMs",end);
    }

    private static JSONObject payload(JSONObject first, JSONObject second) throws Exception {
        return new JSONObject().put("schema",1).put("mediaId","take-1").put("durationMs",4000)
                .put("lines",new JSONArray().put(first).put(second));
    }

    public static void main(String[] args) throws Exception {
        JSONObject first = line("אור 🌙",100,1900)
                .put("words",new JSONArray().put(range(0,3,100,600)).put(range(4,6,700,1400)))
                .put("characters",new JSONArray().put(range(0,1,100,180)).put(range(1,2,200,240)));
        JSONObject second = line("נוף",1700,2800);
        JSONObject payload = payload(first,second);
        String raw = payload.toString();
        TimedLyrics sheet = TimedLyrics.read("take-1",4000,raw);
        check(sheet != null);
        check(sheet.activeLine(99) == -1 && sheet.upcomingLine(99) == 0);
        check(sheet.activeLine(100) == 0 && sheet.upcomingLine(100) == 1);
        check(sheet.activeLine(1699) == 0 && sheet.activeLine(1700) == 1);
        check(sheet.activeLine(2800) == -1 && sheet.upcomingLine(2800) == -1);
        check(sheet.lines[0].activeRange(170).to == 1);
        check(sheet.lines[0].activeRange(180).to == 3);
        check(sheet.lines[0].activeRange(230).from == 1);
        check(sheet.lines[0].activeRange(680) == null);
        check(sheet.lines[0].activeRange(900).to == 6);
        check(sheet.lines[1].activeRange(1800) == null);
        check(TimedLyrics.read("other-track",4000,raw) == null);
        check(TimedLyrics.read("take-1",4001,raw) == null);
        check(TimedLyrics.read("take-1",0,raw) == null);
        check(TimedLyrics.read(null,4000,raw) == null);
        check(TimedLyrics.read("take-1",4000,null) == null);
        check(TimedLyrics.read("take-1",4000,raw + "{}") == null);
        check(TimedLyrics.read("take-1",4000,raw + new String(new char[49_152]).replace('\0',' ')) == null);
        check(TimedLyrics.read("take-1",4000,raw.replace("\"startMs\":100","\"startMs\":\"100\"")) == null);
        check(TimedLyrics.read("take-1",4000,payload.put("schema",2).toString()) == null);
        payload.put("schema",1);
        first.put("words",new JSONArray().put(range(4,5,700,1400)));
        check(TimedLyrics.read("take-1",4000,payload.toString()) == null);
        first.put("words",new JSONArray().put(range(4,6,700,1901)));
        check(TimedLyrics.read("take-1",4000,payload.toString()) == null);
        first.remove("words");
        first.remove("characters");
        check(TimedLyrics.read("take-1",4000,payload.toString()) != null);
        second.put("text","a\u202eb");
        check(TimedLyrics.read("take-1",4000,payload.toString()) == null);
        second.put("text","חזרה").put("startMs",99);
        check(TimedLyrics.read("take-1",4000,payload.toString()) == null);
        second.put("startMs",2900).put("endMs",4001);
        check(TimedLyrics.read("take-1",4000,payload.toString()) == null);
        second.put("endMs",3100);
        check(TimedLyrics.read("take-1",4000,payload.toString()) != null);
        check(TimedLyrics.read("take-1",4000,"[[[[[[[0]]]]]]]") == null);
        System.out.println("Lyrics checks passed: " + count);
    }
}
