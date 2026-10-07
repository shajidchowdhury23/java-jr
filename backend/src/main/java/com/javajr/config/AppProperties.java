package com.javajr.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Central, validated application configuration (all values come from environment variables). */
@Validated
@ConfigurationProperties(prefix = "javajr")
public record AppProperties(
        @NotBlank String javaVersion,
        @Positive int maxSourceSizeBytes,
        @NotEmpty List<String> corsAllowedOrigins) {
}