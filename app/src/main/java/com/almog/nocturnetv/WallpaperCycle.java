package com.almog.nocturnetv;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Calendar day rotation follows local dates. Shorter intervals respect the wall clock. */
final class WallpaperCycle {
    private static final List<String> BUILTINS=Arrays.asList("aurora","dusk","porcelain","obsidian","tideline","solid");
    private WallpaperCycle() {}

    static boolean active(int minute,int from,int until) {
        if (minute<0 || minute>=1440 || from<0 || from>=1440 || until<0 || until>=1440 || from==until) return false;
        return from<until ? minute>=from && minute<until : minute>=from || minute<until;
    }

    static int minutes(String text,int fallback) {
        if (text==null || !text.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) return fallback;
        return Integer.parseInt(text.substring(0,2))*60+Integer.parseInt(text.substring(3));
    }

    static String photo(String key) {
        return key!=null && key.matches("photo-[0-9a-f]{32}") ? key.substring(6) : null;
    }

    static String resolve(Profile profile,PhotoLibrary library,long day,int minute) {
        String value=profile.get("wallpaper","aurora");
        String mode=profile.get("lucentRotation","off");
        if (mode.matches("library15|library60|libraryDay")) {
            String album=profile.get("wallCollection","all");
            long index="library15".equals(mode)?day*96+minute/15:"library60".equals(mode)?day*24+minute/60:day;
            List<String> pieces=new ArrayList<>();
            if ("presets".equals(album)) pieces.addAll(BUILTINS);
            else {
                if ("*".equals(album)) pieces.addAll(library.wallpaperFavorites());
                for (PhotoLibrary.Photo photo:library.photos("all".equals(album)?null:album)) pieces.add("photo-"+photo.id);
            }
            return pieces.isEmpty()?"aurora":pieces.get((int)Math.floorMod(index,(long)pieces.size()));
        }
        if (!"gallery".equals(value)) return value;
        String selected=profile.get("wallSelected","");
        for (PhotoLibrary.Photo photo:library.photos(null)) if (photo.id.equals(selected)) return "photo-"+selected;
        return "aurora";
    }
}
