package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.view.View;
import android.widget.ImageView;

/** A temporary visual layer for active playback. No artwork is copied to storage. */
final class AlbumBackdrop extends ImageView {
    private final MediaSessions sessions;
    private boolean active;
    private boolean visible;

    AlbumBackdrop(Context context) {
        super(context);
        setScaleType(ScaleType.CENTER_CROP);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setColorFilter(0x5607101d);
        sessions=new MediaSessions(context,this::refresh);
    }

    static Bitmap current(MediaController source) {
        if (source==null || !MediaSessions.playing(source.getPlaybackState())) return null;
        MediaMetadata metadata=source.getMetadata();
        Bitmap art=metadata==null?null:metadata.getDescription().getIconBitmap();
        if (art==null || art.isRecycled() || art.getWidth()>1920 || art.getHeight()>1920) return null;
        return art;
    }

    private void refresh() {
        Bitmap art=active && LucentNotificationAccess.isAuthorized(getContext())?current(sessions.controller()):null;
        setImageBitmap(art);
    }

    private void update() {
        if (sessions==null) return;
        boolean needed=visible && isAttachedToWindow() && hasWindowFocus() && getWindowVisibility()==VISIBLE;
        if (active==needed) return;
        active=needed;
        if (active) sessions.start();
        else { sessions.stop(); setImageDrawable(null); }
    }
    @Override public void onVisibilityAggregated(boolean value) {
        super.onVisibilityAggregated(value); visible=value; update();
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus); update();
    }
    @Override protected void onDetachedFromWindow() {
        visible=false; update(); super.onDetachedFromWindow();
    }
}
