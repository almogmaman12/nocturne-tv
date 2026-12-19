package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Launcher-only tones, using the current system sound stream and a bounded audition volume. */
final class LucentSounds {
    private static final String CONFIRM = "lucentSound";
    private static final String NAVIGATE = "lucentNavigationSound";
    private static final String LEVEL = "lucentSoundVolume";
    private static final String MUTED = "lucentSoundMuted";
    private static final int DEFAULT_LEVEL = 50;
    private static final long MIN_INTERVAL_MS = 105;
    private static final long RETRY_MS = 5000;
    private final ToneGenerator[] generators = new ToneGenerator[2];
    private final int[] gains = new int[2];
    private long lastTone = -MIN_INTERVAL_MS;
    private long retryAfter;

    private enum Preset {
        OFF("off", "Off", "כבוי", 0, 0, 0),
        SOFT("soft", "Soft", "עדין", ToneGenerator.TONE_PROP_BEEP, 42, 28),
        CLEAR("clear", "Clear", "ברור", ToneGenerator.TONE_PROP_ACK, 42, 56),
        SHORT("short", "Short tick", "נקישה קצרה", ToneGenerator.TONE_PROP_BEEP2, 30, 32);

        final String value;
        final String en;
        final String he;
        final int tone;
        final int duration;
        final int peak;

        Preset(String value, String en, String he, int tone, int duration, int peak) {
            this.value = value;
            this.en = en;
            this.he = he;
            this.tone = tone;
            this.duration = duration;
            this.peak = peak;
        }

        static Preset from(String value) {
            for (Preset preset : values()) if (preset.value.equals(value)) return preset;
            return OFF;
        }

        String label(boolean rtl) {
            return rtl ? he : en;
        }
    }

    void confirmation(Profile profile) {
        play(profile, CONFIRM);
    }

    void navigation(Profile profile) {
        play(profile, NAVIGATE);
    }

    private void play(Profile profile, String channel) {
        if (profile.enabled(MUTED, false)) return;
        Preset preset = Preset.from(profile.get(channel, "off"));
        if (preset == Preset.OFF) return;
        int gain = Math.round(preset.peak * volume(profile) / 100f);
        long now = SystemClock.elapsedRealtime();
        if (gain == 0 || now < retryAfter || now - lastTone < MIN_INTERVAL_MS) return;
        lastTone = now;
        try {
            int slot = NAVIGATE.equals(channel) ? 0 : 1;
            if (generators[slot] == null || gains[slot] != gain) {
                release(slot);
                generators[slot] = new ToneGenerator(AudioManager.STREAM_SYSTEM, gain);
                gains[slot] = gain;
            }
            if (!generators[slot].startTone(preset.tone, preset.duration)) {
                release();
                retryAfter = now + RETRY_MS;
            }
        } catch (RuntimeException unavailable) {
            release();
            retryAfter = now + RETRY_MS;
        }
    }

    void release() {
        for (int slot = 0; slot < generators.length; slot++) release(slot);
    }

    private void release(int slot) {
        ToneGenerator previous = generators[slot];
        generators[slot] = null;
        if (previous != null) previous.release();
    }

    private static int volume(Profile profile) {
        try {
            return Math.max(0, Math.min(100, Integer.parseInt(profile.get(LEVEL, "50"))));
        } catch (NumberFormatException invalid) {
            return DEFAULT_LEVEL;
        }
    }

    void show(Activity activity, boolean rtl, Profile profile, Consumer<AlertDialog> style) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Preset navigate = Preset.from(profile.get(NAVIGATE, "off"));
        Preset confirm = Preset.from(profile.get(CONFIRM, "off"));
        boolean muted = profile.enabled(MUTED, false);
        int volume = volume(profile);

        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(muted ? t(rtl, "Unmute launcher sounds", "ביטול השתקת צלילי מסך הבית")
                : t(rtl, "Mute launcher sounds", "השתקת צלילי מסך הבית"));
        actions.add(() -> {
            profile.set(MUTED, !muted);
            release();
            show(activity, rtl, profile, style);
        });
        labels.add(t(rtl, "Navigation", "ניווט") + " · " + navigate.label(rtl));
        actions.add(() -> choosePreset(activity, rtl, profile, style, NAVIGATE, navigate));
        labels.add(t(rtl, "Confirmation", "אישור") + " · " + confirm.label(rtl));
        actions.add(() -> choosePreset(activity, rtl, profile, style, CONFIRM, confirm));
        labels.add(t(rtl, "Launcher tone volume", "עוצמת צלילי מסך הבית") + " · " + volume + "%");
        actions.add(() -> chooseVolume(activity, rtl, profile, style));
        if (!muted && volume > 0) {
            if (navigate != Preset.OFF) {
                labels.add(t(rtl, "Preview navigation tone", "השמעת דוגמה לצליל הניווט"));
                actions.add(() -> {
                    navigation(profile);
                    show(activity, rtl, profile, style);
                });
            }
            if (confirm != Preset.OFF) {
                labels.add(t(rtl, "Preview confirmation tone", "השמעת דוגמה לצליל האישור"));
                actions.add(() -> {
                    confirmation(profile);
                    show(activity, rtl, profile, style);
                });
            }
        }

        style.accept(new AlertDialog.Builder(activity)
                .setTitle(t(rtl, "Sound Studio", "סטודיו צלילים"))
                .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton(t(rtl, "Close", "סגירה"), null)
                .show());
    }

    private void choosePreset(Activity activity, boolean rtl, Profile profile, Consumer<AlertDialog> style,
                              String channel, Preset selected) {
        Preset[] presets = Preset.values();
        String[] labels = new String[presets.length];
        for (int i = 0; i < presets.length; i++) labels[i] = presets[i].label(rtl);
        String title = NAVIGATE.equals(channel) ? t(rtl, "Navigation tone", "צליל ניווט")
                : t(rtl, "Confirmation tone", "צליל אישור");
        style.accept(new AlertDialog.Builder(activity).setTitle(title)
                .setSingleChoiceItems(labels, selected.ordinal(), (dialog, which) -> {
                    profile.set(channel, presets[which].value);
                    release();
                    dialog.dismiss();
                    show(activity, rtl, profile, style);
                })
                .setNegativeButton(t(rtl, "Back", "חזרה"), (dialog, which) -> show(activity, rtl, profile, style))
                .show());
    }

    private void chooseVolume(Activity activity, boolean rtl, Profile profile, Consumer<AlertDialog> style) {
        String[] labels = new String[11];
        for (int i = 0; i < labels.length; i++) labels[i] = (i * 10) + "%";
        style.accept(new AlertDialog.Builder(activity).setTitle(t(rtl, "Launcher tone volume", "עוצמת צלילי מסך הבית"))
                .setSingleChoiceItems(labels, Math.round(volume(profile) / 10f), (dialog, which) -> {
                    profile.set(LEVEL, String.valueOf(which * 10));
                    release();
                    dialog.dismiss();
                    show(activity, rtl, profile, style);
                })
                .setNegativeButton(t(rtl, "Back", "חזרה"), (dialog, which) -> show(activity, rtl, profile, style))
                .show());
    }

    private static String t(boolean rtl, String english, String hebrew) {
        return rtl ? hebrew : english;
    }
}
