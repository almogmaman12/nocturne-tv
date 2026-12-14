package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/** Bounded, optional launch counts. Never exported with launcher settings. */
final class LocalSuggestions {
    private final SharedPreferences data;

    LocalSuggestions(Context context) {
        data = context.getSharedPreferences("nocturne_suggestions", Context.MODE_PRIVATE);
    }

    void record(String id) {
        JSONObject json = history();
        if (!json.has(id) && json.length() >= 128) return;
        int segment = LocalTime.now().getHour() < 14 ? 0 : 1;
        JSONObject item = json.optJSONObject(id);
        if (item == null) item = new JSONObject();
        try {
            String key = Integer.toString(segment);
            item.put(key, Math.min(1000, item.optInt(key) + 1));
            item.put("used", System.currentTimeMillis());
            json.put(id, item);
            data.edit().putString("counts", json.toString()).apply();
        } catch (JSONException ignored) { }
    }

    List<String> ranked() {
        JSONObject json = history();
        String now = LocalTime.now().getHour() < 14 ? "0" : "1";
        String other = "0".equals(now) ? "1" : "0";
        List<String> ids = new ArrayList<>();
        for (Iterator<String> keys = json.keys(); keys.hasNext();) {
            String id = keys.next();
            if (json.optJSONObject(id) != null) ids.add(id);
        }
        ids.sort(Comparator.comparingInt((String id) -> score(json.optJSONObject(id), now, other)).reversed()
                .thenComparing(Comparator.comparingLong((String id) -> json.optJSONObject(id).optLong("used")).reversed()));
        return ids;
    }

    void reset() { data.edit().remove("counts").apply(); }

    private JSONObject history() {
        try { return new JSONObject(data.getString("counts", "{}")); }
        catch (JSONException corrupt) { return new JSONObject(); }
    }

    private static int score(JSONObject item, String segment, String other) {
        return item.optInt(segment) * 3 + item.optInt(other);
    }
}
