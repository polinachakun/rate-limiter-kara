package com.ratelimiter;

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

    /** @param nanoClock monotonic time in nanoseconds (System::nanoTime in prod, fake in tests) */
    public TokenBucketRateLimiter(long capacity, double refillPerSecond, LongSupplier nanoClock) {
        // TODO
    }

    @Override
    public boolean tryAcquire(String clientId) {
        // TODO
        throw new UnsupportedOperationException("not implemented");
    }
}
