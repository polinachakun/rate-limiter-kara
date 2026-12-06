package com.ratelimiter;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

public class SlidingWindowRateLimiter implements RateLimiter {

    private final int maxRequests;
    private final long windowNanos;
    private final LongSupplier nanoClock;
    private final Map<String, ArrayDeque<Long>> logs = new ConcurrentHashMap<>();

    public SlidingWindowRateLimiter(int maxRequests, Duration window, LongSupplier nanoClock) {
        if (maxRequests <= 0 || window.isZero() || window.isNegative()) throw new IllegalArgumentException();
        this.maxRequests = maxRequests;
        this.windowNanos = window.toNanos();
        this.nanoClock = nanoClock;
    }

    @Override
    public boolean tryAcquire(String clientId) {
        ArrayDeque<Long> log = logs.computeIfAbsent(clientId, id -> new ArrayDeque<>());
        synchronized (log) {
            long now = nanoClock.getAsLong();
            // evict timestamps outside (now - window, now]
            while (!log.isEmpty() && now - log.peekFirst() >= windowNanos) {
                log.pollFirst();
            }
            if (log.size() >= maxRequests) return false;   // rejected requests are NOT logged
            log.addLast(now);
            return true;
        }
    }
}
