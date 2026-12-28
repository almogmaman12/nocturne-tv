package com.almog.nocturnetv;

/** Contrast of a Lucent surface after its material and corrective tint are composited. */
final class GlassContrast {
    private static final double MIN_RATIO = 4.5;
    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;

    final int tint;
    private final double limit;

    GlassContrast(boolean light, int foreground) {
        double luminance = ThemePalette.luminance(foreground);
        double lighterLimit = MIN_RATIO * (luminance + .05) - .05;
        double darkerLimit = (luminance + .05) / MIN_RATIO - .05;
        // A custom foreground can require the other polarity to reach the target at all.
        boolean lighten = lighterLimit <= 1 && (light || darkerLimit < 0);
        tint = lighten ? WHITE : BLACK;
        limit = lighten ? lighterLimit : darkerLimit;
    }

    int unknownBackdrop() {
        return tint == WHITE ? BLACK : WHITE;
    }

    int requiredAlpha(int background) {
        if (meetsLimit(background)) return 0;
        int low = 0;
        int high = 255;
        while (high - low > 1) {
            int mid = (low + high) / 2;
            if (meetsLimit(composite(tint, background, mid))) high = mid;
            else low = mid;
        }
        // Leave a step for rounding when the result is drawn through a translucent bitmap.
        return Math.min(255, high + 1);
    }

    private boolean meetsLimit(int color) {
        double luminance = ThemePalette.luminance(color);
        return tint == WHITE ? luminance >= limit : luminance <= limit;
    }

    static int material(int pixel, int backdrop, int tone, int materialAlpha) {
        int toned = composite(tone, pixel, tone >>> 24);
        int alpha = ((pixel >>> 24) * materialAlpha + 127) / 255;
        return composite(toned, backdrop, alpha);
    }

    static int composite(int foreground, int background, int alpha) {
        return BLACK | channel(foreground, background, alpha, 16) << 16
                | channel(foreground, background, alpha, 8) << 8
                | channel(foreground, background, alpha, 0);
    }

    private static int channel(int foreground, int background, int alpha, int shift) {
        int front = (foreground >>> shift) & 255;
        int back = (background >>> shift) & 255;
        return (front * alpha + back * (255 - alpha) + 127) / 255;
    }
}
