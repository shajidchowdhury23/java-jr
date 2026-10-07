package com.javajr.controller;

import com.javajr.config.AppProperties;
import com.javajr.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final AppProperties properties;

    public HealthController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping
    @Operation(summary = "Liveness check")
    public HealthResponse health() {
        return new HealthResponse("UP", "java-jr", properties.javaVersion(), Instant.now());
    }
}