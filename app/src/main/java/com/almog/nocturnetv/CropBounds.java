package com.almog.nocturnetv;

/** Crop geometry in pixels of the same decoded bitmap used for preview and export. */
final class CropBounds {
    enum Aspect {
        TV(16, 9), SQUARE(1, 1), PORTRAIT(9, 16);

        final int width;
        final int height;

        Aspect(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }

    static final class Box {
        final int left;
        final int top;
        final int width;
        final int height;

        Box(int left, int top, int width, int height) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
        }
    }

    private final int imageWidth;
    private final int imageHeight;
    private Aspect aspect;
    private int units;
    private double centerX;
    private double centerY;
    private Box box;

    CropBounds(int imageWidth, int imageHeight) {
        if (imageWidth < 1 || imageHeight < 1) throw new IllegalArgumentException("Empty image");
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        centerX = imageWidth / 2.0;
        centerY = imageHeight / 2.0;
        select(supports(Aspect.TV) ? Aspect.TV : Aspect.SQUARE);
    }

    Aspect aspect() { return aspect; }

    Box box() { return box; }

    boolean supports(Aspect candidate) { return maxUnits(candidate) > 0; }

    void select(Aspect candidate) {
        if (candidate == aspect || !supports(candidate)) return;
        aspect = candidate;
        units = maxUnits(candidate);
        recenter(centerX, centerY);
    }

    void move(int horizontal, int vertical) {
        int dx = Integer.signum(horizontal) * Math.max(1, box.width / 16);
        int dy = Integer.signum(vertical) * Math.max(1, box.height / 16);
        recenter(centerX + dx, centerY + dy);
    }

    void zoom(boolean in) {
        int max = maxUnits(aspect);
        int min = (max - 1) / 4 + 1;
        int step = Math.max(1, max / 12);
        int next = in ? Math.max(min, units - step) : units + Math.min(step, max - units);
        if (units == next) return;
        units = next;
        recenter(centerX, centerY);
    }

    private int maxUnits(Aspect candidate) {
        return Math.min(imageWidth / candidate.width, imageHeight / candidate.height);
    }

    private void recenter(double x, double y) {
        int width = units * aspect.width;
        int height = units * aspect.height;
        double halfWidth = width / 2.0;
        double halfHeight = height / 2.0;
        // Keep the fractional center so changing between odd and even sizes does not move the crop.
        centerX = Math.max(halfWidth, Math.min(x, imageWidth - halfWidth));
        centerY = Math.max(halfHeight, Math.min(y, imageHeight - halfHeight));
        box = new Box((int) Math.round(centerX - halfWidth), (int) Math.round(centerY - halfHeight), width, height);
    }
}
