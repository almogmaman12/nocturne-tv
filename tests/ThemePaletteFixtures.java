package com.almog.nocturnetv;

import java.util.Random;

public final class ThemePaletteFixtures {
    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;
    private static final int FALLBACK = 0xffbbddfa;
    private static int checks;

    public static void main(String[] args) {
        testHex();
        testContrast();
        testDerivation();
        System.out.println("Theme palette checks passed (" + checks + " checks)");
    }

    private static void testHex() {
        expect(ThemePalette.parse("#01a2F3") == 0xff01a2f3, "opaque RGB");
        expect("#01A2F3".equals(ThemePalette.hex(0x4001a2f3)), "canonical hex excludes alpha");
        expect("#000000".equals(ThemePalette.hex(0x10_00_00_00)), "zero padding");
        expect(ThemePalette.validHex("#ffffff"), "lowercase accepted");
        expect(ThemePalette.parse(ThemePalette.hex(0xffffffff)) == WHITE, "white round trip");
        for (String invalid : new String[]{null, "", "ff8000", "#111", "#01122334", "#00000G",
                "#１２３４５６", "# 12345", " #112233", "#112233 ", "#112233\n"}) {
            expect(!ThemePalette.validHex(invalid), "reject malformed hex");
            expectIllegal(() -> ThemePalette.parse(invalid));
        }
    }

    private static void testContrast() {
        close(ThemePalette.luminance(BLACK), 0, 1e-12);
        close(ThemePalette.luminance(WHITE), 1, 1e-12);
        close(ThemePalette.luminance(0xffff0000), 0.2126, 1e-12);
        close(ThemePalette.luminance(0xff00ff00), 0.7152, 1e-12);
        close(ThemePalette.luminance(0xff0000ff), 0.0722, 1e-12);
        close(ThemePalette.luminance(0xff777777), 0.1844749945, 1e-9);
        close(ThemePalette.contrast(WHITE, BLACK), 21, 1e-12);
        close(ThemePalette.contrast(BLACK, WHITE), 21, 1e-12);
        close(ThemePalette.contrast(0xff777777, 0xff777777), 1, 1e-12);

        expect(ThemePalette.readable(0x00eeeeee, BLACK, 4.5) == 0xffeeeeee, "preserve sufficient RGB");
        expect(ThemePalette.readable(0xff666666, BLACK, 4.5) == 0xff757575, "lighten minimally");
        expect(ThemePalette.readable(0xffaaaaaa, WHITE, 4.5) == 0xff767676, "darken minimally");
        expect(ThemePalette.readable(0xffaaaaaa, WHITE, 3) == 0xff949494, "select a lower threshold");
        expect(ThemePalette.readable(0xff222222, WHITE, 21) == BLACK, "exact maximum with white backdrop");
        expect(ThemePalette.readable(0xff222222, BLACK, 21) == WHITE, "exact maximum with black backdrop");
        expect(ThemePalette.readable(0xff666666, 0xff222222, 21) == WHITE, "unreachable ratio with dark backdrop");
        expect(ThemePalette.readable(0xff666666, 0xffcccccc, 21) == BLACK, "unreachable ratio with light backdrop");

        for (double invalid : new double[]{0, 0.99, 21.01, Double.NaN, Double.NEGATIVE_INFINITY}) {
            expectIllegal(() -> ThemePalette.readable(WHITE, BLACK, invalid));
        }

        Random random = new Random(49);
        for (int i = 0; i < 128; i++) {
            int foreground = BLACK | random.nextInt();
            int background = BLACK | random.nextInt();
            double minimum = 1 + 20 * random.nextDouble();
            int result = ThemePalette.readable(foreground, background, minimum);
            double original = ThemePalette.contrast(foreground, background);
            double achievable = Math.max(ThemePalette.contrast(BLACK, background),
                    ThemePalette.contrast(WHITE, background));
            double actual = ThemePalette.contrast(result, background);
            expect(actual + 1e-12 >= Math.min(minimum, achievable), "guarantee the achievable ratio");
            if (original >= minimum) expect(result == foreground, "do not alter a readable color");
        }
    }

    private static void testDerivation() {
        expect(ThemePalette.derive(null, FALLBACK) == FALLBACK, "missing bitmap");
        expect(ThemePalette.derive(new int[0], FALLBACK) == FALLBACK, "empty sample");
        expect(ThemePalette.derive(new int[]{0x00fcc041, 0x70ff3300, 0x00ff00ff}, 0xbbddfa) == FALLBACK,
                "transparent pixels cannot tint the palette");
        expect(ThemePalette.derive(new int[]{BLACK, WHITE, 0xff121212, 0xff888888, 0xfffdfcfa}, FALLBACK) == FALLBACK,
                "neutral pixels cannot tint the palette");

        int aqua = 0xff36c7bd;
        expect(ThemePalette.derive(new int[]{BLACK, aqua, WHITE}, FALLBACK) == aqua, "single chromatic color");
        int blue = 0xff0f406e;
        expect(ThemePalette.derive(new int[]{blue, blue, BLACK}, FALLBACK) == blue, "retain coherent dark hue");
        int gold = 0xffffc83b;
        expect(ThemePalette.derive(new int[]{WHITE, 0xfffafafa, gold}, FALLBACK) == gold, "retain bright hue");
        int cold = ThemePalette.derive(new int[]{0xff258dce, 0xff3b92da, 0xff288fdf, 0xff278fd2,
                0xfff542cf, 0xfffdfbf9}, FALLBACK);
        expect(((cold >>> 16) & 255) < 60 && (cold & 255) > 200, "dominant hue over stray saturated sample");
        int red = ThemePalette.derive(new int[]{0xffc41f29, 0xffc72119, 0xffbe1523, 0xffc61b17, 0xff009ac2},
                FALLBACK);
        expect(((red >>> 16) & 255) >= 190 && (red & 255) < 42, "coherent cluster across red hue boundary");
        int visible = ThemePalette.readable(cold, 0xff202838, 4.5);
        expect(ThemePalette.contrast(visible, 0xff202838) >= 4.5, "derived accent can be adapted for text");
    }

    private static void close(double actual, double expected, double tolerance) {
        expect(Math.abs(actual - expected) <= tolerance, "expected " + expected + ", got " + actual);
    }

    private static void expectIllegal(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError("Expected invalid input");
    }

    private static void expect(boolean actual, String label) {
        if (!actual) throw new AssertionError(label);
        checks++;
    }
}
