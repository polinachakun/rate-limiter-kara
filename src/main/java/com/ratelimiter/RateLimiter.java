package com.ratelimiter;

public interface RateLimiter {

    /**
     * Try to admit one request for the given client.
     *
     * @return true if the request is allowed, false if the client is over its limit.
     *         Must be thread-safe. Must not block.
     */
    boolean tryAcquire(String clientId);
}
