package ru.sergey.callstats;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/** No Android dependencies: the same calculations are exercised by the JVM tests. */
public final class Statistics {
    public static final int DAY = 0, WEEK = 1, MONTH = 2;
    public long total, incoming, answered, outgoing, missed, rejected, blocked, external;
    public long incomingSeconds, outgoingSeconds;

    // CallLog.Calls types: 1 incoming, 2 outgoing, 3 missed, 4 voicemail,
    // 5 rejected, 6 blocked, 7 answered on another device. Voicemail is not a call.
    public void add(int type, long seconds) {
        seconds = Math.max(0L, seconds);
        if (type == 2) { outgoing++; outgoingSeconds += seconds; total++; return; }
        if (type != 1 && type != 3 && type != 5 && type != 6 && type != 7) return;
        incoming++; total++;
        switch (type) {
            case 1: answered++; incomingSeconds += seconds; break;
            case 3: missed++; break;
            case 5: rejected++; break;
            case 6: blocked++; break;
            case 7: external++; break;
            default: break;
        }
    }

    public long seconds() { return incomingSeconds + outgoingSeconds; }

    public static LocalDate start(LocalDate anchor, int period) {
        switch (period) {
            case WEEK: return anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH: return anchor.withDayOfMonth(1);
            default: return anchor;
        }
    }

    public static LocalDate next(LocalDate start, int period, int direction) {
        switch (period) {
            case WEEK: return start.plusWeeks(direction);
            case MONTH: return start.plusMonths(direction);
            default: return start.plusDays(direction);
        }
    }

    public static long[] bounds(LocalDate anchor, int period, ZoneId zone) {
        LocalDate first = start(anchor, period);
        return new long[] { first.atStartOfDay(zone).toInstant().toEpochMilli(),
                next(first, period, 1).atStartOfDay(zone).toInstant().toEpochMilli() };
    }

    public static String duration(long seconds) {
        seconds = Math.max(0L, seconds);
        return String.format(Locale.forLanguageTag("ru"), "%d ч %02d мин %02d с",
                seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }
}
