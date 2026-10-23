package com.javajr.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Limits and settings for the execution sandbox (all overridable by environment variables). */
@Validated
@ConfigurationProperties(prefix = "javajr.execution")
public record ExecutionProperties(
        @NotBlank String dockerBinary,
        @NotBlank String javaRuntimeImage,
        @Positive long timeoutMs,
        @Positive long compileTimeoutMs,
        @Positive int maxOutputBytes,
        @Min(256) int maxMemoryMb,
        @Positive double maxCpus,
        @Positive int maxPids,
        @Positive int maxConcurrentExecutions,
        @Positive int maxQueuedJobs,
        @Positive long retentionSeconds,
        /** Path of javac's class-data archive inside the sandbox image; blank switches it off. */
        String javacClassArchive) {

    public Duration timeout() {
        return Duration.ofMillis(timeoutMs);
    }

    public Duration compileTimeout() {
        return Duration.ofMillis(compileTimeoutMs);
    }
}