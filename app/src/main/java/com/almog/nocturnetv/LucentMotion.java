package com.almog.nocturnetv;

/** Scale durations from the original 150 ms focus cadence. Zero means place immediately. */
final class LucentMotion {
    private LucentMotion() {}

    static int cadence(boolean disabled, String speed) {
        if (disabled) return 0;
        if ("fast".equals(speed)) return 95;
        if ("slow".equals(speed)) return 225;
        return 150;
    }

    static int duration(int standard, int cadence) {
        return (standard * cadence + 75) / 150;
    }
}
