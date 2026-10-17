package com.javajr.security;

public record RateDecision(boolean allowed, long retryAfterSeconds) {

    public static RateDecision allow() {
        return new RateDecision(true, 0);
    }

    public static RateDecision deny(long retryAfterSeconds) {
        return new RateDecision(false, retryAfterSeconds);
    }
}