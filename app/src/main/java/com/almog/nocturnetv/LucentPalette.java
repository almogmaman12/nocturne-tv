package com.almog.nocturnetv;

import android.graphics.Bitmap;

/** Samples one small regular grid per render. No bitmap or media reference survives the sample. */
final class LucentPalette {
    final int accent, surface, focus, primary, secondary;
    final boolean tint, text, customFocus;
    final float stroke;

    LucentPalette(Profile p,int base,boolean light,Bitmap source) {
        int normal=light?0xffe9e7df:0xff182433;
        boolean contrast=TypographyStudio.highContrast(p);
        tint=!contrast && ThemePalette.validHex(p.get("surfaceHex",""));
        int chosen=tint?ThemeColors.color(p,"surfaceHex",normal):normal;
        // Keep glass compatible with the light/dark icons used throughout the launcher.
        surface=tint?ThemePalette.readable(chosen,light?0xff101c28:0xfff7fbff,4.5):normal;
        String mode=p.get("accentMode","base");
        accent=contrast ? TypographyStudio.contrastColor(light)
                : ThemeColors.accent(p,base,"wall".equals(mode) || "album".equals(mode)?sample(source):null,surface);
        focus=contrast?accent:ThemeColors.focus(p,accent,surface);
        stroke=contrast ? Math.max(2.5f,ThemeColors.stroke(p)):ThemeColors.stroke(p);
        customFocus=contrast || tint || !"base".equals(mode) || ThemePalette.validHex(p.get("focusHex",""))
                || !"normal".equals(p.get("focusWidth","normal"));
        text=tint || ThemePalette.validHex(p.get("textHex",""));
        primary=ThemePalette.readable(ThemeColors.color(p,"textHex",light?0xff152630:0xfff6f9ff),surface,4.5);
        secondary=ThemePalette.readable(light?0xff40505a:0xffb2c2d8,surface,4.5);
    }

    static int[] sample(Bitmap image) {
        if (image==null || image.isRecycled() || image.getConfig()==Bitmap.Config.HARDWARE) return null;
        try {
            int[] pixels=new int[24*16];
            for (int y=0;y<16;y++) for (int x=0;x<24;x++)
                pixels[y*24+x]=image.getPixel((x*2+1)*image.getWidth()/48,(y*2+1)*image.getHeight()/32);
            return pixels;
        } catch (IllegalStateException | IllegalArgumentException unavailable) { return null; }
    }
}
