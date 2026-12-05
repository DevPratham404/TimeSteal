package com.timesteal.smp.storage.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerTimeDataTest {

    @Test
    void concurrentAddAndRemovePreserveConservationInvariant() throws Exception {
        PlayerTimeData data = PlayerTimeData.newPlayer(UUID.randomUUID(), "Tester", 100_000L, 1_000L);

        int threads = 8;
        int opsPerThread = 5_000;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Callable<Long>> tasks = new ArrayList<>();

        for (int t = 0; t < threads; t++) {
            final boolean adder = (t % 2 == 0);
            tasks.add(() -> {
                long net = 0L;
                for (int i = 0; i < opsPerThread; i++) {
                    if (adder) {
                        data.addTime(10L);
                        net += 10L;
                    } else {
                        net -= data.removeTime(10L);
                    }
                }
                return net;
            });
        }

        List<Future<Long>> results = pool.invokeAll(tasks);
        pool.shutdown();

        long expectedNet = 0L;
        for (Future<Long> f : results) {
            expectedNet += f.get();
        }
        assertEquals(100_000L + expectedNet, data.timeSeconds());
        assertTrue(data.timeSeconds() >= 0L);
    }

    @Test
    void addTimeSaturatesAtLongMaxInsteadOfOverflowing() {
        PlayerTimeData data = PlayerTimeData.newPlayer(UUID.randomUUID(), "Overflow", Long.MAX_VALUE - 5L, 0L);
        long after = data.addTime(100L);
        assertEquals(Long.MAX_VALUE, after);
    }

    @Test
    void removeTimeNeverGoesNegative() {
        PlayerTimeData data = PlayerTimeData.newPlayer(UUID.randomUUID(), "Clamp", 50L, 0L);
        long removed = data.removeTime(200L);
        assertEquals(50L, removed);
        assertEquals(0L, data.timeSeconds());
    }
}
