package com.almog.nocturnetv;

public final class VideoLimitFixtures {
    private static int checks;
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        checks++;
    }

    public static void main(String[] args) {
        check(VideoLimits.acceptsFile(1024, 24, "ftyp", "mp42"), "ordinary MP4");
        check(VideoLimits.acceptsFile(VideoLimits.MAX_BYTES, 32, "ftyp", "isom"), "maximum size");
        check(!VideoLimits.acceptsFile(VideoLimits.MAX_BYTES + 1, 24, "ftyp", "isom"), "oversize");
        check(!VideoLimits.acceptsFile(100, 104, "ftyp", "isom"), "truncated box");
        check(!VideoLimits.acceptsFile(100, 13, "ftyp", "isom"), "truncated header");
        check(!VideoLimits.acceptsFile(100, 21, "ftyp", "isom"), "incomplete brand");
        check(!VideoLimits.acceptsFile(100, 20, "RIFF", "isom"), "wrong file type");
        check(!VideoLimits.acceptsFile(100, 20, "ftyp", "qt  "), "unsupported container brand");
        check(VideoLimits.acceptsTrack(1, "video/avc", 1920, 1080, VideoLimits.MAX_DURATION_US, 30), "full HD");
        check(VideoLimits.acceptsTrack(1, "video/avc", 1080, 1920, 20_000_000, 0), "portrait and unspecified fps");
        check(!VideoLimits.acceptsTrack(2, "video/avc", 1280, 720, 1_000_000, 25), "additional track");
        check(!VideoLimits.acceptsTrack(1, "video/hevc", 1280, 720, 1_000_000, 25), "codec");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 1920, 1200, 1_000_000, 25), "short edge maximum");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 720, 1921, 1_000_000, 25), "long edge maximum");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 0, 720, 1_000_000, 25), "missing width");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 1280, 720, 0, 25), "missing duration");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 1280, 720, VideoLimits.MAX_DURATION_US + 1, 25), "duration");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 1280, 720, 1_000_000, 31), "rate");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 1280, 720, 1_000_000, Double.NaN), "invalid rate");
        check(!VideoLimits.acceptsTrack(1, "video/avc", 1280, 720, 1_000_000, -1), "negative rate");
        check(VideoLimits.acceptsCadence(new long[]{66_667, 0, 33_333}, 3, 100_000), "reordered AVC frames");
        check(!VideoLimits.acceptsCadence(new long[]{0, 0}, 2, 200_000), "duplicate timestamps");
        check(!VideoLimits.acceptsCadence(new long[]{0, 16_667, 80_000}, 3, 1_000_000), "brief high-rate burst");
        check(!VideoLimits.acceptsCadence(new long[]{0, 200_001}, 2, 200_000), "sample beyond duration");
        check(!VideoLimits.acceptsCadence(new long[]{-2, 1}, 2, 200_000), "negative timestamp");
        check(!VideoLimits.acceptsCadence(new long[]{}, 0, 1_000_000), "empty sequence");
        check(!VideoLimits.acceptsCadence(new long[]{0}, 2, 1_000_000), "count mismatch");
        long[] full = new long[VideoLimits.MAX_FRAMES + 1];
        for (int i = 0; i < full.length; i++) full[i] = i * 1_000_000L / 30;
        check(VideoLimits.acceptsCadence(full, VideoLimits.MAX_FRAMES, VideoLimits.MAX_DURATION_US), "30fps for 90 seconds");
        check(!VideoLimits.acceptsCadence(full, full.length, VideoLimits.MAX_DURATION_US), "sample count bound");
        for (int i = 0; i < 31; i++) full[i] = i * 1_000_000L / 60;
        check(!VideoLimits.acceptsCadence(full, 31, 2_000_000), "short high-rate burst");
        check(!VideoLimits.acceptsCadence(full, 25, 410_000), "excess average rate");
        System.out.println("Video wallpaper limit checks passed (" + checks + " checks)");
    }
}
