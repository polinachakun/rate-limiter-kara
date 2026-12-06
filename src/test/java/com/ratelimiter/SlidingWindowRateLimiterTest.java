package com.ratelimiter;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

public class SlidingWindowRateLimiterTest {

    private final ManualClock clock = new ManualClock();

    @Test
    void allowsUpToMaxThenRejects() {
        RateLimiter rl = new SlidingWindowRateLimiter(3, Duration.ofSeconds(10), clock);

        assertTrue(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));
    }

    @Test
    void oldRequestsSlideOutOfTheWindow() {
        RateLimiter rl = new SlidingWindowRateLimiter(2, Duration.ofSeconds(10), clock);

        assertTrue(rl.tryAcquire("a"));        // t=0
        clock.advance(Duration.ofSeconds(6));
        assertTrue(rl.tryAcquire("a"));        // t=6
        assertFalse(rl.tryAcquire("a"));       // t=6, full

        clock.advance(Duration.ofSeconds(4));  // t=10: the t=0 request is exactly window old => gone
        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));       // t=6 and t=10 are still inside
    }

    @Test
    void windowIsTrulySlidingNotFixedBuckets() {
        // A fixed-window implementation lets 2*max through around a bucket boundary.
        RateLimiter rl = new SlidingWindowRateLimiter(2, Duration.ofSeconds(10), clock);

        clock.advance(Duration.ofSeconds(9));
        assertTrue(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("a"));
        clock.advance(Duration.ofSeconds(2));  // 2s later, still within 10s of both
        assertFalse(rl.tryAcquire("a"));
    }

    @Test
    void rejectedRequestsDoNotCount() {
        RateLimiter rl = new SlidingWindowRateLimiter(1, Duration.ofSeconds(10), clock);
        assertTrue(rl.tryAcquire("a"));        // t=0

        for (int i = 0; i < 5; i++) {
            clock.advance(Duration.ofSeconds(1));
            assertFalse(rl.tryAcquire("a"));   // t=1..5 rejected, must not extend the penalty
        }
        clock.advance(Duration.ofSeconds(5));  // t=10
        assertTrue(rl.tryAcquire("a"));
    }

    @Test
    void clientsAreIsolated() {
        RateLimiter rl = new SlidingWindowRateLimiter(1, Duration.ofSeconds(10), clock);

        assertTrue(rl.tryAcquire("a"));
        assertFalse(rl.tryAcquire("a"));
        assertTrue(rl.tryAcquire("b"));
    }

    @Test
    void concurrentCallsOnOneClientNeverExceedMax() throws Exception {
        int max = 100;
        RateLimiter rl = new SlidingWindowRateLimiter(max, Duration.ofSeconds(60), clock);

        AtomicInteger allowed = new AtomicInteger();
        TokenBucketRateLimiterTest.runConcurrently(16, () -> {
            for (int i = 0; i < 50; i++) {
                if (rl.tryAcquire("hot")) allowed.incrementAndGet();
            }
        });

        assertEquals(max, allowed.get());
    }
}
