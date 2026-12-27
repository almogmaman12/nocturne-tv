package com.almog.nocturnetv;

public final class CropBoundsFixtures {
    private static int checks;

    public static void main(String[] args) {
        CropBounds tv = new CropBounds(1920, 1080);
        expect(tv, 0, 0, 1920, 1080);
        tv.select(CropBounds.Aspect.SQUARE);
        expect(tv, 420, 0, 1080, 1080);
        tv.select(CropBounds.Aspect.PORTRAIT);
        expect(tv, 659, 4, 603, 1072);

        CropBounds square = new CropBounds(320, 240);
        square.select(CropBounds.Aspect.SQUARE);
        square.zoom(true);
        expect(square, 50, 10, 220, 220);
        square.move(-1, 1);
        expect(square, 37, 20, 220, 220);
        square.select(CropBounds.Aspect.SQUARE);
        expect(square, 37, 20, 220, 220);
        for (int i = 0; i < 120; i++) square.move(-1, 1);
        expect(square, 0, 20, 220, 220);
        for (int i = 0; i < 120; i++) square.zoom(true);
        expect(square, 80, 100, 60, 60);
        for (int i = 0; i < 120; i++) square.move(1, -1);
        expect(square, 260, 0, 60, 60);
        for (int i = 0; i < 120; i++) square.zoom(false);
        expect(square, 80, 0, 240, 240);

        CropBounds odd = new CropBounds(333, 257);
        odd.select(CropBounds.Aspect.SQUARE);
        for (int i = 0; i < 24; i++) {
            odd.zoom(true);
            odd.zoom(false);
        }
        expect(odd, 38, 0, 257, 257);

        CropBounds tiny = new CropBounds(1, 3);
        check(tiny.aspect() == CropBounds.Aspect.SQUARE);
        check(!tiny.supports(CropBounds.Aspect.TV));
        check(!tiny.supports(CropBounds.Aspect.PORTRAIT));
        tiny.select(CropBounds.Aspect.TV);
        tiny.zoom(true);
        expect(tiny, 0, 1, 1, 1);
        tiny.move(0, 1);
        expect(tiny, 0, 2, 1, 1);
        tiny.move(0, 1);
        expect(tiny, 0, 2, 1, 1);

        try {
            new CropBounds(0, 10);
            throw new AssertionError("Expected zero-sized bitmap to be rejected");
        } catch (IllegalArgumentException expected) {
            checks++;
        }

        int[][] sizes = {{1920, 1080}, {1080, 1920}, {1111, 833}, {17, 9}, {16, 16}, {1000, 11}, {3, 1920}};
        for (int[] size : sizes) {
            for (CropBounds.Aspect aspect : CropBounds.Aspect.values()) {
                CropBounds crop = new CropBounds(size[0], size[1]);
                if (!crop.supports(aspect)) continue;
                crop.select(aspect);
                for (int i = 0; i < 128; i++) {
                    crop.zoom(i % 23 < 14);
                    crop.move(i % 17 < 8 ? -1 : 1, i % 19 < 9 ? -1 : 1);
                    CropBounds.Box box = crop.box();
                    check(box.left >= 0 && box.top >= 0 && box.width > 0 && box.height > 0);
                    check(box.left + box.width <= size[0] && box.top + box.height <= size[1]);
                    check(box.width * aspect.height == box.height * aspect.width);
                }
            }
        }
        System.out.println("Crop bounds fixtures passed (" + checks + " checks).");
    }

    private static void expect(CropBounds crop, int left, int top, int width, int height) {
        CropBounds.Box box = crop.box();
        check(box.left == left && box.top == top && box.width == width && box.height == height);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Crop bounds check " + (checks + 1) + " failed");
        checks++;
    }
}
