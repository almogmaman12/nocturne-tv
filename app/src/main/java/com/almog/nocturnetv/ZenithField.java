package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.SparseArray;
import android.view.View;

/** Procedural contours are built on size change. Focus changes only the lighting shader. */
final class ZenithField extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path contours = new Path();
    private final SparseArray<RadialGradient> lighting = new SparseArray<>();
    private int color;

    ZenithField(Context context, int color) {
        super(context);
        this.color = color;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ink.setColor(0x55af986d);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(1f);
    }

    void light(int next) {
        if (color == next) return;
        color = next;
        updateLight(getWidth(), getHeight());
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        lighting.clear();
        contours.reset();
        for (int i = 0; i < 13; i++) {
            float offset = i * h * .039f;
            contours.moveTo(-w * .06f, h * .17f + offset);
            contours.cubicTo(w * .34f, h * .88f + offset, w * .56f, -h * .43f + offset,
                    w * 1.05f, h * .42f + offset);
        }
        updateLight(w, h);
    }

    private void updateLight(int w, int h) {
        if (w < 1 || h < 1) return;
        RadialGradient shader = lighting.get(color);
        if (shader == null) {
            shader = new RadialGradient(w * .63f, h * .57f, w * .62f,
                    new int[]{color, Color.TRANSPARENT}, null, Shader.TileMode.CLAMP);
            lighting.put(color, shader);
        }
        paint.setShader(shader);
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.save();
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) {
            canvas.translate(getWidth(), 0);
            canvas.scale(-1f, 1f);
        }
        if (paint.getShader() != null) canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        canvas.drawPath(contours, ink);
        canvas.restore();
    }
}
