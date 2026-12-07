package com.timesteal.smp.time;

import java.util.Locale;

/**
 * Canonical time rendering. Internal time is always seconds.
 */
public final class TimeFormatter {

    private TimeFormatter() {
    }

    /** {@code 01d 14h 22m 09s} */
    public static String format(long seconds) {
        long safe = Math.max(0L, seconds);
        long days = safe / 86_400L;
        long hours = (safe % 86_400L) / 3_600L;
        long minutes = (safe % 3_600L) / 60L;
        long secs = safe % 60L;
        return String.format(Locale.ROOT, "%02dd %02dh %02dm %02ds", days, hours, minutes, secs);
    }

    /** Compact nametag form: {@code 1d 14h} / {@code 4h 09m} / {@code 22m 09s}. */
    public static String formatShort(long seconds) {
        long safe = Math.max(0L, seconds);
        long days = safe / 86_400L;
        long hours = (safe % 86_400L) / 3_600L;
        long minutes = (safe % 3_600L) / 60L;
        long secs = safe % 60L;
        if (days > 0) {
            return String.format(Locale.ROOT, "%dd %02dh", days, hours);
        }
        if (hours > 0) {
            return String.format(Locale.ROOT, "%dh %02dm", hours, minutes);
        }
        return String.format(Locale.ROOT, "%dm %02ds", minutes, secs);
    }

    /** Banner-friendly hours, e.g. {@code 6h 30m}. */
    public static String formatHoursMinutes(long seconds) {
        long safe = Math.max(0L, seconds);
        long hours = safe / 3_600L;
        long minutes = (safe % 3_600L) / 60L;
        if (hours > 0) {
            return hours + "h " + String.format(Locale.ROOT, "%02dm", minutes);
        }
        long secs = safe % 60L;
        return minutes + "m " + String.format(Locale.ROOT, "%02ds", secs);
    }

    public static int percent(long current, long target) {
        if (target <= 0) {
            return 100;
        }
        return (int) Math.max(0L, Math.min(100L, current * 100L / target));
    }

    /** Ten-segment progress bar: {@code ▰▰▰▱▱▱▱▱▱▱}. */
    public static String progressBar(int percent) {
        int filled = Math.max(0, Math.min(10, percent / 10));
        StringBuilder builder = new StringBuilder(10);
        for (int index = 0; index < 10; index++) {
            builder.append(index < filled ? '▰' : '▱');
        }
        return builder.toString();
    }

    /** MiniMessage color tag for the HUD thresholds. */
    public static String colorTag(long seconds,
                                  long yellowUnderSeconds,
                                  long flashUnderSeconds,
                                  boolean flashPhase) {
        if (seconds > yellowUnderSeconds) {
            return "<green>";
        }
        if (seconds >= flashUnderSeconds) {
            return "<yellow>";
        }
        return flashPhase ? "<red>" : "<dark_red>";
    }
}
