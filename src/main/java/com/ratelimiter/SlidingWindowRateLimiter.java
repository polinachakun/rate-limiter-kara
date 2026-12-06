package com.ratelimiter;

import java.time.Duration;
import java.util.function.LongSupplier;

/**
 * Per-client sliding window (log variant).
 *
 *  - at most {@code maxRequests} ALLOWED requests in any window of length {@code window}
 *  - rejected requests do NOT count towards the limit
 *  - a request made exactly {@code window} after an earlier one no longer sees it
 *    (window is half-open: (now - window, now])
 */
public class SlidingWindowRateLimiter implements RateLimiter {

    public SlidingWindowRateLimiter(int maxRequests, Duration window, LongSupplier nanoClock) {
        // TODO
    }

    @Override
    public boolean tryAcquire(String clientId) {
        // TODO
        throw new UnsupportedOperationException("not implemented");
    }
}
