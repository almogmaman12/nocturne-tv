package com.almog.nocturnetv;

import org.json.JSONException;
import org.json.JSONObject;

/** Built-in starting points. No synthetic content, account connections or permission changes. */
enum SpacePreset {
    PERSONAL("Personal", "אישי", "stillwater", "ice", "landscape", "favorites", "date", "folders"),
    CINEMA("Cinema", "קולנוע", "obsidian", "amber", "black", "recent", "favorites"),
    MUSIC("Music", "מוזיקה", "tideline", "violet", "playing", "playing", "recent"),
    GAMING("Gaming", "משחקים", "obsidian", "violet", "glass", "folders", "network", "storage"),
    MINIMAL("Minimal", "מינימלי", "porcelain", "ice", "analog", "date"),
    SMART("Smart Home", "בית חכם", "stillwater", "mint", "weather", "network", "favorites", "weather"),
    WORK("Productivity", "פרודוקטיביות", "tideline", "mint", "calendar", "calendar", "clock", "date"),
    NIGHT("Night", "לילה", "obsidian", "amber", "black", "analog", "date");

    final String english, hebrew, wallpaper, theme, ambient;
    final String[] widgets;

    SpacePreset(String en, String he, String wall, String accent, String style, String... widgets) {
        english = en;
        hebrew = he;
        wallpaper = wall;
        theme = accent;
        ambient = style;
        this.widgets = widgets;
    }

    void apply(JSONObject settings) throws JSONException {
        settings.put("wallpaper", wallpaper).put("theme", theme).put("lucentAmbientStyle", ambient)
                .put("lucentAppearance", "auto").put("lucentNightWallpaper", false).put("lucentRotation", "off");
        for (String period : new String[]{"Morning","Day","Dusk","Evening"})
            settings.remove("lucent" + period + "Layout");
    }

    HomeLayouts.Layout layout() {
        HomeLayouts.Layout result = new HomeLayouts.Layout();
        result.dockScale = this == MINIMAL || this == NIGHT ? 65 : 90;
        result.dockStyle = this == GAMING ? "square" : "compact";
        int x = widgets.length == 1 ? 6 : widgets.length == 2 ? 2 : 0;
        for (String key : widgets) {
            int width = x == 0 || widgets.length < 3 ? 8 : 6;
            result.modules.add(key);
            result.cells.put(key, new HomeGrid.Cell(x, 1, width, 4));
            x += width;
        }
        return result;
    }
}
