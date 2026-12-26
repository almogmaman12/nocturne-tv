package com.almog.nocturnetv;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Examples are available offline so they use the same installation path as imported packages. */
final class ExtensionExamples {
    private ExtensionExamples() {}

    static List<ExtensionRegistry.Package> all() throws JSONException {
        List<ExtensionRegistry.Package> list = new ArrayList<>();
        list.add(example("sample.twilight", "Twilight", "דמדומים",
                "Violet accents, muted reflections and a warm background.",
                "גוני סגול, השתקפות עדינה ורקע חמים.",
                "theme", "appearance.apply", new JSONObject()
                        .put("theme", "violet").put("lucentAppearance", "dark").put("wallpaper", "dusk")
                        .put("lucentReflection", "soft").put("glassOpacity", "airy")));
        list.add(example("sample.analog", "Quiet Clock", "שעון שקט",
                "A simple analog clock for the Ambient screen.", "שעון מחוגים פשוט לתצוגת האווירה.",
                "ambient", "ambient.apply", new JSONObject().put("style", "analog")));
        list.add(example("sample.dashboard", "Daily Dashboard", "לוח יומי",
                "Calendar, weather and system information arranged across Home.",
                "יומן, מזג אוויר ומידע על המכשיר במסך הבית.",
                "widgets", "widgets.layout", new JSONObject("{\"modules\":[\"calendar\",\"weather\",\"system\"],"
                        + "\"cells\":{\"calendar\":\"0,1,8,4\",\"weather\":\"8,1,6,4\",\"system\":\"14,1,6,4\"}}")));
        list.add(example("sample.cinemaspace", "Cinema Space", "מרחב קולנוע",
                "Create a cinema Space with an Obsidian backdrop, favorites and recent apps.",
                "יצירת מרחב קולנוע עם רקע אובסידיאן, מועדפים ואפליקציות אחרונות.",
                "space", "space.create", new JSONObject().put("preset", "CINEMA")));
        list.add(example("sample.lakeside", "Lakeside Light", "אור על האגם",
                "Choose Stillwater or Tideline with moving Dawn lighting.",
                "בחירה בין אגם שקט לקו גאות עם תאורת שחר בתנועה.",
                "wallpapers", "wallpaper.choose", new JSONObject()
                        .put("wallpapers", new JSONArray().put("stillwater").put("tideline"))
                        .put("light", "dawn")));
        list.add(example("sample.quickcontrols", "Everyday Controls", "בקרה יומיומית",
                "Put Wi-Fi, audio, and Ambient at the top of Control Center.",
                "סידור רשת אלחוטית, שמע ותצוגת אווירה בראש מרכז הבקרה.",
                "controls", "controls.layout", new JSONObject()
                        .put("tiles", new JSONArray().put("wifi").put("audio").put("ambient"))
                        .put("wide", new JSONArray().put("wifi"))));
        list.add(example("sample.eveningscene", "Evening Scene", "תמונת ערב",
                "Review a routine that chooses Dusk and the analog Ambient clock.", "בדקו שגרה שבוחרת טפט דמדומים ושעון מחוגים בתצוגת האווירה.", "routine", "routine.create",
                new JSONObject().put("steps", new JSONArray()
                        .put(new JSONObject().put("action", "wallpaper").put("value", "dusk"))
                        .put(new JSONObject().put("action", "ambient").put("value", "analog")))));
        return list;
    }

    static ExtensionRegistry.Package updateFor(ExtensionRegistry.Package installed) throws JSONException {
        if (!"sample.twilight".equals(installed.id) || !"theme".equals(installed.type) || installed.version >= 2) return null;
        return ExtensionRegistry.parse(new JSONObject().put("schema", 1).put("version", 2)
                .put("minLauncherBuild", 35).put("id", "sample.twilight")
                .put("name", "Twilight").put("nameHe", "דמדומים")
                .put("description", "Violet accents, soft shadows and a darker evening backdrop.")
                .put("descriptionHe", "גוני סגול, צללים רכים ורקע ערב כהה יותר.")
                .put("type", "theme").put("capability", "appearance.apply")
                .put("payload", new JSONObject().put("theme", "violet").put("lucentAppearance", "dark")
                        .put("wallpaper", "obsidian").put("lucentReflection", "soft")
                        .put("glassOpacity", "airy").put("lucentShadow", "soft")).toString());
    }

    private static ExtensionRegistry.Package example(String id, String name, String nameHe, String description,
            String descriptionHe, String type, String capability, JSONObject payload) throws JSONException {
        return ExtensionRegistry.parse(new JSONObject().put("schema", 1).put("version", 1).put("minLauncherBuild",
                "routine".equals(type) ? 39 : java.util.Arrays.asList("theme", "ambient", "widgets").contains(type) ? 31 : 33)
                .put("id", id).put("name", name).put("nameHe", nameHe).put("description", description)
                .put("descriptionHe", descriptionHe).put("type", type).put("capability", capability)
                .put("payload", payload).toString());
    }
}
