
package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewParent;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Moves one retained highlight using render-thread view properties. */
final class LucentRail extends FrameLayout {
    static final Interpolator SETTLE = t -> (float) (1 - Math.exp(-7 * t) * (1 + 7 * t)) / .9927049f;
    private final boolean dock;
    private final float density;
    private final View highlight;
    private final TextView caption;
    private final int width;
    private final int height;
    private View selected;
    private boolean placed;

    LucentRail(Context context, boolean dock, boolean light) {
        super(context);
        this.dock = dock;
        density = getResources().getDisplayMetrics().density;
        width = dp(98);
        height = dp(dock ? 58 : 36);
        setClipChildren(false);
        setClipToPadding(false);

        highlight = new View(context);
        highlight.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        GradientDrawable material = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                light ? new int[]{0xbdffffff, 0x9bfffdf6, 0x64788892}
                        : dock ? new int[]{0x6ff6fbff, 0x31dce7ef, 0x447e94ab}
                        : new int[]{0xe5455973, 0xc1374863, 0xb0324057});
        material.setCornerRadius(dp(dock ? 13 : 18));
        highlight.setBackground(material);
        highlight.setPivotX(0);
        highlight.setPivotY(0);
        highlight.setAlpha(0f);
        addView(highlight, new LayoutParams(width, height, Gravity.TOP | Gravity.LEFT));

        if (dock) {
            caption = new TextView(context);
            caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            caption.setTextColor(light ? 0xff17252e : 0xfff6f9fd);
            caption.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            caption.setTextSize(19);
            caption.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
            caption.setSingleLine(true);
            caption.setEllipsize(TextUtils.TruncateAt.END);
            caption.setMaxWidth(dp(325));
            caption.setIncludeFontPadding(false);
            caption.setShadowLayer(dp(3), 0, dp(1), light ? 0x98ffffff : 0x99000000);
            caption.setAlpha(0);
            addView(caption, new LayoutParams(dp(325), dp(29), Gravity.TOP | Gravity.LEFT));
        } else caption = null;
    }

    void select(View target, String label, int cadence) {
        selected = target;
        if (caption != null && label != null && !TextUtils.equals(label, caption.getText())) caption.setText(label);
        showSelection(cadence);
    }

    void reconcileFocus() {
        if (!dock) return;
        post(() -> {
            if (!hasFocus()) {
                highlight.animate().cancel();
                highlight.setAlpha(0f);
                caption.animate().cancel();
                caption.setAlpha(0f);
            }
        });
    }

    private void showSelection(int cadence) {
        if (selected == null || getWidth() == 0 || selected.getWidth() == 0) return;
        int left = 0, top = 0;
        View view = selected;
        while (view != this) {
            left += view.getLeft();
            top += view.getTop();
            ViewParent parent = view.getParent();
            if (!(parent instanceof View)) return;
            view = (View) parent;
        }
        float marginX = dock ? dp(5) : 0;
        float marginY = dock ? dp(4) : 0;
        float x = left - marginX, y = top - marginY;
        float sx = (selected.getWidth() + 2 * marginX) / width;
        float sy = (selected.getHeight() + 2 * marginY) / height;
        float captionX = 0;
        if (caption != null) {
            float measured = Math.min(dp(325), caption.getPaint().measureText(caption.getText().toString()));
            captionX = Math.max(dp(8), Math.min(left + (selected.getWidth() - measured) / 2f,
                    getWidth() - measured - dp(8)));
        }
        boolean visible = !dock || hasFocus();
        boolean move = cadence > 0 && placed && visible && isAttachedToWindow();
        highlight.animate().cancel();
        if (caption != null) caption.animate().cancel();
        if (move) {
            highlight.animate().translationX(x).translationY(y).scaleX(sx).scaleY(sy).alpha(1)
                    .setDuration(LucentMotion.duration(dock ? 245 : 220, cadence)).setInterpolator(SETTLE).start();
            if (caption != null) caption.animate().translationX(captionX).alpha(1)
                    .setDuration(LucentMotion.duration(245, cadence)).setInterpolator(SETTLE).start();
        } else {
            highlight.setTranslationX(x);
            highlight.setTranslationY(y);
            highlight.setScaleX(sx);
            highlight.setScaleY(sy);
            highlight.setAlpha(visible ? 1 : 0);
            if (caption != null) {
                caption.setTranslationX(captionX);
                caption.setAlpha(visible ? 1 : 0);
            }
        }
        placed = true;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (changed || !placed) showSelection(0);
    }

    @Override protected void onDetachedFromWindow() {
        highlight.animate().cancel();
        if (caption != null) caption.animate().cancel();
        super.onDetachedFromWindow();
    }

    private int dp(int count) { return Math.round(count * density); }
}
