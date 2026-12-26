package com.almog.nocturnetv;

import android.media.session.PlaybackState;
import java.util.List;
import java.util.function.Function;

final class PlaybackMath {
    private PlaybackMath() {}

    static <T,K> T next(List<T> sources, K current, Function<T,K> token) {
        for (int i = 0; i < sources.size(); i++) {
            if (current.equals(token.apply(sources.get(i)))) return sources.get((i + 1) % sources.size());
        }
        return sources.isEmpty() ? null : sources.get(0);
    }

    static boolean hasTimeline(int state) {
        switch (state) {
            case PlaybackState.STATE_PLAYING:
            case PlaybackState.STATE_PAUSED:
            case PlaybackState.STATE_BUFFERING:
            case PlaybackState.STATE_FAST_FORWARDING:
            case PlaybackState.STATE_REWINDING: return true;
            default: return false;
        }
    }

    static int priority(int state) {
        if (state == PlaybackState.STATE_PLAYING) return 5;
        if (state == PlaybackState.STATE_PAUSED) return 3;
        if (hasTimeline(state)) return 4;
        if (state == PlaybackState.STATE_CONNECTING) return 2;
        return state == PlaybackState.STATE_ERROR ? 0 : 1;
    }

    static String status(int state, boolean he) {
        switch (state) {
            case PlaybackState.STATE_PLAYING: return he ? "מתנגן" : "Playing";
            case PlaybackState.STATE_PAUSED: return he ? "מושהה" : "Paused";
            case PlaybackState.STATE_BUFFERING: return he ? "ממתין לטעינה" : "Buffering";
            case PlaybackState.STATE_CONNECTING: return he ? "מתחבר" : "Connecting";
            case PlaybackState.STATE_STOPPED: return he ? "נעצר" : "Stopped";
            case PlaybackState.STATE_ERROR: return he ? "שגיאת הפעלה" : "Playback error";
            case PlaybackState.STATE_REWINDING: return he ? "הרצה לאחור" : "Rewinding";
            case PlaybackState.STATE_FAST_FORWARDING: return he ? "הרצה קדימה" : "Fast-forwarding";
            case PlaybackState.STATE_SKIPPING_TO_NEXT:
            case PlaybackState.STATE_SKIPPING_TO_PREVIOUS:
            case PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM: return he ? "מעבר לרצועה" : "Changing tracks";
            default: return he ? "לא פעיל" : "Inactive";
        }
    }

    static long extrapolate(long position, long duration, long elapsed, float speed) {
        if (duration <= 0 || position < 0) return -1;
        double displacement = Float.isFinite(speed) ? Math.max(0L, elapsed) * (double) speed : 0;
        return Math.min(duration, Math.max(0L, (long) (position + displacement)));
    }
}
