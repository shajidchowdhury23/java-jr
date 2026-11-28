package com.javajr.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javajr.config.SecurityProperties;
import com.javajr.metrics.ExecutionMetrics;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Limits how often one caller may run code (strict) or format/analyze it (looser). Answers 429 when exceeded. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final Pattern EXECUTION_PATH = Pattern.compile("^/api/v1/(execute|debug|compile)$");
    private static final Pattern LIGHT_PATH =
            Pattern.compile("^/api/v1/(format|diagnostics|executions/[A-Za-z0-9]+/input)$");

    private final ClientIdentity clients;
    private final ObjectMapper mapper;
    private final ExecutionMetrics metrics;
    private final RateLimiter executionLimiter;
    private final RateLimiter lightLimiter;

    public RateLimitFilter(SecurityProperties properties, ClientIdentity clients, ObjectMapper mapper,
                           ExecutionMetrics metrics) {
        this.clients = clients;
        this.mapper = mapper;
        this.metrics = metrics;
        int perMinute = properties.rateLimitExecutionsPerMinute();
        int lightPerMinute = properties.rateLimitLightPerMinute();
        this.executionLimiter = new InMemoryRateLimiter(Math.max(3, perMinute / 4), perMinute / 60.0);
        this.lightLimiter = new InMemoryRateLimiter(Math.max(10, lightPerMinute / 4), lightPerMinute / 60.0);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return !EXECUTION_PATH.matcher(path).matches() && !LIGHT_PATH.matcher(path).matches();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean execution = EXECUTION_PATH.matcher(request.getRequestURI()).matches();
        RateLimiter limiter = execution ? executionLimiter : lightLimiter;
        String client = clients.of(request);

        RateDecision decision = limiter.tryAcquire(client);
        if (decision.allowed()) {
            chain.doFilter(request, response);
            return;
        }

        metrics.rejected(execution ? "rate_limited_execution" : "rate_limited_light");
        log.warn("rate limited client={} path={} retry_after_s={}", client, request.getRequestURI(), decision.retryAfterSeconds());
        response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
        ErrorResponses.write(response, mapper, HttpStatus.TOO_MANY_REQUESTS.value(), "RATE_LIMITED",
                "Too many requests. Please wait " + decision.retryAfterSeconds() + " seconds and try again.");
    }
}