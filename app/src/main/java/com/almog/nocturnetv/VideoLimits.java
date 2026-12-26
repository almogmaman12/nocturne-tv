package com.almog.nocturnetv;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Limits for local, silent video wallpapers. */
final class VideoLimits {
    static final long MAX_BYTES = 32L * 1024 * 1024;
    static final long MAX_DURATION_US = 90_000_000L;
    static final int MAX_FRAME_RATE = 30;
    static final int MAX_FRAMES = MAX_FRAME_RATE * 90;
    private static final String AVC = "video/avc";
    private static final Set<String> BRANDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "isom", "iso2", "iso3", "iso4", "iso5", "iso6", "mp41", "mp42", "avc1", "M4V ")));

    private VideoLimits() {}

    static boolean acceptsFile(long size, long typeBoxSize, String boxName, String majorBrand) {
        return size >= 16 && size <= MAX_BYTES && typeBoxSize >= 16 && typeBoxSize <= size
                && (typeBoxSize & 3) == 0 && "ftyp".equals(boxName) && BRANDS.contains(majorBrand);
    }

    static boolean acceptsDimensions(int width, int height) {
        return Math.min(width, height) > 0 && Math.min(width, height) <= 1080
                && Math.max(width, height) <= 1920;
    }

    static boolean acceptsTrack(int trackCount, String mime, int width, int height, long durationUs,
                                double reportedFrameRate) {
        // Zero means the container does not report a frame rate. Sample timestamps still get checked.
        return trackCount == 1 && AVC.equals(mime) && acceptsDimensions(width, height)
                && durationUs > 0 && durationUs <= MAX_DURATION_US
                && Double.isFinite(reportedFrameRate) && reportedFrameRate >= 0
                && reportedFrameRate <= MAX_FRAME_RATE;
    }

    static boolean acceptsCadence(long[] timestamps, int count, long durationUs) {
        if (count <= 0 || count > MAX_FRAMES || count > timestamps.length
                || durationUs <= 0 || durationUs > MAX_DURATION_US) return false;
        // Allow one partial interval at the end of the clip. The local window check handles bursts.
        if ((count - 1) * 1_000_000L > durationUs * MAX_FRAME_RATE) return false;
        long[] ordered = Arrays.copyOf(timestamps, count);
        Arrays.sort(ordered); // AVC presentation timestamps can arrive out of order.
        for (int i = 0; i < count; i++) {
            long time = ordered[i];
            if (time < 0 || time > durationUs) return false;
            // Common 1 kHz MP4 timescales can round one endpoint by up to a millisecond.
            if (i > 0 && time - ordered[i - 1] < 32_333) return false;
            if (i >= MAX_FRAME_RATE && time - ordered[i - MAX_FRAME_RATE] < 999_000) return false;
        }
        return true;
    }
}
