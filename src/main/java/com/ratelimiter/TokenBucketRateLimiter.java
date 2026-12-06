package com.ratelimiter;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

/**
 * Per-client token bucket.
 *
 *  - every client has its own bucket holding at most {@code capacity} tokens
 *  - a new client starts with a FULL bucket
 *  - tokens refill continuously at {@code refillPerSecond} (fractions count!)
 *  - tryAcquire consumes 1 token, or returns false if less than 1 is available
 */
public class TokenBucketRateLimiter implements RateLimiter {

    private final long capacity;
    private final double refillPerSecond;
    private final LongSupplier nanoClock;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    private static final class Bucket {
        private double tokens; //how many tokens are now
        private long lastRefillTime; //last time the bucket was refilled

        Bucket(double tokens, long lastRefillTime) {
            this.tokens = tokens;
            this.lastRefillTime = lastRefillTime;
        }
    }

    /** @param nanoClock monotonic time in nanoseconds (System::nanoTime in prod, fake in tests) */
    public TokenBucketRateLimiter(long capacity, double refillPerSecond, LongSupplier nanoClock) {
        this.capacity=capacity;
        this.refillPerSecond=refillPerSecond;
        this.nanoClock=nanoClock;
    }

    @Override
    public boolean tryAcquire(String clientId) {
        Bucket bucket=buckets.computeIfAbsent(clientId, id -> new Bucket(capacity, nanoClock.getAsLong()));
        synchronized(bucket){
            long now= nanoClock.getAsLong();
            long elapseNanos=now-bucket.lastRefillTime;
            if(elapseNanos>0){
                double refill=elapseNanos/1_000_000_000.0*refillPerSecond;
                bucket.tokens=Math.min(capacity, bucket.tokens)+refill;
                bucket.lastRefillTime=now;
            }
            if (bucket.tokens>=1){
                bucket.tokens-=1;
                return true;
            }
            return false;
        }

    }
}
