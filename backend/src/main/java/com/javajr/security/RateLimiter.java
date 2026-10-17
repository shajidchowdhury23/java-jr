package com.javajr.security;

/** Decides whether a caller may proceed. In memory today; a Redis version can replace it when scaling out. */
public interface RateLimiter {

    RateDecision tryAcquire(String key);
}