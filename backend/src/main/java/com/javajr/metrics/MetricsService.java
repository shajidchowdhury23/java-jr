package com.javajr.metrics;

import com.javajr.dto.MetricsSummary;
import com.javajr.dto.MetricsSummary.Executions;
import com.javajr.dto.MetricsSummary.Now;
import com.javajr.dto.MetricsSummary.TimerStats;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

/** Turns the raw meters into the summary shown by the JSON endpoint. */
@Service
public class MetricsService {

    private final PrometheusMeterRegistry registry;

    public MetricsService(PrometheusMeterRegistry registry) {
        this.registry = registry;
    }

    public MetricsSummary summary() {
        Map<String, Long> byStatus = new TreeMap<>();
        long total = 0;
        for (Counter counter : registry.find(ExecutionMetrics.EXECUTIONS).counters()) {
            long count = (long) counter.count();
            byStatus.merge(counter.getId().getTag("status"), count, Long::sum);
            total += count;
        }
        Double successRate = total == 0 ? null : round(byStatus.getOrDefault("COMPLETED", 0L) / (double) total, 4);

        Map<String, Long> rejections = new TreeMap<>();
        for (Counter counter : registry.find(ExecutionMetrics.REJECTIONS).counters()) {
            rejections.merge(counter.getId().getTag("reason"), (long) counter.count(), Long::sum);
        }

        Map<String, TimerStats> timings = new LinkedHashMap<>();
        timings.put("sandboxStart", stats(ExecutionMetrics.SANDBOX_START));
        timings.put("queueWait", stats(ExecutionMetrics.QUEUE_WAIT));
        timings.put("compile", stats(ExecutionMetrics.COMPILE));
        timings.put("run", stats(ExecutionMetrics.RUN));

        return new MetricsSummary(
                new Executions(total, byStatus, successRate),
                new Now(gauge(ExecutionMetrics.ACTIVE), gauge(ExecutionMetrics.RUNNING), gauge(ExecutionMetrics.QUEUED)),
                rejections,
                timings);
    }

    /** The same metrics in Prometheus text format, including memory, threads and processor load. */
    public String scrape() {
        return registry.scrape();
    }

    private TimerStats stats(String name) {
        Timer timer = registry.find(name).timer();
        if (timer == null || timer.count() == 0) {
            return new TimerStats(0, 0, 0, 0, 0);
        }
        double p50 = 0;
        double p95 = 0;
        for (ValueAtPercentile point : timer.takeSnapshot().percentileValues()) {
            if (point.percentile() == 0.5) p50 = point.value(TimeUnit.MILLISECONDS);
            if (point.percentile() == 0.95) p95 = point.value(TimeUnit.MILLISECONDS);
        }
        return new TimerStats(timer.count(), round(timer.mean(TimeUnit.MILLISECONDS), 1),
                round(p50, 1), round(p95, 1), round(timer.max(TimeUnit.MILLISECONDS), 1));
    }

    private long gauge(String name) {
        Gauge gauge = registry.find(name).gauge();
        return gauge == null ? 0 : (long) gauge.value();
    }

    private static double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }
}