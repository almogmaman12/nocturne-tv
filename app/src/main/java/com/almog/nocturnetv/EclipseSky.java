package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Native wallpaper. Its geometry is independent of accounts and app integrations. */
final class EclipseSky extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient glow;
    private float center;
    private float height;
    private float radius;
    private int light;

    EclipseSky(Context context, int light) {
        super(context);
        this.light = light;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setLight(int color) {
        if (color == light) return;
        light = color;
        refresh();
        invalidate();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        refresh();
    }

    private void refresh() {
        if (getWidth() == 0 || getHeight() == 0) return;
        center = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? getWidth() * .27f : getWidth() * .73f;
        height = getHeight() * .36f;
        radius = getHeight() * .31f;
        float offset = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -.25f : .25f;
        glow = new RadialGradient(center + radius * offset, height - radius * .22f, radius * 1.60f,
                new int[]{light, 0x99000000 | (light & 0xffffff), Color.TRANSPARENT},
                new float[]{0f, .53f, 1f}, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (glow == null) return;
        paint.setShader(glow);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        paint.setShader(null);
        paint.setColor(0xff090f16);
        canvas.drawCircle(center, height, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.25f);
        paint.setColor(0xbb000000 | (light & 0xffffff));
        canvas.drawCircle(center, height, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
