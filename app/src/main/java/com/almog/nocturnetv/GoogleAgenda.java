package com.almog.nocturnetv;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Instances;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

final class GoogleAgenda {
    static final class Event {
        final String title;
        final LocalDate day;
        final long start;
        final boolean allDay;

        Event(String title, LocalDate day, long start, boolean allDay) {
            this.title = title;
            this.day = day;
            this.start = start;
            this.allDay = allDay;
        }
    }

    private GoogleAgenda() {}

    static boolean unchanged(List<Event> before, List<Event> after) {
        if (before == null || before.size() != after.size()) return false;
        for (int i = 0; i < before.size(); i++) {
            Event a = before.get(i), b = after.get(i);
            if (a.start != b.start || a.allDay != b.allDay || !a.day.equals(b.day)
                    || !java.util.Objects.equals(a.title, b.title)) return false;
        }
        return true;
    }

    static List<Event> upcoming(Context context, long now) {
        ZoneId localZone = ZoneId.systemDefault();
        LocalDate today = Instant.ofEpochMilli(now).atZone(localZone).toLocalDate();
        List<Event> events = new ArrayList<>();
        appendDay(context, today, localZone, events);
        appendDay(context, today.plusDays(1), localZone, events);
        return events;
    }

    private static void appendDay(Context context, LocalDate day, ZoneId localZone, List<Event> events) {
        long start = day.atStartOfDay(localZone).toInstant().toEpochMilli();
        long end = day.plusDays(1).atStartOfDay(localZone).toInstant().toEpochMilli();
        long utcStart = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long utcEnd = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        Uri.Builder range = Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(range, Math.min(start, utcStart));
        ContentUris.appendId(range, Math.max(end, utcEnd));
        String[] columns = {Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY};
        String filter = Calendars.ACCOUNT_TYPE + "=? AND " + Calendars.VISIBLE + "=? AND ("
                + Events.STATUS + " IS NULL OR " + Events.STATUS + "!=?)";
        String[] values = {"com.google", "1", Integer.toString(Events.STATUS_CANCELED)};
        final int limit = events.size() + 8;
        try (Cursor rows = context.getContentResolver().query(range.build(), columns, filter, values,
                Instances.BEGIN + " ASC")) {
            if (rows == null) return;
            while (events.size() < limit && rows.moveToNext()) {
                boolean allDay = rows.getInt(3) != 0;
                long from = allDay ? utcStart : start;
                long until = allDay ? utcEnd : end;
                long begin = rows.getLong(1);
                long finish = rows.getLong(2);
                boolean overlaps = begin < until && (finish > from || (begin >= from && begin == finish));
                if (overlaps) events.add(new Event(rows.getString(0), day, Math.max(begin, from), allDay));
            }
        }
    }
}
