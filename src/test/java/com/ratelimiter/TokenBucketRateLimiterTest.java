package com.ratelimiter;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

public class TokenBucketRateLimiterTest {

    private final ManualClock clock = new ManualClock();

    @Test
    void allowsBurstUpToCapacityThenRejects() {
        RateLimiter rl = new TokenBucketRateLimiter(3, 1.0, clock);

        assertTrue(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));
    }

    @Test
    void refillsOverTime() {
        RateLimiter rl = new TokenBucketRateLimiter(2, 1.0, clock); // 1 token / sec
        assertTrue(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));

        clock.advance(Duration.ofSeconds(1));
        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));
    }

    @Test
    void fractionalRefillIsAccumulatedNotLost() {
        RateLimiter rl = new TokenBucketRateLimiter(1, 1.0, clock);
        assertTrue(rl.tryAcquire("a"));

        clock.advance(Duration.ofMillis(600));
        assertFalse(rl.tryAcquire("a"));   // 0.6 token
        clock.advance(Duration.ofMillis(600));
        assertTrue(rl.tryAcquire("a"));    // 1.2 tokens: the first 0.6 must not be thrown away
    }

    @Test
    void neverRefillsAboveCapacity() {
        RateLimiter rl = new TokenBucketRateLimiter(2, 1.0, clock);
        clock.advance(Duration.ofHours(1));

        assertTrue(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));
    }

    @Test
    void clientsAreIsolated() {
        RateLimiter rl = new TokenBucketRateLimiter(1, 1.0, clock);

        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("b"));   // b has its own bucket
    }

    @Test
    void rejectedRequestsDoNotConsumeOrDelayRefill() {
        RateLimiter rl = new TokenBucketRateLimiter(1, 1.0, clock);
        assertTrue(rl.tryAcquire("a"));

        for (int i = 0; i < 10; i++) {
            clock.advance(Duration.ofMillis(90));
            assertFalse(rl.tryAcquire("a"));  // hammering must not reset the refill timer
        }
        clock.advance(Duration.ofMillis(150)); // 1.05s total since the first acquire (not exactly 1.0s: avoids float-rounding flakiness)
        assertTrue(rl.tryAcquire("a"));
    }

    @Test
    void concurrentCallsOnOneClientNeverExceedCapacity() throws Exception {
        int capacity = 100;
        RateLimiter rl = new TokenBucketRateLimiter(capacity, 1.0, clock); // clock frozen => no refill
        int threads = 16, perThread = 50;

        AtomicInteger allowed = new AtomicInteger();
        runConcurrently(threads, () -> {
            for (int i = 0; i < perThread; i++) {
                if (rl.tryAcquire("hot")) allowed.incrementAndGet();
            }
        });

        assertEquals(capacity, allowed.get());   // exactly, not "about"
    }

    @Test
    void concurrentCallsOnManyClientsAreIndependent() throws Exception {
        int capacity = 5, clients = 50;
        RateLimiter rl = new TokenBucketRateLimiter(capacity, 1.0, clock);

        ConcurrentHashMap<String, AtomicInteger> allowed = new ConcurrentHashMap<>();
        runConcurrently(8, () -> {
            for (int round = 0; round < 10; round++) {
                for (int c = 0; c < clients; c++) {
                    String id = "client-" + c;
                    if (rl.tryAcquire(id)) allowed.computeIfAbsent(id, k -> new AtomicInteger()).incrementAndGet();
                }
            }
        });

        assertEquals(clients, allowed.size());
        allowed.values().forEach(v -> assertEquals(capacity, v.get()));
    }

    static void runConcurrently(int threads, Runnable task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            fs.add(pool.submit(() -> {
                start.await();
                task.run();
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : fs) f.get(10, TimeUnit.SECONDS);
        pool.shutdownNow();
    }
}
