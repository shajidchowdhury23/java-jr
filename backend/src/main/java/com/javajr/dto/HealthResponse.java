package com.javajr.dto;

import java.time.Instant;

public record HealthResponse(String status, String service, String javaVersion, Instant timestamp) {
}