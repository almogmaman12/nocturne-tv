package com.almog.nocturnetv;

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

    static long extrapolate(long position, long duration, long elapsed, float speed) {
        if (duration <= 0 || position < 0) return -1;
        double displacement = Float.isFinite(speed) ? Math.max(0L, elapsed) * (double) speed : 0;
        return Math.min(duration, Math.max(0L, (long) (position + displacement)));
    }
}
