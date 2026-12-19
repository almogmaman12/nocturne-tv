package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** Subtle, opt-in lighting rendered over Lucent's static wallpaper. */
final class LucentLiveWallpaper extends View {
    private static final long FRAME_MS = 83;
    private static final long LOOP_MS = 64_000;
    private static final double TAU = Math.PI * 2;

    private final Paint primary;
    private final Paint secondary;
    private final String preset;
    private final Runnable frame = this::tick;
    private boolean aggregatedVisible;
    private long previousTick;
    private long elapsed;

    static boolean isSupported(String preset) {
        return "drift".equals(preset) || "dawn".equals(preset) || "moonlight".equals(preset);
    }

    LucentLiveWallpaper(Context context, String preset) {
        super(context);
        if (!isSupported(preset)) throw new IllegalArgumentException("Unknown wallpaper effect");
        this.preset = preset;
        if ("dawn".equals(preset)) {
            primary = light(0xfffdac68);
            secondary = light(0xffd98196);
        } else if ("moonlight".equals(preset)) {
            primary = light(0xff9cbcef);
            secondary = light(0xffa099e8);
        } else {
            primary = light(0xff66dccf);
            secondary = light(0xff579ac6);
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);
        setClickable(false);
    }

    private static Paint light(int color) {
        Paint paint = new Paint();
        int rgb = color & 0x00ffffff;
        paint.setShader(new RadialGradient(0, 0, 1,
                new int[]{color, 0x5a000000 | rgb, rgb},
                new float[]{0f, 0.46f, 1f}, Shader.TileMode.CLAMP));
        return paint;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;
        double angle = elapsed * TAU / LOOP_MS;
        float wave = (float) Math.sin(angle);
        float opposing = (float) Math.cos(angle);
        if ("dawn".equals(preset)) {
            glow(canvas, primary, width * .17f, height * (.70f - .17f * wave),
                    width * .83f, height * .59f, 54 + (int) (10 * wave));
            glow(canvas, secondary, width * .79f, height * (.78f + .06f * opposing),
                    width * .57f, height * .58f, 27);
        } else if ("moonlight".equals(preset)) {
            glow(canvas, primary, width * (.66f + .21f * wave), height * .16f,
                    width * .40f, height * .60f, 47 + (int) (8 * opposing));
            glow(canvas, secondary, width * (.44f - .20f * wave), height * .73f,
                    width * .55f, height * .49f, 23);
        } else {
            glow(canvas, primary, width * (.31f + .22f * wave), height * (.32f + .12f * opposing),
                    width * .55f, height * .64f, 43);
            glow(canvas, secondary, width * (.73f - .20f * wave), height * (.65f - .12f * opposing),
                    width * .51f, height * .62f, 32);
        }
    }

    private static void glow(Canvas canvas, Paint paint, float x, float y,
                             float radiusX, float radiusY, int alpha) {
        int saved = canvas.save();
        canvas.translate(x, y);
        canvas.scale(radiusX, radiusY);
        paint.setAlpha(alpha);
        canvas.drawRect(-1f, -1f, 1f, 1f, paint);
        canvas.restoreToCount(saved);
    }

    private boolean canAnimate() {
        return isAttachedToWindow() && aggregatedVisible && isShown()
                && getWindowVisibility() == VISIBLE && hasWindowFocus();
    }

    private void tick() {
        if (!canAnimate()) {
            previousTick = 0;
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (previousTick != 0) elapsed = (elapsed + Math.min(now - previousTick, 200)) % LOOP_MS;
        previousTick = now;
        invalidate();
        postDelayed(frame, FRAME_MS);
    }

    private void updateTicker() {
        removeCallbacks(frame);
        previousTick = 0;
        if (canAnimate()) postDelayed(frame, FRAME_MS);
    }

    @Override public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        aggregatedVisible = isVisible;
        updateTicker();
    }

    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        updateTicker();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateTicker();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        previousTick = 0;
        aggregatedVisible = false;
        super.onDetachedFromWindow();
    }
}
