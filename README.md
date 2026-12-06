# rate-limiter-kara

Practice for the **Algorithm Task (60 min)** live-coding round: algorithmic problem
with a focus on **multithreading, concurrency and distributed systems**. The goal is
*as-close-to-working-code-as-possible by the end*. Coding is the main thing.

Java 17, Maven, JUnit 5 (same setup as `ledger-kata`).

    mvn test                 # your work: starts RED
    ./verify-solution.sh     # sanity check: tests against the reference solution (GREEN)

> Don't open `solution/` until you are done or the timer is out.

## Problem

Design and implement an in-memory **per-client rate limiter** for an API gateway.

    interface RateLimiter { boolean tryAcquire(String clientId); }

Implement two strategies:

1. **Token bucket** - `TokenBucketRateLimiter(capacity, refillPerSecond, clock)`
   - each client has its own bucket, starts full, holds at most `capacity` tokens
   - refills continuously (fractional tokens count), a request costs 1 token
2. **Sliding window log** - `SlidingWindowRateLimiter(maxRequests, window, clock)`
   - at most `maxRequests` *allowed* requests in any window of length `window`
   - rejected requests don't count

Constraints:
- called from many threads at once, **must be thread-safe and must not block**
- many clients, one hot client must not slow down the others
- time is injected (`LongSupplier` nanoseconds) so it is testable. Never call `System.nanoTime()` directly inside the logic

## 60-minute plan

| Time | What |
|---|---|
| 0-5   | Clarify requirements (questions below), say the API out loud |
| 5-10  | Pick the data structure per client, sketch the concurrency story |
| 10-35 | Token bucket: working + thread-safe |
| 35-50 | Sliding window log |
| 50-60 | Talk through trade-offs, memory, distributed version |

## Questions to ask the interviewer

- Reject or queue/block when over the limit? (here: reject, non-blocking)
- Is a request's cost always 1? Per-client or per-endpoint limits too?
- Burst allowed? (token bucket: yes, up to capacity)
- How many clients? Do they ever go away? (memory!)
- Single JVM or many instances? Strict or approximate accuracy?
- Which clock, and can it go backwards? (monotonic `nanoTime`, not wall clock)

## What to be ready to discuss

- **Race:** two threads read "1 token left", both take it. Where does the lock go - global, per client, or CAS? Why per client?
- **Lazy refill:** no background thread; compute tokens from elapsed time on each call
- **Floating point vs integer:** fractional refill is lost if you round on every call
- **Token bucket vs sliding window:** burst behavior, O(1) memory vs O(limit) per client, boundary spike of fixed window
- **Sliding window counter** (two fixed buckets + weighting): approximate, O(1) memory
- **Memory leak:** a bucket per client forever. Eviction: idle TTL, `Caffeine` cache, periodic sweep
- **Lock-free variant:** pack `(tokens, timestamp)` into one `AtomicLong` / `AtomicReference` + CAS loop, trade-offs vs `synchronized`
- **Distributed:** shared state in Redis (Lua script / `INCR`+`EXPIRE`), local token leases + periodic sync, consistent hashing of clients to nodes, what happens when Redis is down (fail open vs fail closed), clock skew between nodes

## Follow-ups if you finish early

1. Idle-client eviction (add a test with the fake clock)
2. `tryAcquire(clientId, permits)`
3. Replace `synchronized` with a CAS loop, keep the tests green
4. Sliding window counter, compare accuracy with the log version
5. Per-client config (free vs paid tier)
