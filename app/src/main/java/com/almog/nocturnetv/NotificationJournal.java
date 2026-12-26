package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.NavigableSet;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Private opt-in history of notification sources and times for one Space. */
final class NotificationJournal {
    private static final String STORE = "lucent_notification_journal";
    private static final String HISTORY = "history";
    private static final String VERSION = "1\n";
    private static final int LIMIT = 60;
    private static final int MAX_SOURCE_LENGTH = 255;
    private static final int MAX_STORED_LENGTH = 17_000;
    private static final long RETENTION_MS = 7L * 24 * 60 * 60 * 1000;
    private static final Pattern PACKAGE_NAME = Pattern.compile(
            "android|[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+");
    private static final Comparator<Entry> MOST_RECENT_FIRST =
            Comparator.comparingLong((Entry entry) -> entry.time).reversed()
                    .thenComparing(entry -> entry.source);

    private final SharedPreferences prefs;

    NotificationJournal(Context context) {
        prefs = context.getSharedPreferences(STORE + LocalSpaces.suffix(context), Context.MODE_PRIVATE);
    }

    static final class Entry {
        final String source;
        final long time;

        private Entry(String source, long time) {
            this.source = source;
            this.time = time;
        }
    }

    boolean enabled() {
        synchronized (prefs) {
            return enabled(read());
        }
    }

    boolean enabled(boolean enabled) {
        synchronized (prefs) {
            String current = read();
            if (enabled && enabled(current)) return true;
            return replace(current, enabled ? VERSION : null);
        }
    }

    boolean clear() {
        synchronized (prefs) {
            String current = read();
            return replace(current, enabled(current) ? VERSION : null);
        }
    }

    boolean record(String packageName, long postTime, long now) {
        if (!validSource(packageName) || !validTime(postTime, now)) return false;
        synchronized (prefs) {
            String current = read();
            if (!enabled(current)) return false;
            NavigableSet<Entry> records = decode(current, now);
            add(records, new Entry(packageName, postTime));
            return replace(current, encode(records));
        }
    }

    List<Entry> entries(long now) {
        if (now <= 0) return Collections.emptyList();
        synchronized (prefs) {
            String current = read();
            if (!enabled(current)) return Collections.emptyList();
            NavigableSet<Entry> records = decode(current, now);
            replace(current, encode(records));
            return Collections.unmodifiableList(new ArrayList<>(records));
        }
    }

    private static boolean enabled(String value) {
        return value != null && value.startsWith(VERSION);
    }

    private String read() {
        try {
            return prefs.getString(HISTORY, null);
        } catch (ClassCastException invalid) {
            return null;
        }
    }

    private boolean replace(String original, String next) {
        if (original == null ? next == null && !prefs.contains(HISTORY) : original.equals(next)) return true;
        if (write(next)) return true;
        // A failed commit can still update Android's in-memory preferences.
        write(original);
        return false;
    }

    private boolean write(String value) {
        try {
            SharedPreferences.Editor editor = prefs.edit();
            if (value == null) editor.remove(HISTORY);
            else editor.putString(HISTORY, value);
            return editor.commit();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static NavigableSet<Entry> decode(String stored, long now) {
        NavigableSet<Entry> records = new TreeSet<>(MOST_RECENT_FIRST);
        if (stored.length() > MAX_STORED_LENGTH) return records;
        String[] lines = stored.substring(VERSION.length()).split("\n");
        for (String line : lines) {
            int separator = line.indexOf('\t');
            if (separator <= 0 || separator > MAX_SOURCE_LENGTH) continue;
            String source = line.substring(0, separator);
            if (!validSource(source)) continue;
            try {
                long time = Long.parseLong(line.substring(separator + 1));
                if (validTime(time, now)) add(records, new Entry(source, time));
            } catch (NumberFormatException invalid) {
                // Ignore this record and keep any other valid entries.
            }
        }
        return records;
    }

    private static void add(NavigableSet<Entry> records, Entry entry) {
        records.add(entry);
        if (records.size() > LIMIT) records.pollLast();
    }

    private static String encode(NavigableSet<Entry> records) {
        StringBuilder result = new StringBuilder(VERSION);
        for (Entry record : records) {
            result.append(record.source).append('\t').append(record.time).append('\n');
        }
        return result.toString();
    }

    private static boolean validTime(long time, long now) {
        return time > 0 && time <= now && now - time < RETENTION_MS;
    }

    private static boolean validSource(String name) {
        return name != null && name.length() <= MAX_SOURCE_LENGTH && PACKAGE_NAME.matcher(name).matches();
    }
}
