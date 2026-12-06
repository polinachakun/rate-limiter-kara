package com.ratelimiter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

public class TokenBucketRateLimiter implements RateLimiter {

    private static final double NANOS_PER_SEC = 1_000_000_000.0;

    private final long capacity;
    private final double refillPerNano;
    private final LongSupplier nanoClock;
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public TokenBucketRateLimiter(long capacity, double refillPerSecond, LongSupplier nanoClock) {
        if (capacity <= 0 || refillPerSecond <= 0) throw new IllegalArgumentException();
        this.capacity = capacity;
        this.refillPerNano = refillPerSecond / NANOS_PER_SEC;
        this.nanoClock = nanoClock;
    }

    @Override
    public boolean tryAcquire(String clientId) {
        // computeIfAbsent is atomic => exactly one Bucket per client.
        Bucket b = buckets.computeIfAbsent(clientId, id -> new Bucket(capacity, nanoClock.getAsLong()));
        return b.tryTake(nanoClock.getAsLong());
    }

    /** Lock per client: different clients never contend with each other. */
    private final class Bucket {
        private double tokens;
        private long lastRefill;

        Bucket(double tokens, long now) {
            this.tokens = tokens;
            this.lastRefill = now;
        }

        synchronized boolean tryTake(long now) {
            long elapsed = Math.max(0, now - lastRefill);   // clock must never go backwards
            tokens = Math.min(capacity, tokens + elapsed * refillPerNano);
            lastRefill = now;                                // always advance, accumulate fractions
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return true;
            }
            return false;
        }
    }
}
