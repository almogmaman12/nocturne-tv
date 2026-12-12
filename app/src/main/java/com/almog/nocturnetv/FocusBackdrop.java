package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Keeps the visible backdrop while waiting for the current focus target's artwork. */
final class FocusBackdrop extends FrameLayout {
    private final Handler handler;
    private ImageView visible;
    private ImageView incoming;
    private ImageView receiver;
    private Runnable pending;
    private String displayedId;
    private String requestedId;

    FocusBackdrop(Context context, Handler handler, int dimming) {
        super(context);
        this.handler = handler;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        visible = image(context);
        incoming = image(context);
        addView(visible, new LayoutParams(-1, -1));
        addView(incoming, new LayoutParams(-1, -1));
        View shade = new View(context);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{dimming << 24 | 0x080b15, 0xbc080b15, 0xff080b15}));
        addView(shade, new LayoutParams(-1, -1));
    }

    private static ImageView image(Context context) {
        ImageView view = new ImageView(context);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        return view;
    }

    void cancelPending() {
        if (pending != null) handler.removeCallbacks(pending);
        pending = null;
        receiver = null;
    }

    void show(Jellyfin jellyfin, Jellyfin.Item item, int duration) {
        if (item != null && item.id.equals(requestedId)) return;
        cancelPending();
        requestedId = item == null ? null : item.id;
        if (item == null || item.imagePath.isEmpty()) return;
        if (item.id.equals(displayedId)) return;
        pending = () -> {
            receiver = new ImageView(getContext()) {
                @Override public void setImageBitmap(Bitmap bitmap) {
                    if (bitmap != null && receiver == this && isAttachedToStage()) {
                        displayedId = item.id;
                        reveal(bitmap, duration);
                    }
                }
            };
            jellyfin.setArtwork(receiver, item, true);
        };
        handler.postDelayed(pending, 125);
    }

    private boolean isAttachedToStage() { return isAttachedToWindow(); }

    private void reveal(Bitmap bitmap, int duration) {
        incoming.animate().cancel();
        visible.animate().cancel();
        removeView(incoming);
        addView(incoming, 1, new LayoutParams(-1, -1));
        incoming.setImageBitmap(bitmap);
        ImageView retiring = visible;
        incoming.setVisibility(VISIBLE);
        incoming.setAlpha(duration == 0 ? 1f : 0f);
        Runnable release = () -> {
            retiring.setImageDrawable(null);
            retiring.setVisibility(INVISIBLE);
        };
        retiring.setAlpha(1f);
        if (duration == 0) release.run();
        else incoming.animate().alpha(1f).setDuration(duration).withEndAction(release).start();
        ImageView previous = visible;
        visible = incoming;
        incoming = previous;
    }

    @Override protected void onDetachedFromWindow() {
        cancelPending();
        super.onDetachedFromWindow();
    }
}
