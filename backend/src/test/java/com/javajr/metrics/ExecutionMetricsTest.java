package com.javajr.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.dto.ExecutionResponse;
import com.javajr.dto.MetricsSummary;
import com.javajr.execution.ExecutionMode;
import com.javajr.execution.ExecutionRecord;
import com.javajr.execution.ExecutionStatus;
import com.javajr.execution.ExecutionStore;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExecutionMetricsTest {

    private final PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
    private final ExecutionStore store = new ExecutionStore();
    private final ExecutionMetrics metrics = new ExecutionMetrics(registry, store);
    private final MetricsService service = new MetricsService(registry);

    private static ExecutionResponse response(ExecutionStatus status, long compileMs, long runMs) {
        return new ExecutionResponse("id", ExecutionMode.RUN, status, true, null, null, "", "", "",
                List.of(), compileMs, runMs, compileMs + runMs, Instant.now(), null);
    }

    @Test
    void countsFinishedExecutionsByStatusAndComputesTheSuccessRate() {
        metrics.finished(response(ExecutionStatus.COMPLETED, 0, 0));
        metrics.finished(response(ExecutionStatus.COMPLETED, 0, 0));
        metrics.finished(response(ExecutionStatus.COMPILATION_ERROR, 0, 0));
        metrics.finished(response(ExecutionStatus.TIMEOUT, 0, 0));

        MetricsSummary summary = service.summary();

        assertEquals(4, summary.executions().total());
        assertEquals(2L, summary.executions().byStatus().get("COMPLETED"));
        assertEquals(1L, summary.executions().byStatus().get("TIMEOUT"));
        assertEquals(0.5, summary.executions().successRate(), 1e-9);
    }

    @Test
    void recordsTimings() {
        metrics.finished(response(ExecutionStatus.COMPLETED, 800, 400));
        metrics.finished(response(ExecutionStatus.COMPLETED, 1200, 600));
        metrics.sandboxStart(3000);
        metrics.queueWait(50);

        MetricsSummary summary = service.summary();

        assertEquals(2, summary.timings().get("compile").count());
        assertEquals(1000.0, summary.timings().get("compile").meanMs(), 1.0);
        assertEquals(500.0, summary.timings().get("run").meanMs(), 1.0);
        assertEquals(1, summary.timings().get("sandboxStart").count());
        assertEquals(3000.0, summary.timings().get("sandboxStart").meanMs(), 1.0);
        assertTrue(summary.timings().get("sandboxStart").p95Ms() > 0);
        assertEquals(1, summary.timings().get("queueWait").count());
    }

    @Test
    void skipsTimingsThatDidNotHappen() {
        metrics.finished(response(ExecutionStatus.COMPILATION_ERROR, 700, 0));

        MetricsSummary summary = service.summary();

        assertEquals(1, summary.timings().get("compile").count());
        assertEquals(0, summary.timings().get("run").count());
    }

    @Test
    void countsRejectionsByReason() {
        metrics.rejected("queue_full");
        metrics.rejected("queue_full");
        metrics.rejected("too_many_active");

        MetricsSummary summary = service.summary();

        assertEquals(2L, summary.rejections().get("queue_full"));
        assertEquals(1L, summary.rejections().get("too_many_active"));
    }

    @Test
    void reportsZerosBeforeAnyActivity() {
        MetricsSummary summary = service.summary();

        assertEquals(0, summary.executions().total());
        assertNull(summary.executions().successRate());
        assertEquals(0, summary.timings().get("run").count());
        assertEquals(0, summary.now().active());
    }

    @Test
    void theActiveGaugeFollowsTheStore() {
        store.put(new ExecutionRecord("a", ExecutionMode.RUN));
        ExecutionRecord done = new ExecutionRecord("b", ExecutionMode.RUN);
        done.finish(ExecutionStatus.CANCELLED, "stopped", null, "stopped\n");
        store.put(done);

        assertEquals(1, service.summary().now().active());
    }

    @Test
    void prometheusTextContainsOurMetrics() {
        metrics.finished(response(ExecutionStatus.COMPLETED, 100, 100));

        String text = service.scrape();

        assertTrue(text.contains("javajr_executions_total"), text);
        assertTrue(text.contains("javajr_executions_active"), text);
    }
}