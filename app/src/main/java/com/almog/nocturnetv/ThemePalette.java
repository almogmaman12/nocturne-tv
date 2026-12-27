package com.almog.nocturnetv;

import java.util.Locale;

/** Opaque sRGB colors for saved theme settings and artwork accents. */
final class ThemePalette {
    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;
    private static final int HUE_BINS = 24;
    private static final double[] LINEAR = new double[256];

    static {
        for (int i = 0; i < LINEAR.length; i++) {
            double c = i / 255.0;
            LINEAR[i] = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
    }

    private ThemePalette() {}

    static boolean validHex(String value) {
        if (value == null || value.length() != 7 || value.charAt(0) != '#') return false;
        for (int i = 1; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(c >= '0' && c <= '9' || c >= 'A' && c <= 'F' || c >= 'a' && c <= 'f')) return false;
        }
        return true;
    }

    static int parse(String value) {
        if (!validHex(value)) throw new IllegalArgumentException("Expected #RRGGBB");
        return BLACK | Integer.parseInt(value.substring(1), 16);
    }

    static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xffffff);
    }

    /** Contrast helpers use the supplied RGB channels as opaque colors. */
    static double luminance(int color) {
        return 0.2126 * LINEAR[red(color)] + 0.7152 * LINEAR[green(color)] + 0.0722 * LINEAR[blue(color)];
    }

    static double contrast(int foreground, int background) {
        return ratio(luminance(foreground), luminance(background));
    }

    /**
     * Preserve the requested color when possible. Otherwise choose the smallest blend fraction
     * toward either endpoint. If the requested ratio is unreachable, use the stronger endpoint.
     */
    static int readable(int foreground, int background, double minRatio) {
        if (!Double.isFinite(minRatio) || minRatio < 1 || minRatio > 21)
            throw new IllegalArgumentException("Contrast ratio must be between 1 and 21");
        int opaque = BLACK | foreground;
        double backdrop = luminance(background);
        if (ratio(luminance(opaque), backdrop) >= minRatio) return opaque;
        double whiteRatio = ratio(1, backdrop);
        double blackRatio = ratio(0, backdrop);
        double toWhite = whiteRatio >= minRatio ? findBlend(opaque, WHITE, backdrop, minRatio) : 2;
        double toBlack = blackRatio >= minRatio ? findBlend(opaque, BLACK, backdrop, minRatio) : 2;
        if (toWhite == 2 && toBlack == 2) return blackRatio >= whiteRatio ? BLACK : WHITE;
        return toWhite < toBlack ? blend(opaque, WHITE, toWhite) : blend(opaque, BLACK, toBlack);
    }

    /**
     * Find the strongest coherent cluster of chromatic pixels. Nearby hues vote in the same
     * circle of bins so similar colors across a bin edge contribute to a single accent.
     */
    static int derive(int[] argb, int fallback) {
        if (argb == null || argb.length == 0) return BLACK | fallback;
        double[][] bins = new double[HUE_BINS][4];
        for (int color : argb) {
            int alpha = color >>> 24;
            if (alpha < 192) continue;

            int r = red(color), g = green(color), b = blue(color);
            int max = Math.max(r, Math.max(g, b));
            int min = Math.min(r, Math.min(g, b));
            double chroma = max - min;
            if (max < 24 || chroma < 16 || chroma / max < 0.16) continue;

            double hue;
            if (max == r) hue = (g - b) / chroma;
            else if (max == g) hue = 2 + (b - r) / chroma;
            else hue = 4 + (r - g) / chroma;
            double position = (hue + 6) * HUE_BINS / 6;
            int center = (int) Math.floor(position);
            double brightness = max / 255.0;
            double strength = (alpha / 255.0) * (chroma / 255.0) * (chroma / max)
                    * (0.65 + 0.35 * brightness);

            for (int adjacent = center - 1; adjacent <= center + 2; adjacent++) {
                double weight = strength * Math.max(0, 1 - Math.abs(adjacent - position) / 1.75);
                double[] bin = bins[adjacent % HUE_BINS];
                bin[0] += weight;
                bin[1] += weight * r;
                bin[2] += weight * g;
                bin[3] += weight * b;
            }
        }

        double[] best = bins[0];
        for (int i = 1; i < bins.length; i++) if (bins[i][0] > best[0]) best = bins[i];
        if (best[0] == 0) return BLACK | fallback;
        return rgb(Math.round(best[1] / best[0]), Math.round(best[2] / best[0]), Math.round(best[3] / best[0]));
    }

    private static double findBlend(int from, int to, double backdrop, double minRatio) {
        double lower = 0;
        double upper = 1;
        for (int i = 0; i < 24; i++) {
            double fraction = (lower + upper) / 2;
            if (ratio(luminance(blend(from, to, fraction)), backdrop) >= minRatio) upper = fraction;
            else lower = fraction;
        }
        return upper;
    }

    private static double ratio(double a, double b) {
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static int blend(int from, int to, double fraction) {
        return rgb(interpolate(red(from), red(to), fraction), interpolate(green(from), green(to), fraction),
                interpolate(blue(from), blue(to), fraction));
    }

    private static long interpolate(int from, int to, double fraction) {
        return Math.round(from + fraction * (to - from));
    }

    private static int rgb(long r, long g, long b) {
        return BLACK | (int) (r << 16 | g << 8 | b);
    }

    private static int red(int color) { return (color >>> 16) & 255; }
    private static int green(int color) { return (color >>> 8) & 255; }
    private static int blue(int color) { return color & 255; }
}
