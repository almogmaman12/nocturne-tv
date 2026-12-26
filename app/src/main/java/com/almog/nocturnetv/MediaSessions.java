package com.almog.nocturnetv;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** A view-scoped media subscription. Never stores session tokens or metadata on disk. */
final class MediaSessions {
    private final Context context;
    private final MediaSessionManager manager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable changed;
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::choose;
    private final MediaController.Callback events = new MediaController.Callback() {
        @Override public void onSessionDestroyed() { if (started) choose(LucentNotificationAccess.sessions(context)); }
        @Override public void onMetadataChanged(MediaMetadata ignored) { if (started) changed.run(); }
        @Override public void onPlaybackStateChanged(PlaybackState ignored) {
            if (!started) return;
            if (manual == null && !playing(state())) choose(LucentNotificationAccess.sessions(context));
            else changed.run();
        }
    };
    private MediaSession.Token manual;
    private MediaController selected;
    private boolean started, registered;
    private List<MediaController> available = Collections.emptyList();

    MediaSessions(Context context, Runnable changed) {
        this.context = context;
        this.changed = changed;
        manager = context.getSystemService(MediaSessionManager.class);
    }

    void start() {
        if (started) return;
        started = true;
        if (manager != null && LucentNotificationAccess.isAuthorized(context)) {
            try {
                manager.addOnActiveSessionsChangedListener(sessions,
                        new ComponentName(context, LucentNotificationAccess.class), main);
                registered = true;
            } catch (SecurityException unavailable) { }
        }
        choose(LucentNotificationAccess.sessions(context));
    }

    void stop() {
        started = false;
        if (registered) {
            try { manager.removeOnActiveSessionsChangedListener(sessions); }
            catch (SecurityException ignored) { }
            registered = false;
        }
        if (selected != null) selected.unregisterCallback(events);
        selected = null;
        available = Collections.emptyList();
    }

    void selectNext() {
        if (!started || selected == null || available.size() < 2) return;
        // Android may rewrap a session on each update. Compare its stable token.
        MediaController next = PlaybackMath.next(available, selected.getSessionToken(), MediaController::getSessionToken);
        manual = next.getSessionToken();
        choose(LucentNotificationAccess.sessions(context));
    }

    private void choose(List<MediaController> list) {
        if (!started) return;
        available = list == null ? Collections.emptyList() : list;
        MediaController next = active(available, manual);
        if (next == null || !next.getSessionToken().equals(manual)) manual = null;
        if (selected == null || next == null || !selected.getSessionToken().equals(next.getSessionToken())) {
            if (selected != null) selected.unregisterCallback(events);
            selected = next;
            if (selected != null) selected.registerCallback(events, main);
        }
        changed.run();
    }

    static MediaController active(List<MediaController> list, MediaSession.Token preferred) {
        if (list.isEmpty()) return null;
        if (preferred != null) for (MediaController candidate : list)
            if (preferred.equals(candidate.getSessionToken())) return candidate;
        MediaController best = list.get(0);
        int highest = -1;
        for (MediaController candidate : list) {
            PlaybackState state = candidate.getPlaybackState();
            int rank = state == null ? 0 : PlaybackMath.priority(state.getState());
            if (rank > highest) { best = candidate; highest = rank; }
            if (playing(state)) break;
        }
        return best;
    }

    List<MediaController> available() { return available; }
    MediaController controller() { return selected; }
    PlaybackState state() { return selected == null ? null : selected.getPlaybackState(); }

    static boolean playing(PlaybackState state) {
        return state != null && state.getState() == PlaybackState.STATE_PLAYING;
    }

    static String status(PlaybackState state, boolean he) {
        return PlaybackMath.status(state == null ? PlaybackState.STATE_NONE : state.getState(), he);
    }

    static long position(PlaybackState state, long duration) {
        if (state == null || !PlaybackMath.hasTimeline(state.getState()) || state.getPosition() < 0 || duration <= 0) return -1;
        long elapsed = state.getLastPositionUpdateTime() <= 0 ? 0 : SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime();
        return PlaybackMath.extrapolate(state.getPosition(), duration, elapsed, playing(state) ? state.getPlaybackSpeed() : 0);
    }

    static String clock(long millis) {
        long seconds = Math.max(0L, millis) / 1000;
        return seconds >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
