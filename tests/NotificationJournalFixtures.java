package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class NotificationJournalFixtures {
    private static final long NOW = 2_000_000_000_000L;
    private static final long WEEK = 7L * 24 * 60 * 60 * 1000;
    private static final String STORE = "lucent_notification_journal";
    private static final String KEY = "history";
    private static int checks;

    private static void check(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("Notification journal check " + checks + " failed");
    }

    private static void retentionAndValidation() {
        Context context = new Context();
        NotificationJournal journal = new NotificationJournal(context);
        SharedPreferences prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
        check(!journal.enabled());
        check(journal.entries(NOW).isEmpty());
        check(!journal.record("tv.sources", NOW, NOW));
        check(!prefs.contains(KEY));
        check(journal.enabled(true));
        check(journal.enabled());
        check(!journal.record("", NOW, NOW));
        check(!journal.record(null, NOW, NOW));
        check(!journal.record("Title or message", NOW, NOW));
        check(!journal.record("tv.sources\tcontent", NOW, NOW));
        check(!journal.record("tv.sources\nsecret", NOW, NOW));
        check(!journal.record("tv..sources", NOW, NOW));
        check(!journal.record("tv.sources", 0, NOW));
        check(!journal.record("tv.sources", NOW + 1, NOW));
        check(!journal.record("tv.sources", NOW - WEEK, NOW));
        check(journal.record("tv.older", NOW - WEEK + 1, NOW));
        check(journal.record("tv.sources", NOW - 5, NOW));
        check(journal.record("android", NOW - 5, NOW));
        check(journal.record("tv.sources", NOW - 5, NOW));
        check(journal.record("tv.sources", NOW - 4, NOW));
        check(journal.enabled(true));
        List<NotificationJournal.Entry> entries = journal.entries(NOW);
        check(entries.size() == 4);
        check("tv.sources".equals(entries.get(0).source) && entries.get(0).time == NOW - 4);
        check("android".equals(entries.get(1).source));
        check("tv.sources".equals(entries.get(2).source));
        check("tv.older".equals(entries.get(3).source));
        try {
            entries.clear();
            throw new AssertionError("Journal result must be immutable");
        } catch (UnsupportedOperationException immutable) {
            checks++;
        }
        check(journal.entries(Long.MIN_VALUE).isEmpty());
        check(journal.entries(NOW + 1).size() == 3);
        check(!prefs.getString(KEY, "").contains("tv.older"));
        check(entries.size() == 4);
        check(journal.entries(NOW + WEEK).isEmpty());
        check("1\n".equals(prefs.getString(KEY, "")));
        check(journal.enabled());
    }

    private static void boundedAndIsolated() throws Exception {
        Context context = new Context();
        NotificationJournal original = new NotificationJournal(context);
        check(original.enabled(true));
        for (int i = 0; i < 80; i++) check(original.record("tv.test", NOW - i, NOW));
        List<NotificationJournal.Entry> entries = original.entries(NOW);
        check(entries.size() == 60);
        check(entries.get(0).time == NOW);
        check(entries.get(59).time == NOW - 59);
        check(original.record("tv.distinct_journal_source", NOW, NOW));
        String raw = new String(ProfileArchive.exportCurrent(context), StandardCharsets.UTF_8);
        check(!raw.contains("tv.distinct_journal_source"));
        check(!new LocalSpaces(context).exportCurrent(new HomeLayouts.Layout()).contains("tv.distinct_journal_source"));

        LocalSpaces spaces = new LocalSpaces(context);
        check(spaces.duplicate("Cinema"));
        check(spaces.select("Cinema"));
        NotificationJournal cinema = new NotificationJournal(context);
        check(!cinema.enabled());
        check(cinema.enabled(true));
        check(cinema.record("tv.cinema_journal_source", NOW, NOW));
        check(cinema.entries(NOW).size() == 1);
        check(original.entries(NOW).size() == 60);

        check(LocalProfiles.select(context, "Library", true));
        NotificationJournal otherProfile = new NotificationJournal(context);
        check(!otherProfile.enabled());
        check(!otherProfile.record("tv.test", NOW, NOW));
        check(LocalProfiles.select(context, "Home", false));
        check(new NotificationJournal(context).entries(NOW).get(0).source.equals("tv.cinema_journal_source"));
        check(spaces.select("Home"));
        check(new NotificationJournal(context).entries(NOW).size() == 60);
        check(original.clear());
        check(original.enabled());
        check(original.entries(NOW).isEmpty());
        check(cinema.entries(NOW).size() == 1);
        check(cinema.enabled(false));
        check(!cinema.enabled());
        check(cinema.enabled(true));
        check(cinema.entries(NOW).isEmpty());
    }

    private static void invalidStorageAndWriteFailures() {
        Context context = new Context();
        SharedPreferences prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
        NotificationJournal journal = new NotificationJournal(context);
        prefs.failNextCommit();
        check(!journal.enabled(true));
        check(!journal.enabled());
        check(journal.enabled(true));

        prefs.failNextCommit();
        check(!journal.record("tv.ignored", NOW, NOW));
        check(journal.entries(NOW).isEmpty());
        check(journal.record("tv.valid", NOW, NOW));
        String saved = prefs.getString(KEY, "");
        prefs.failNextCommit();
        check(!journal.clear());
        check(saved.equals(prefs.getString(KEY, "")));
        prefs.failNextCommit();
        check(!journal.enabled(false));
        check(journal.enabled());
        check(saved.equals(prefs.getString(KEY, "")));

        prefs.edit().putString(KEY, saved + "invalid\t" + NOW + "\ntv.invalid\tbad\n"
                + "tv.invalid\t" + (NOW + 1) + "\ntv.expired\t" + (NOW - WEEK) + "\n"
                + "tv.valid\t" + NOW + "\n").apply();
        check(journal.entries(NOW).size() == 1);
        check(saved.equals(prefs.getString(KEY, "")));
        prefs.edit().putBoolean(KEY, true).apply();
        check(!journal.enabled());
        check(!journal.record("tv.valid", NOW, NOW));
        check(journal.clear());
        check(!prefs.contains(KEY));
        prefs.edit().putString(KEY, "future version").apply();
        check(!journal.enabled());
        check(journal.enabled(true));
        check(journal.entries(NOW).isEmpty());
        char[] oversize = new char[17_001];
        prefs.edit().putString(KEY, "1\n" + new String(oversize)).apply();
        check(journal.entries(NOW).isEmpty());
        check("1\n".equals(prefs.getString(KEY, "")));
        check(journal.enabled(false));
        check(!prefs.contains(KEY));
    }

    public static void main(String[] args) throws Exception {
        retentionAndValidation();
        boundedAndIsolated();
        invalidStorageAndWriteFailures();
        System.out.println("Notification journal checks passed (" + checks + " checks)");
    }
}
