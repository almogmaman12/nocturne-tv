package com.almog.nocturnetv;

import java.util.*;

/** One ordered, bilingual catalog for the editor, command palette and Companion. */
final class WidgetCatalog {
    static final class Section {
        final String en, he;
        final List<String> keys;
        Section(String en,String he,String keys) {
            this.en=en; this.he=he;
            this.keys=Collections.unmodifiableList(Arrays.asList(keys.split(" ")));
        }
        String label(boolean rtl) { return rtl ? he : en; }
    }

    static final List<Section> SECTIONS = Collections.unmodifiableList(Arrays.asList(
            new Section("Time and events", "זמן ואירועים", "clock analog date calendar countdown text"),
            new Section("Actions", "פעולות", "spaces routines controls sensor server music"),
            new Section("Entertainment", "בידור", "playing resume latest photos"),
            new Section("Weather", "מזג אוויר", "weather temperature hourly forecast"),
            new Section("Apps", "אפליקציות", "shortcut recent frequent favorites folders"),
            new Section("System", "מערכת", "network ip cpu system storage")));
    private static final Map<String,String[]> LABELS = new LinkedHashMap<>();
    static {
        LABELS.put("network",new String[]{"Network","רשת"});
        LABELS.put("system",new String[]{"Device information","מידע על המכשיר"});
        LABELS.put("storage",new String[]{"Storage","אחסון"});
        LABELS.put("recent",new String[]{"Recent apps","אפליקציות אחרונות"});
        LABELS.put("calendar",new String[]{"Google Calendar","יומן Google"});
        LABELS.put("playing",new String[]{"Now Playing","מתנגן עכשיו"});
        LABELS.put("date",new String[]{"Date","תאריך"});
        LABELS.put("countdown",new String[]{"Countdown","ספירה לאחור"});
        LABELS.put("favorites",new String[]{"Favorites","מועדפים"});
        LABELS.put("text",new String[]{"Custom text","טקסט מותאם"});
        LABELS.put("analog",new String[]{"Analog clock","שעון מחוגים"});
        LABELS.put("clock",new String[]{"Clock and date","שעון ותאריך"});
        LABELS.put("weather",new String[]{"Weather","מזג אוויר"});
        LABELS.put("temperature",new String[]{"Temperature","טמפרטורה"});
        LABELS.put("hourly",new String[]{"Hourly forecast","תחזית שעתית"});
        LABELS.put("forecast",new String[]{"Next days","הימים הקרובים"});
        LABELS.put("frequent",new String[]{"Frequent apps","בשימוש תכוף"});
        LABELS.put("shortcut",new String[]{"App shortcut","קיצור לאפליקציה"});
        LABELS.put("resume",new String[]{"Continue watching","המשך צפייה"});
        LABELS.put("latest",new String[]{"Latest movies","סרטים חדשים"});
        LABELS.put("folders",new String[]{"App folders","תיקיות אפליקציות"});
        LABELS.put("ip",new String[]{"IP address","כתובת IP"});
        LABELS.put("cpu",new String[]{"CPU information","מידע על המעבד"});
        LABELS.put("server",new String[]{"Server status","מצב שרת"});
        LABELS.put("photos",new String[]{"Photo slideshow","מצגת תמונות"});
        LABELS.put("sensor",new String[]{"Home Assistant","בית חכם"});
        LABELS.put("spaces",new String[]{"Switch Space","מעבר בין מרחבים"});
        LABELS.put("routines",new String[]{"Routine shortcuts","קיצורי שגרות"});
        LABELS.put("controls",new String[]{"Quick settings","הגדרות מהירות"});
        LABELS.put("music",new String[]{"Music controls","פקדי מוזיקה"});
    }

    static String label(String key,boolean rtl) {
        String[] pair = LABELS.get(key);
        return pair == null ? key : pair[rtl ? 1 : 0];
    }

    static List<String> filter(Section section, String query, Map<String,String> titles) {
        String[] words = CommandSearch.fold(query).split(" ");
        List<String> found = new ArrayList<>();
        for (String key : section.keys) {
            String index = key+" "+label(key,false)+" "+label(key,true)+" "+section.en+" "+section.he
                    +" "+titles.getOrDefault(key,"");
            if (CommandSearch.matches(CommandSearch.fold(index),words)) found.add(key);
        }
        return found;
    }
}
