package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.view.Surface;
import android.view.TextureView;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** A local video layer above the static wallpaper. The static wallpaper remains visible during startup or errors. */
final class VideoWallpaper extends TextureView implements TextureView.SurfaceTextureListener {
    private static final long START_TIMEOUT_MS = 8_000;

    private final File file;
    private final Runnable startupTimeout = this::fail;
    private MediaPlayer player;
    private Surface surface;
    private boolean visible;
    private boolean started;
    private boolean failed;
    private int videoWidth;
    private int videoHeight;

    VideoWallpaper(Context context, File file) {
        super(context);
        this.file = file;
        setOpaque(false);
        setAlpha(0f);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setSurfaceTextureListener(this);
    }

    /** Call on a worker with a private, bounded copy of the selected document. Never opens a URL. */
    static boolean valid(File file) {
        if (file == null || !file.isFile()) return false;
        long size = file.length();
        if (size < 16 || size > VideoLimits.MAX_BYTES) return false;
        MediaExtractor extractor = new MediaExtractor();
        try (FileInputStream input = new FileInputStream(file)) {
            DataInputStream header = new DataInputStream(input);
            long boxSize = Integer.toUnsignedLong(header.readInt());
            byte[] box = new byte[4];
            byte[] brand = new byte[4];
            header.readFully(box);
            header.readFully(brand);
            if (!VideoLimits.acceptsFile(size, boxSize, new String(box, StandardCharsets.US_ASCII),
                    new String(brand, StandardCharsets.US_ASCII))) return false;
            extractor.setDataSource(input.getFD(), 0, size);
            int count = extractor.getTrackCount();
            if (count != 1) return false;
            MediaFormat track = extractor.getTrackFormat(0);
            long duration = track.getLong(MediaFormat.KEY_DURATION);
            double rate = 0;
            if (track.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                try { rate = track.getInteger(MediaFormat.KEY_FRAME_RATE); }
                catch (ClassCastException fractional) { rate = track.getFloat(MediaFormat.KEY_FRAME_RATE); }
            }
            if (!VideoLimits.acceptsTrack(count, track.getString(MediaFormat.KEY_MIME),
                    track.getInteger(MediaFormat.KEY_WIDTH), track.getInteger(MediaFormat.KEY_HEIGHT),
                    duration, rate)) return false;
            extractor.selectTrack(0);
            long[] frames = new long[VideoLimits.MAX_FRAMES];
            int frame = 0;
            for (long pts = extractor.getSampleTime(); pts != -1; pts = extractor.getSampleTime()) {
                if (frame == frames.length || (extractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0
                        || extractor.getSampleSize() <= 0) return false;
                frames[frame++] = pts;
                if (!extractor.advance()) break;
            }
            return VideoLimits.acceptsCadence(frames, frame, duration);
        } catch (IOException | RuntimeException unsupported) {
            return false;
        } finally {
            extractor.release();
        }
    }

    private boolean canPlay() {
        return !failed && isAttachedToWindow() && visible && isShown()
                && isHardwareAccelerated() && getWindowVisibility() == VISIBLE
                && hasWindowFocus() && isAvailable() && getSurfaceTexture() != null;
    }

    private void syncPlayback() {
        if (!canPlay()) {
            release();
            return;
        }
        if (player != null) return;
        if (file == null || !file.isFile() || file.length() < 16 || file.length() > VideoLimits.MAX_BYTES) {
            fail();
            return;
        }
        try (FileInputStream input = new FileInputStream(file)) {
            long sourceSize = input.getChannel().size();
            if (sourceSize < 16 || sourceSize > VideoLimits.MAX_BYTES) {
                fail();
                return;
            }
            MediaPlayer candidate = new MediaPlayer();
            player = candidate;
            surface = new Surface(getSurfaceTexture());
            candidate.setSurface(surface);
            candidate.setDataSource(input.getFD(), 0, sourceSize);
            candidate.setOnPreparedListener(this::prepared);
            candidate.setOnVideoSizeChangedListener((current, width, height) -> {
                if (current != player || width <= 0 || height <= 0) return;
                if (!VideoLimits.acceptsDimensions(width, height)) {
                    fail();
                    return;
                }
                videoWidth = width;
                videoHeight = height;
                crop();
            });
            candidate.setOnInfoListener((current, what, extra) -> {
                if (current != player || what != MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) return false;
                reveal();
                return true;
            });
            candidate.setOnErrorListener((current, what, extra) -> {
                if (current == player) fail();
                return true;
            });
            candidate.prepareAsync();
            postDelayed(startupTimeout, START_TIMEOUT_MS);
        } catch (IOException | RuntimeException unavailable) {
            fail();
        }
    }

    private void prepared(MediaPlayer candidate) {
        if (candidate != player) return;
        if (!canPlay()) {
            release();
            return;
        }
        try {
            MediaPlayer.TrackInfo[] tracks = candidate.getTrackInfo();
            int duration = candidate.getDuration();
            if (tracks == null || tracks.length != 1 || tracks[0].getTrackType() != MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_VIDEO
                    || duration <= 0 || duration * 1_000L > VideoLimits.MAX_DURATION_US) {
                fail();
                return;
            }
            int width = candidate.getVideoWidth();
            int height = candidate.getVideoHeight();
            if (width > 0 && height > 0) {
                if (!VideoLimits.acceptsDimensions(width, height)) {
                    fail();
                    return;
                }
                videoWidth = width;
                videoHeight = height;
                crop();
            }
            candidate.setVolume(0f, 0f);
            candidate.setLooping(true);
            candidate.start();
            started = true;
        } catch (RuntimeException unavailable) {
            fail();
        }
    }

    private void reveal() {
        if (started && canPlay()) {
            removeCallbacks(startupTimeout);
            setAlpha(1f);
        }
    }

    private void crop() {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0 || videoWidth <= 0 || videoHeight <= 0) return;
        float aspect = (videoWidth * (float) height) / (videoHeight * (float) width);
        Matrix transform = new Matrix();
        transform.setScale(Math.max(1f, aspect), Math.max(1f, 1f / aspect), width * .5f, height * .5f);
        setTransform(transform);
    }

    private void fail() {
        failed = true;
        release();
    }

    private void release() {
        removeCallbacks(startupTimeout);
        setAlpha(0f);
        started = false;
        videoWidth = 0;
        videoHeight = 0;
        MediaPlayer current = player;
        player = null;
        if (current != null) {
            current.setOnPreparedListener(null);
            current.setOnVideoSizeChangedListener(null);
            current.setOnInfoListener(null);
            current.setOnErrorListener(null);
            current.release();
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
    }

    @Override public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        visible = isVisible;
        syncPlayback();
    }

    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        syncPlayback();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) syncPlayback();
        else release();
    }

    @Override protected void onDetachedFromWindow() {
        visible = false;
        release();
        super.onDetachedFromWindow();
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture, int width, int height) {
        syncPlayback();
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int width, int height) {
        crop();
    }

    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
        release();
        return true;
    }

    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture) {
        if (getAlpha() == 0f) reveal();
    }
}
