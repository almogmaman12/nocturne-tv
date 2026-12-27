
package com.almog.nocturnetv;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Rounded material backed by a single low-resolution wallpaper for all surfaces. */
final class LucentGlass extends Drawable {
    private final Bitmap texture;
    private final View anchor;
    private final View wallpaper;
    private final float radius;
    private final boolean dense;
    private final boolean light;
    private final float reflectionStrength;
    private final float opacity;
    private final int surfaceTint;
    private final String quality;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint samplePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap cachedSurface;
    private Canvas cachedCanvas;
    private int cachedX;
    private int cachedY;
    private long cachedAt;
    private final RectF area = new RectF();
    private final Matrix matrix = new Matrix();
    private final int[] offset = new int[2];
    private final int[] backdrop = new int[2];
    private final BitmapShader shader;
    private LinearGradient reflection;
    private LinearGradient glint;
    private final Path opticalRim = new Path();
    private final RectF inset = new RectF();
    private int sampleX = -1;
    private int sampleY = -1;
    private int highlight = 0xfff4f4f1;
    private PorterDuffColorFilter toneFilter;

    LucentGlass(Bitmap texture, View anchor, View wallpaper, float radius, boolean dense, String quality, boolean light, float reflectionStrength, float opacity,int surfaceTint) {
        this.surfaceTint=surfaceTint;
        this.opacity = opacity;
        this.texture = texture;
        this.anchor = anchor;
        this.wallpaper = wallpaper;
        this.radius = radius;
        this.dense = dense;
        this.light = light;
        this.reflectionStrength = reflectionStrength;
        this.quality = quality;
        shader = texture == null ? null : new BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        updateTone(128);
    }

    @Override protected void onBoundsChange(Rect bounds) {
        area.set(bounds);
        cachedSurface = null;
        cachedCanvas = null;
        opticalRim.reset();
        opticalRim.setFillType(Path.FillType.EVEN_ODD);
        if (area.isEmpty()) return;
        float curve = curve();
        float rim = Math.min(dense ? 6f : 5f, Math.min(area.width(), area.height()) * .10f);
        opticalRim.addRoundRect(area, curve, curve, Path.Direction.CW);
        inset.set(area);
        inset.inset(rim, rim);
        opticalRim.addRoundRect(inset, Math.max(0, curve - rim), Math.max(0, curve - rim), Path.Direction.CW);
        setLightGradients();
    }

    private void setLightGradients() {
        reflection = new LinearGradient(area.left, area.top, area.right, area.bottom,
                new int[]{withAlpha(highlight, (int) (161 * reflectionStrength)), withAlpha(highlight, 20),
                        withAlpha(highlight, 5), withAlpha(highlight, (int) (67 * reflectionStrength))},
                new float[]{0f, .24f, .67f, 1f}, Shader.TileMode.CLAMP);
        glint = new LinearGradient(0, area.top, 0, area.bottom,
                new int[]{withAlpha(highlight, (int) (48 * reflectionStrength)), withAlpha(highlight, 8), 0x00ffffff, 0x54000000},
                new float[]{0f, .12f, .64f, 1f}, Shader.TileMode.CLAMP);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00ffffff) | (alpha << 24);
    }

    private void sampleLight(float tx, float ty, float zoom) {
        if (texture == null || texture.getConfig() == Bitmap.Config.HARDWARE) return;
        int x = Math.max(0, Math.min(texture.getWidth() - 1, Math.round((area.centerX() - tx) / zoom)));
        int y = Math.max(0, Math.min(texture.getHeight() - 1, Math.round((area.centerY() - ty) / zoom)));
        if (sampleX >= 0 && Math.abs(x - sampleX) < 12 && Math.abs(y - sampleY) < 12) return;
        sampleX = x;
        sampleY = y;
        int pixel = texture.getPixel(x, y);
        int r = Color.red(pixel), g = Color.green(pixel), b = Color.blue(pixel);
        highlight = Color.rgb(218 + r / 7, 218 + g / 7, 218 + b / 7);
        int lightness = (r * 2 + g * 5 + b) / 8;
        updateTone(lightness);
        setLightGradients();
    }

    private void updateTone(int lightness) {
        int tone = light ? withAlpha(0xfff9ed, dense ? 125 - lightness / 8 : 92 - lightness / 9)
                : withAlpha(0x14171a, dense ? 98 + lightness / 4 : 40 + lightness / 6);
        if (surfaceTint!=0) tone=withAlpha(surfaceTint,dense?177:139);
        toneFilter = new PorterDuffColorFilter(tone, PorterDuff.Mode.SRC_ATOP);
    }

    private float curve() {
        return Math.min(radius, Math.min(area.width(), area.height()) / 2f);
    }

    @Override public void draw(Canvas canvas) {
        if (area.isEmpty()) return;
        if (canvas.isHardwareAccelerated() && !dense && shader != null && wallpaper != null
                && wallpaper.getWidth() > 0 && area.width() >= 48f && area.height() >= 28f) {
            anchor.getLocationOnScreen(offset);
            wallpaper.getLocationOnScreen(backdrop);
            int x = backdrop[0] - offset[0];
            int y = backdrop[1] - offset[1];
            long now = android.os.SystemClock.uptimeMillis();
            if (cachedSurface == null || ((Math.abs(x - cachedX) > 20 || Math.abs(y - cachedY) > 20)
                    && now - cachedAt > 180)) {
                cachedX = x;
                cachedY = y;
                cachedAt = now;
                if (cachedSurface == null) {
                    float scale = Math.min(.55f, 448f / area.width());
                    cachedSurface = Bitmap.createBitmap(Math.max(1, Math.round(area.width() * scale)),
                            Math.max(1, Math.round(area.height() * scale)), Bitmap.Config.ARGB_8888);
                    cachedCanvas = new Canvas(cachedSurface);
                }
                cachedSurface.eraseColor(Color.TRANSPARENT);
                cachedCanvas.save();
                cachedCanvas.scale(cachedSurface.getWidth() / area.width(), cachedSurface.getHeight() / area.height());
                cachedCanvas.translate(-area.left, -area.top);
                drawMaterial(cachedCanvas);
                cachedCanvas.restore();
            }
            canvas.drawBitmap(cachedSurface, null, area, samplePaint);
            return;
        }
        drawMaterial(canvas);
    }

    private void drawMaterial(Canvas canvas) {
        boolean efficient = "efficient".equals(quality);
        boolean ultra = "ultra".equals(quality);
        float curve = curve();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        if (shader != null && wallpaper != null && wallpaper.getWidth() > 0 && wallpaper.getHeight() > 0) {
            anchor.getLocationOnScreen(offset);
            wallpaper.getLocationOnScreen(backdrop);
            float zoom = Math.max(wallpaper.getWidth() / (float) texture.getWidth(),
                    wallpaper.getHeight() / (float) texture.getHeight());
            matrix.setScale(zoom, zoom);
            float tx = backdrop[0] - offset[0] + (wallpaper.getWidth() - texture.getWidth() * zoom) / 2f;
            float ty = backdrop[1] - offset[1] + (wallpaper.getHeight() - texture.getHeight() * zoom) / 2f;
            matrix.postTranslate(tx, ty);
            if (!efficient) sampleLight(tx, ty, zoom);
            shader.setLocalMatrix(matrix);
            paint.setShader(shader);
            paint.setColorFilter(toneFilter);
            paint.setAlpha(Math.round((dense ? 248 : 233)*opacity));
            canvas.drawRoundRect(area, curve, curve, paint);
            if (!efficient && (dense || ultra)) {
                float bend = ultra ? 1.037f : 1.023f;
                matrix.postScale(bend, bend + .018f, area.centerX(), area.centerY());
                shader.setLocalMatrix(matrix);
                paint.setAlpha(Math.round((ultra ? 172 : 125)*opacity));
                canvas.drawPath(opticalRim, paint);
            }
            paint.setColorFilter(null);
            paint.setShader(null);
        } else {
            paint.setColor(surfaceTint!=0 ? withAlpha(surfaceTint,dense?248:211) : light ? dense ? 0xffece8df : 0xc9ece8df : dense ? 0xff242a30 : 0xc9222830);
            paint.setAlpha(Math.round(paint.getAlpha()*opacity));
            canvas.drawRoundRect(area, curve, curve, paint);
        }
        paint.setAlpha(255);
        if (ultra && glint != null) {
            paint.setShader(glint);
            canvas.drawPath(opticalRim, paint);
        }
        if (reflection != null) {
            paint.setShader(reflection);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(ultra ? 1.25f : .85f);
            canvas.drawRoundRect(area, curve, curve, paint);
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
