package ru.sergey.callstats;

import java.time.LocalDate;
import java.time.ZoneId;

public final class StatisticsTest {
    private static int assertions;
    private static void equal(Object expected, Object actual) {
        assertions++;
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    public static void main(String[] args) {
        Statistics s = new Statistics();
        s.add(1, 120); s.add(2, 3600); s.add(2, 0);
        s.add(3, 900); s.add(5, 800); s.add(6, 700); s.add(7, 600);
        s.add(4, 500); s.add(99, 400);
        equal(7L, s.total); equal(5L, s.incoming); equal(2L, s.outgoing);
        equal(1L, s.answered); equal(1L, s.missed); equal(1L, s.rejected);
        equal(1L, s.blocked); equal(1L, s.external); equal(3720L, s.seconds());
        s.add(1, -60); equal(3720L, s.seconds()); equal(2L, s.answered);
        equal("1 ч 02 мин 00 с", Statistics.duration(s.seconds()));
        equal("0 ч 00 мин 00 с", Statistics.duration(-1));
        equal("100 ч 00 мин 01 с", Statistics.duration(360001));
        LocalDate date = LocalDate.of(2026, 12, 9);
        equal(date, Statistics.start(date, Statistics.DAY));
        equal(LocalDate.of(2026, 12, 7), Statistics.start(date, Statistics.WEEK));
        equal(LocalDate.of(2026, 12, 1), Statistics.start(date, Statistics.MONTH));
        equal(LocalDate.of(2025, 12, 29), Statistics.start(LocalDate.of(2026, 1, 1), Statistics.WEEK));
        equal(LocalDate.of(2026, 12, 7), Statistics.start(LocalDate.of(2026, 12, 13), Statistics.WEEK));
        equal(LocalDate.of(2027, 1, 1), Statistics.next(LocalDate.of(2026, 12, 1), Statistics.MONTH, 1));
        long[] leap = Statistics.bounds(LocalDate.of(2024, 2, 29), Statistics.MONTH, ZoneId.of("UTC"));
        equal(29L * 86400000L, leap[1] - leap[0]);
        long[] spring = Statistics.bounds(LocalDate.of(2026, 3, 29), Statistics.DAY, ZoneId.of("Europe/Berlin"));
        equal(23L * 3600000L, spring[1] - spring[0]);
        long[] autumn = Statistics.bounds(LocalDate.of(2026, 10, 25), Statistics.DAY, ZoneId.of("Europe/Berlin"));
        equal(25L * 3600000L, autumn[1] - autumn[0]);
        long[] moscow = Statistics.bounds(date, Statistics.DAY, ZoneId.of("Europe/Moscow"));
        equal(86400000L, moscow[1] - moscow[0]);
        System.out.println("PASS: " + assertions + " statistics and calendar assertions");
    }
}
