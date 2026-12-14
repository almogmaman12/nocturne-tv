package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import java.util.List;

/** The same live cover is used by Home, the library, the chooser and the organization preview. */
final class FolderArt extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mask = new Path();
    private final RectF destination = new RectF();
    private final List<Drawable> images;
    private final int color;
    private final float density;
    private Drawable cover;

    FolderArt(Context context, List<Drawable> images, int color) {
        super(context);
        this.images = images;
        this.color = color;
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void cover(Bitmap image) {
        if (image == null) return;
        cover = new BitmapDrawable(getResources(), image);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float radius = Math.min(13 * density, h * .19f);
        float pad = Math.min(5 * density, h * .08f);
        paint.setColor(color);
        canvas.drawRoundRect(0, 0, w, h, radius, radius, paint);
        if (cover != null) {
            destination.set(pad, pad, w - pad, h - pad);
            drawImage(canvas, cover, radius - pad, true);
        } else if (images.isEmpty()) {
            paint.setColor(0x9effffff);
            canvas.drawRoundRect(.28f*w, .26f*h, .48f*w, .49f*h, pad, pad, paint);
            paint.setColor(0xffedf5fa);
            canvas.drawRoundRect(.28f*w, .35f*h, .72f*w, .75f*h, pad, pad, paint);
        } else {
            int cols = images.size() == 1 ? 1 : 2;
            int rows = images.size() > 2 ? 2 : 1;
            float tileW = (w - (cols + 1) * pad) / cols, tileH = (h - (rows + 1) * pad) / rows;
            for (int i = 0; i < images.size(); i++) {
                int col = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? cols - 1 - i % cols : i % cols;
                float x = pad + col * (tileW + pad), y = pad + i / cols * (tileH + pad);
                destination.set(x, y, x + tileW, y + tileH);
                paint.setColor(0x3b091117);
                canvas.drawRoundRect(destination, pad, pad, paint);
                drawImage(canvas, images.get(i), pad, false);
            }
        }
    }

    private void drawImage(Canvas canvas, Drawable image, float radius, boolean crop) {
        int w = Math.max(1, image.getIntrinsicWidth()), h = Math.max(1, image.getIntrinsicHeight());
        float sx = destination.width() / w, sy = destination.height() / h;
        float scale = crop ? Math.max(sx, sy) : Math.min(sx, sy);
        mask.rewind();
        mask.addRoundRect(destination, radius, radius, Path.Direction.CW);
        int state = canvas.save();
        canvas.clipPath(mask);
        canvas.translate(destination.centerX() - w * scale * .5f, destination.centerY() - h * scale * .5f);
        canvas.scale(scale, scale);
        image.setBounds(0, 0, w, h);
        image.draw(canvas);
        canvas.restoreToCount(state);
    }
}
