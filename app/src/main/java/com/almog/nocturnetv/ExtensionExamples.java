package com.almog.nocturnetv;

import java.util.ArrayList;
import java.util.List;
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
        return list;
    }

    private static ExtensionRegistry.Package example(String id, String name, String nameHe, String description,
            String descriptionHe, String type, String capability, JSONObject payload) throws JSONException {
        return ExtensionRegistry.parse(new JSONObject().put("schema", 1).put("version", 1).put("minLauncherBuild", 31)
                .put("id", id).put("name", name).put("nameHe", nameHe).put("description", description)
                .put("descriptionHe", descriptionHe).put("type", type).put("capability", capability)
                .put("payload", payload).toString());
    }
}
