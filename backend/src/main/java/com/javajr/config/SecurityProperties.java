package com.javajr.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Abuse-prevention limits (all overridable by environment variables). */
@Validated
@ConfigurationProperties(prefix = "javajr.security")
public record SecurityProperties(
        @Positive int rateLimitExecutionsPerMinute,
        @Positive int rateLimitLightPerMinute,
        @Positive int maxActiveExecutionsPerClient,
        boolean trustForwardedHeaders,
        @Min(1024) int maxRequestBodyBytes) {
}