package com.almog.nocturnetv;

import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Provider-authored media timings, retained only during observation. */
final class TimedLyrics {
    static final String KEY = "com.almog.nocturnetv.lyrics.v1";
    static final int MAX_BYTES = 48 * 1024;
    private static final long MAX_DURATION_MS = 24 * 60 * 60 * 1000L;
    final Line[] lines;

    static final class Range {
        final int from, to;
        final long start, end;

        Range(int from, int to, long start, long end) {
            this.from = from;
            this.to = to;
            this.start = start;
            this.end = end;
        }

        boolean contains(long position) { return start <= position && position < end; }
    }

    static final class Line {
        final String text;
        final long start, end;
        final Range[] words, characters;

        Line(String text, long start, long end, Range[] words, Range[] characters) {
            this.text = text;
            this.start = start;
            this.end = end;
            this.words = words;
            this.characters = characters;
        }

        Range activeRange(long position) {
            for (Range character : characters) if (character.contains(position)) return character;
            for (Range word : words) if (word.contains(position)) return word;
            return null;
        }
    }

    private TimedLyrics(Line[] lines) { this.lines = lines; }

    static TimedLyrics read(String mediaId, long duration, String payload) {
        if (mediaId == null || mediaId.trim().isEmpty() || mediaId.length() > 512
                || duration <= 0 || duration > MAX_DURATION_MS
                || payload == null || payload.length() > MAX_BYTES
                || payload.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES || !bounded(payload))
            return null;
        try {
            JSONTokener tokens = new JSONTokener(payload);
            Object value = tokens.nextValue();
            if (!(value instanceof JSONObject) || tokens.nextClean() != 0) return null;
            JSONObject root = (JSONObject) value;
            if (integer(root,"schema") != 1 || !mediaId.equals(root.get("mediaId"))) return null;
            // Optional provider duration catches stale metadata even when a provider reuses an ID.
            if (root.has("durationMs") && integer(root,"durationMs") != duration) return null;
            JSONArray records = root.getJSONArray("lines");
            if (records.length() == 0 || records.length() > 256) return null;
            Line[] lines = new Line[records.length()];
            long previous = -1;
            for (int i = 0; i < lines.length; i++) {
                JSONObject item = records.getJSONObject(i);
                Object rawText = item.get("text");
                if (!(rawText instanceof String)) return null;
                String text = (String) rawText;
                long start = integer(item,"startMs"), end = integer(item,"endMs");
                if (text.trim().isEmpty() || text.length() > 512 || !readable(text)
                        || start < 0 || start < previous || end <= start || end > duration) return null;
                lines[i] = new Line(text,start,end,ranges(item,"words",text,start,end),
                        ranges(item,"characters",text,start,end));
                previous = start;
            }
            return new TimedLyrics(lines);
        } catch (Exception invalid) {
            return null;
        }
    }

    private static long integer(JSONObject item, String name) throws JSONException {
        Object value = item.get(name);
        if (!(value instanceof Integer || value instanceof Long)) throw new JSONException(name);
        return ((Number)value).longValue();
    }

    private static Range[] ranges(JSONObject line, String key, String text, long start, long end)
            throws JSONException {
        if (!line.has(key)) return new Range[0];
        JSONArray parts = line.getJSONArray(key);
        if (parts.length() > 512) throw new JSONException(key);
        Range[] ranges = new Range[parts.length()];
        int cursor = 0;
        long lastEnd = start;
        for (int i = 0; i < ranges.length; i++) {
            JSONObject item = parts.getJSONObject(i);
            long from = integer(item,"from"), to = integer(item,"to");
            long at = integer(item,"startMs"), until = integer(item,"endMs");
            if (from < cursor || to <= from || to > text.length()
                    || !boundary(text,(int)from) || !boundary(text,(int)to)
                    || at < lastEnd || until <= at || until > end) throw new JSONException(key);
            ranges[i] = new Range((int)from,(int)to,at,until);
            cursor = (int)to;
            lastEnd = until;
        }
        return ranges;
    }

    private static boolean boundary(String text, int offset) {
        return offset == 0 || offset == text.length() || !Character.isLowSurrogate(text.charAt(offset));
    }

    private static boolean readable(String text) {
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            if (Character.isISOControl(cp) || (cp >= 0xd800 && cp <= 0xdfff)
                    || (cp >= 0x202a && cp <= 0x202e) || (cp >= 0x2066 && cp <= 0x2069)) return false;
            i += Character.charCount(cp);
        }
        return true;
    }

    int activeLine(long position) {
        for (int i = lines.length - 1; i >= 0; i--)
            if (lines[i].start <= position && position < lines[i].end) return i;
        return -1;
    }

    int upcomingLine(long position) {
        for (int i = 0; i < lines.length; i++) if (lines[i].start > position) return i;
        return -1;
    }

    /** Bound nesting before handing a provider string to the platform JSON parser. */
    private static boolean bounded(String payload) {
        boolean quoted = false, escaped = false;
        int depth = 0;
        for (int i = 0; i < payload.length(); i++) {
            char ch = payload.charAt(i);
            if (ch == '\0') return false;
            if (quoted) {
                if (escaped) escaped = false;
                else if (ch == '\\') escaped = true;
                else if (ch == '"') quoted = false;
            } else if (ch == '"') quoted = true;
            else if (ch == '\'' || ch == '/' || ch == '#') return false;
            else if (ch == '[' || ch == '{') { if (++depth > 6) return false; }
            else if (ch == ']' || ch == '}') { if (--depth < 0) return false; }
        }
        return depth == 0 && !quoted;
    }
}
