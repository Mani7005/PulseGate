package com.pulsegate.rail;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Railway time is always Indian Standard Time, whatever the server's own timezone is. */
public final class RailClock {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private RailClock() {
    }

    public static LocalDate today() {
        return LocalDate.now(IST);
    }

    public static Instant at(LocalDate date, LocalTime time) {
        return ZonedDateTime.of(date, time, IST).toInstant();
    }

    public static String day(LocalDate date) { return DAY.format(date); }
    public static String shortDay(LocalDate date) { return SHORT_DAY.format(date); }
    public static String time(LocalTime time) { return TIME.format(time); }
    public static String time(Instant instant) { return TIME.format(instant.atZone(IST)); }
    public static String stamp(Instant instant) { return STAMP.format(instant.atZone(IST)); }
    public static String shortDay(Instant instant) { return SHORT_DAY.format(instant.atZone(IST)); }
}
