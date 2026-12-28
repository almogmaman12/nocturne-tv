package com.almog.nocturnetv;

public final class GlassContrastFixtures {
    private static int checks;

    public static void main(String[] args) {
        int white = 0xfff1f6fc;
        int muted = 0xffa9b9cd;
        int ink = 0xff40505a;
        int night = 0xff192537;
        int porcelain = 0xffece6d8;
        int softGray = 0xffa4acab;
        int darkTone = 0x4e14171a;

        GlassContrast dark = new GlassContrast(false, white);
        GlassContrast darkMuted = new GlassContrast(false, muted);
        GlassContrast light = new GlassContrast(true, ink);

        check(dark.requiredAlpha(night) == 0, "dark wallpaper keeps its original depth");
        check(darkMuted.requiredAlpha(night) == 0, "dark wallpaper also supports the muted status");
        check(light.requiredAlpha(porcelain) == 0, "light wallpaper already supports dark type");
        check(dark.requiredAlpha(porcelain) > dark.requiredAlpha(softGray), "brighter backing gets more tint");
        check(darkMuted.requiredAlpha(softGray) > dark.requiredAlpha(softGray), "muted type needs more contrast");

        for (int background : new int[]{night, softGray, porcelain, 0xff31a8e0, 0xffee5419, 0xffffffff, 0xff000000}) {
            checkReadable(dark, white, background);
            checkReadable(darkMuted, muted, background);
            checkReadable(light, ink, background);
        }

        int standard = GlassContrast.material(porcelain, porcelain, darkTone, 233);
        int clear = GlassContrast.material(porcelain, porcelain, darkTone, 156);
        check(darkMuted.requiredAlpha(standard) > 0, "the base dark tint alone can wash out muted text");
        check(darkMuted.requiredAlpha(clear) > darkMuted.requiredAlpha(standard), "clear glass lets more wallpaper through");
        checkReadable(darkMuted, muted, standard);
        checkReadable(darkMuted, muted, clear);

        int[] samples = {night, softGray, standard, porcelain};
        int overlay = 0;
        for (int sample : samples) overlay = Math.max(overlay, darkMuted.requiredAlpha(sample));
        for (int sample : samples)
            check(ThemePalette.contrast(muted, GlassContrast.composite(darkMuted.tint, sample, overlay)) >= 4.5,
                    "a pale patch is protected without sampling from a single point");

        check(GlassContrast.material(0x004d4d4d, porcelain, darkTone, 233) == porcelain,
                "a transparent texture leaves the backdrop in place");
        check(GlassContrast.material(porcelain, night, 0xffff0000, 255) == 0xffff0000,
                "an opaque custom tint fully replaces an opaque texture");
        check(GlassContrast.composite(0xffffffff, 0xff000000, 128) == 0xff808080, "sRGB blend rounds to the nearest channel");

        GlassContrast warmTextOnLight = new GlassContrast(true, porcelain);
        GlassContrast darkTextOnDark = new GlassContrast(false, night);
        check(warmTextOnLight.tint == 0xff000000, "pale custom text requires a darker backing");
        check(darkTextOnDark.tint == 0xffffffff, "dark custom text requires a lighter backing");
        checkReadable(warmTextOnLight, porcelain, warmTextOnLight.unknownBackdrop());
        checkReadable(darkTextOnDark, night, darkTextOnDark.unknownBackdrop());

        System.out.println("Glass contrast checks passed (" + checks + " checks)");
    }

    private static void checkReadable(GlassContrast contrast, int foreground, int background) {
        int result = GlassContrast.composite(contrast.tint, background, contrast.requiredAlpha(background));
        check(ThemePalette.contrast(foreground, result) >= 4.5, "adjusted surface meets 4.5:1");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("Glass contrast check " + (checks + 1) + ": " + message);
        checks++;
    }
}
