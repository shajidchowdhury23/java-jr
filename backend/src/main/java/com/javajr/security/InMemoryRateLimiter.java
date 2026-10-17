package com.javajr.security;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * Token bucket per caller: a burst up to the capacity, then a steady refill.
 * Idle callers are forgotten after 15 minutes so memory stays bounded.
 */
public class InMemoryRateLimiter implements RateLimiter {

    private static final long IDLE_NANOS = TimeUnit.MINUTES.toNanos(15);
    private static final int PURGE_EVERY_CALLS = 1000;

    private static final class Bucket {
        double tokens;
        long lastRefill;
    }

    private final double capacity;
    private final double refillPerSecond;
    private final LongSupplier nanoClock;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong calls = new AtomicLong();

    public InMemoryRateLimiter(int capacity, double refillPerSecond, LongSupplier nanoClock) {
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.nanoClock = nanoClock;
    }

    public InMemoryRateLimiter(int capacity, double refillPerSecond) {
        this(capacity, refillPerSecond, System::nanoTime);
    }

    @Override
    public RateDecision tryAcquire(String key) {
        long now = nanoClock.getAsLong();
        if (calls.incrementAndGet() % PURGE_EVERY_CALLS == 0) {
            purge(now);
        }

        Bucket bucket = buckets.computeIfAbsent(key, k -> {
            Bucket created = new Bucket();
            created.tokens = capacity;
            created.lastRefill = now;
            return created;
        });

        synchronized (bucket) {
            double elapsedSeconds = (now - bucket.lastRefill) / 1_000_000_000.0;
            bucket.tokens = Math.min(capacity, bucket.tokens + elapsedSeconds * refillPerSecond);
            bucket.lastRefill = now;

            if (bucket.tokens >= 1) {
                bucket.tokens -= 1;
                return RateDecision.allow();
            }
            long wait = (long) Math.ceil((1 - bucket.tokens) / refillPerSecond);
            return RateDecision.deny(Math.max(1, wait));
        }
    }

    private void purge(long now) {
        buckets.entrySet().removeIf(entry -> {
            synchronized (entry.getValue()) {
                return now - entry.getValue().lastRefill > IDLE_NANOS;
            }
        });
    }
}