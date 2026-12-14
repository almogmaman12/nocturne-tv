package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import java.util.Map;

/** A bounded grid in the content viewport. Dock and navigation are independent siblings. */
final class WidgetBoard extends FrameLayout {
    private final Paint lines = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int gap, step, rows;
    private final boolean editing;
    private View moving;
    private boolean blocked;
    private final Rect selection = new Rect();

    WidgetBoard(Context context, Map<String, HomeGrid.Cell> cells, boolean editing) {
        super(context);
        float density = getResources().getDisplayMetrics().density;
        this.editing = editing;
        gap = Math.round(4 * density);
        step = Math.round(41 * density);
        rows = HomeGrid.rows(cells);
        setWillNotDraw(!editing);
        setMinimumHeight(rows * step);
        lines.setStrokeWidth(density);
    }

    void place(View view, HomeGrid.Cell cell) {
        int width = getResources().getConfiguration().screenWidthDp - 76;
        int px = Math.round(width * getResources().getDisplayMetrics().density);
        int left = px * cell.x / HomeGrid.COLUMNS;
        LayoutParams params = new LayoutParams(px * (cell.x + cell.width) / HomeGrid.COLUMNS - left - 2 * gap,
                step * cell.height - 2 * gap, Gravity.TOP | Gravity.START);
        params.setMarginStart(left + gap);
        params.topMargin = step * cell.y + gap;
        if (view.getParent() == null) addView(view, params);
        else view.setLayoutParams(params);
        if (moving == view) {
            requestReveal(view);
            blocked = false;
            invalidate();
        }
    }

    void select(View child) {
        moving = child;
        blocked = false;
        if (child != null) requestReveal(child);
        invalidate();
    }

    private void requestReveal(View child) {
        child.post(() -> {
            if (child.isAttachedToWindow()) child.requestRectangleOnScreen(
                    new Rect(0, -gap, child.getWidth(), child.getHeight() + gap));
        });
    }

    void reject() {
        blocked = true;
        invalidate();
        postDelayed(() -> { blocked = false; invalidate(); }, 180);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!editing) return;
        float width = getWidth() / (float) HomeGrid.COLUMNS;
        lines.setColor(0x6affffff);
        for (int x = 0; x <= HomeGrid.COLUMNS; x++)
            for (int y = 0; y <= rows; y++) canvas.drawCircle(x * width, y * step, gap / 3f, lines);
        if (moving == null) return;
        moving.getHitRect(selection);
        selection.inset(-gap / 2, -gap / 2);
        lines.setColor(blocked ? 0xffffa292 : 0xffa9e8ff);
        lines.setStyle(Paint.Style.STROKE);
        lines.setStrokeWidth(gap / 2f);
        canvas.drawRoundRect(selection.left, selection.top, selection.right, selection.bottom, gap * 4, gap * 4, lines);
        lines.setStrokeWidth(1f);
        canvas.drawLine(0, selection.top, getWidth(), selection.top, lines);
        canvas.drawLine(selection.left, 0, selection.left, getHeight(), lines);
        canvas.drawLine(0, selection.bottom, getWidth(), selection.bottom, lines);
        canvas.drawLine(selection.right, 0, selection.right, getHeight(), lines);
        lines.setStyle(Paint.Style.FILL);
    }
}
