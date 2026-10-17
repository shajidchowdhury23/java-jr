package com.javajr.dto;

import java.util.Map;

public record MetricsSummary(
        Executions executions,
        Now now,
        Map<String, Long> rejections,
        Map<String, TimerStats> timings) {

    /** successRate is completed runs divided by all finished runs (stopped runs included); absent before the first run. */
    public record Executions(long total, Map<String, Long> byStatus, Double successRate) {
    }

    public record Now(long active, long running, long queued) {
    }

    public record TimerStats(long count, double meanMs, double p50Ms, double p95Ms, double maxMs) {
    }
}