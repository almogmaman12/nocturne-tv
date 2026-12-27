package com.almog.nocturnetv;

import android.content.Context;
import java.nio.file.Files;

public final class WallpaperCycleFixtures {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Wallpaper cycle " + (checks+1));
        checks++;
    }
    private static String add(PhotoLibrary library,String album) throws Exception {
        String id=library.newPhotoId();
        Files.write(library.file(id).toPath(),new byte[]{-1,-40,-1,-32});
        check(library.addPhoto(id,"Test",album));
        return id;
    }
    public static void main(String[] args) throws Exception {
        check(WallpaperCycle.minutes("00:00",-1)==0);
        check(WallpaperCycle.minutes("23:59",-1)==1439);
        for (String invalid:new String[]{"24:00","-1:00","1:21","xx","9:60","03:60","09:00 ",null})
            check(WallpaperCycle.minutes(invalid,71)==71);
        check(!WallpaperCycle.active(0,0,0) && !WallpaperCycle.active(-1,1200,100));
        check(!WallpaperCycle.active(419,420,1320) && WallpaperCycle.active(420,420,1320));
        check(WallpaperCycle.active(1319,420,1320) && !WallpaperCycle.active(1320,420,1320));
        check(WallpaperCycle.active(0,1320,420) && WallpaperCycle.active(1320,1320,420));
        check(!WallpaperCycle.active(420,1320,420) && !WallpaperCycle.active(1319,1320,420));
        check(!WallpaperCycle.active(0,1440,0) && !WallpaperCycle.active(0,0,1440));
        check(WallpaperCycle.photo("photo-../../a")==null && WallpaperCycle.photo(null)==null);
        Context c=new Context();
        PhotoLibrary library=new PhotoLibrary(c);
        Profile profile=new Profile(c);
        String album=library.createAlbum("Sunrise");
        String first=add(library,album),second=add(library,album),third=add(library,"");
        check(first.equals(WallpaperCycle.photo("photo-"+first)));
        profile.set("wallpaper","gallery");
        check("aurora".equals(WallpaperCycle.resolve(profile,library,1,0)));
        profile.set("wallSelected",first);
        check(("photo-"+first).equals(WallpaperCycle.resolve(profile,library,1,0)));
        profile.set("wallCollection",album);
        profile.set("lucentRotation","library15");
        check(("photo-"+first).equals(WallpaperCycle.resolve(profile,library,1,14)));
        check(("photo-"+second).equals(WallpaperCycle.resolve(profile,library,1,15)));
        profile.set("lucentRotation","library60");
        check(("photo-"+first).equals(WallpaperCycle.resolve(profile,library,1,59)));
        check(("photo-"+second).equals(WallpaperCycle.resolve(profile,library,1,60)));
        profile.set("lucentRotation","libraryDay");
        check(("photo-"+second).equals(WallpaperCycle.resolve(profile,library,-1,1439)));
        check(("photo-"+first).equals(WallpaperCycle.resolve(profile,library,0,0)));
        check(library.archivePhoto(first,true));
        check(("photo-"+second).equals(WallpaperCycle.resolve(profile,library,0,0)));
        check(library.archiveAlbum(album,true));
        check("aurora".equals(WallpaperCycle.resolve(profile,library,1,0)));
        profile.set("wallCollection","all");
        check(("photo-"+third).equals(WallpaperCycle.resolve(profile,library,1,0)));
        profile.set("wallCollection","*");
        check("aurora".equals(WallpaperCycle.resolve(profile,library,1,0)));
        check(library.favoritePhoto(third,true) && library.favoriteWallpaper("tideline",true));
        check(("photo-"+third).equals(WallpaperCycle.resolve(profile,library,1,0)));
        check("tideline".equals(WallpaperCycle.resolve(profile,library,2,0)));
        profile.set("wallCollection","presets");
        check("solid".equals(WallpaperCycle.resolve(profile,library,5,0)));
        profile.set("lucentRotation","off");
        check("aurora".equals(WallpaperCycle.resolve(profile,library,1,0)));
        check(library.archiveAlbum(album,false) && library.archivePhoto(first,false));
        check(("photo-"+first).equals(WallpaperCycle.resolve(profile,library,1,0)));
        System.out.println("Wallpaper cycle passed ("+checks+" checks)");
    }
}
