package com.timesteal.smp.time;

import org.junit.jupiter.api.Test;

import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeFormatterTest {

    @Test
    void negativeSecondsClampToZero() {
        assertEquals("00d 00h 00m 00s", TimeFormatter.format(-1L));
        assertEquals("00d 00h 00m 00s", TimeFormatter.format(Long.MIN_VALUE));
        assertEquals("0m 00s", TimeFormatter.formatShort(-500L));
        assertEquals("0m 00s", TimeFormatter.formatHoursMinutes(-500L));
    }

    @Test
    void propertyRandomDurationsAlwaysMatchCanonicalPatterns() {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 10_000; i++) {
            long seconds = rng.nextLong(0L, 365L * 86_400L);
            String full = TimeFormatter.format(seconds);
            assertTrue(full.matches("\\d{2,}d \\d{2}h \\d{2}m \\d{2}s"), "Unexpected format: " + full);

            String compact = TimeFormatter.formatShort(seconds);
            assertFalse(compact.isBlank());

            String hm = TimeFormatter.formatHoursMinutes(seconds);
            assertFalse(hm.isBlank());
        }
    }

    @Test
    void percentAndProgressBarAreBounded() {
        assertEquals(100, TimeFormatter.percent(50, 0));
        assertEquals(0, TimeFormatter.percent(-10, 100));
        assertEquals(100, TimeFormatter.percent(200, 100));
        assertEquals(10, TimeFormatter.progressBar(150).length());
        assertEquals(10, TimeFormatter.progressBar(-20).length());
    }
}
