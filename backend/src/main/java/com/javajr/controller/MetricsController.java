package com.javajr.controller;

import com.javajr.config.AdminProperties;
import com.javajr.dto.MetricsSummary;
import com.javajr.exception.ApiException;
import com.javajr.metrics.MetricsService;
import com.javajr.security.ClientIdentity;
import com.javajr.security.InMemoryRateLimiter;
import com.javajr.security.RateDecision;
import com.javajr.security.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Operational metrics. Switched off (404) unless METRICS_TOKEN is set; then every call needs the token. */
@RestController
@RequestMapping("/api/v1/metrics")
public class MetricsController {

    private final AdminProperties admin;
    private final MetricsService metrics;
    private final ClientIdentity clients;
    /** Only failed attempts use this up, so a caller with the right token is never slowed down. */
    private final RateLimiter failedAttempts = new InMemoryRateLimiter(5, 5 / 60.0);

    public MetricsController(AdminProperties admin, MetricsService metrics, ClientIdentity clients) {
        this.admin = admin;
        this.metrics = metrics;
        this.clients = clients;
    }

    @GetMapping
    @Operation(summary = "Execution counts and timings (needs the X-Admin-Token header)")
    public MetricsSummary summary(@RequestHeader(value = "X-Admin-Token", required = false) String token,
                                  HttpServletRequest http) {
        authorize(token, http);
        return metrics.summary();
    }

    @GetMapping("/prometheus")
    @Operation(summary = "The same metrics in Prometheus text format (needs the X-Admin-Token header)")
    public ResponseEntity<String> prometheus(@RequestHeader(value = "X-Admin-Token", required = false) String token,
                                             HttpServletRequest http) {
        authorize(token, http);
        return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(metrics.scrape());
    }

    private void authorize(String token, HttpServletRequest http) {
        if (!admin.metricsEnabled()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not Found");
        }
        // Constant-time comparison, so response timing reveals nothing about the token.
        if (token != null && MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8), admin.metricsToken().getBytes(StandardCharsets.UTF_8))) {
            return;
        }
        RateDecision decision = failedAttempts.tryAcquire(clients.of(http));
        if (!decision.allowed()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many failed attempts. Try again later.");
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Missing or invalid admin token.");
    }
}