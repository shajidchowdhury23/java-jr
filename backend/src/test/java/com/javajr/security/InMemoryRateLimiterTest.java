package com.javajr.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.LongSupplier;
import org.junit.jupiter.api.Test;

class InMemoryRateLimiterTest {

    private long now = 0;
    private final LongSupplier clock = () -> now;

    private static final long SECOND = 1_000_000_000L;

    @Test
    void allowsABurstThenBlocks() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(3, 1.0, clock);

        assertTrue(limiter.tryAcquire("a").allowed());
        assertTrue(limiter.tryAcquire("a").allowed());
        assertTrue(limiter.tryAcquire("a").allowed());

        RateDecision blocked = limiter.tryAcquire("a");
        assertFalse(blocked.allowed());
        assertEquals(1, blocked.retryAfterSeconds());
    }

    @Test
    void refillsOverTime() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(3, 1.0, clock);
        for (int i = 0; i < 3; i++) limiter.tryAcquire("a");

        now += 2 * SECOND;

        assertTrue(limiter.tryAcquire("a").allowed());
        assertTrue(limiter.tryAcquire("a").allowed());
        assertFalse(limiter.tryAcquire("a").allowed());
    }

    @Test
    void neverStoresMoreThanTheCapacity() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(3, 1.0, clock);
        limiter.tryAcquire("a");

        now += 3600 * SECOND;

        int allowed = 0;
        for (int i = 0; i < 10; i++) {
            if (limiter.tryAcquire("a").allowed()) allowed++;
        }
        assertEquals(3, allowed);
    }

    @Test
    void callersAreIndependent() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(1, 0.1, clock);

        assertTrue(limiter.tryAcquire("a").allowed());
        assertFalse(limiter.tryAcquire("a").allowed());
        assertTrue(limiter.tryAcquire("b").allowed());
    }

    @Test
    void retryAfterReflectsTheRefillRate() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(1, 0.1, clock);
        limiter.tryAcquire("a");

        assertEquals(10, limiter.tryAcquire("a").retryAfterSeconds());
    }
}