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
        list.add(example("sample.launchersearch", "Launcher Search Phrases", "ביטויי חיפוש במשגר",
                "Find launcher screens using alternate English and Hebrew phrases.",
                "מצאו מסכים במשגר בעזרת ביטויים חלופיים בעברית ובאנגלית.",
                "search", "search.aliases", new JSONObject().put("aliases", new JSONArray()
                        .put(alias("Switch rooms", "החלפת חדרים", "spaces"))
                        .put(alias("Daily rules", "כללים יומיים", "routines"))
                        .put(alias("Room previews", "תצוגות מקדימות של חדרים", "gallery"))
                        .put(alias("Arrange widgets", "סידור רכיבים", "editor"))
                        .put(alias("Local service overview", "סקירת שירותים מקומיים", "server-status"))
                        .put(alias("Smart home menu", "תפריט בית חכם", "home-assistant"))
                        .put(alias("Launcher repair", "תיקון המשגר", "recovery"))
                        .put(alias("Album artwork stage", "במת עטיפות אלבומים", "music")))));
        list.add(example("sample.integrations", "Integration Shortcuts", "קיצורי שילובים",
                "Review shortcuts to local server status, Home Assistant, Music Stage and Jellyfin connection settings.",
                "בדקו קיצורים למצב השרת המקומי, ל־Home Assistant, לבמת המוזיקה ולהגדרות החיבור ל־Jellyfin.",
                "integrations", "integrations.review", new JSONObject().put("operations", new JSONArray()
                        .put("server-status").put("home-assistant").put("music").put("jellyfin-connection"))));
        list.add(example("sample.quietnight", "Quiet Night Routine", "שגרת לילה שקט",
                "Review a night wallpaper and clock routine for when the network is available and media is idle.",
                "בדקו שגרת טפט ושעון ליליים כשהרשת זמינה ואין מדיה מתנגנת.",
                "routine", "routine.create",
                new JSONObject().put("steps", new JSONArray()
                        .put(new JSONObject().put("action", "wallpaper").put("value", "obsidian"))
                        .put(new JSONObject().put("action", "ambient").put("value", "black")))
                        .put("conditions", new JSONObject().put("network", "available").put("playback", "idle"))));
        list.add(example("sample.afterglow","Afterglow","אור אחרון",
                "Frame original app icons and labels in indigo and copper with concentric rings.",
                "מסגרו את סמלי היישומים והשמות בטבעות בגוני אינדיגו ונחושת.",
                "artwork","artwork.apply",new JSONObject().put("format","both").put("motif","halo").put("mark","original")
                        .put("left","#142440").put("right","#8A4C47").put("ink","#FFF4E6")));
        return list;
    }

    private static JSONObject alias(String phrase, String phraseHe, String destination) throws JSONException {
        return new JSONObject().put("phrase", phrase).put("phraseHe", phraseHe).put("destination", destination);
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
        int minimum;
        switch (type) {
            case "artwork": minimum=51;break;
            case "search": case "integrations": minimum = 41; break;
            case "routine": minimum = payload.has("conditions") ? 41 : 39; break;
            case "theme": case "ambient": case "widgets": minimum = 31; break;
            default: minimum = 33;
        }
        return ExtensionRegistry.parse(new JSONObject().put("schema", 1).put("version", 1).put("minLauncherBuild", minimum)
                .put("id", id).put("name", name).put("nameHe", nameHe).put("description", description)
                .put("descriptionHe", descriptionHe).put("type", type).put("capability", capability)
                .put("payload", payload).toString());
    }
}
