package com.javajr.metrics;

import com.javajr.dto.ExecutionResponse;
import com.javajr.execution.ExecutionStore;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.stereotype.Component;

/** The one place that records what the execution engine does. */
@Component
public class ExecutionMetrics {

    public static final String EXECUTIONS = "javajr.executions";
    public static final String REJECTIONS = "javajr.rejections";
    public static final String ACTIVE = "javajr.executions.active";
    public static final String RUNNING = "javajr.executions.running";
    public static final String QUEUED = "javajr.executions.queued";
    public static final String SANDBOX_START = "javajr.sandbox.start";
    public static final String QUEUE_WAIT = "javajr.queue.wait";
    public static final String COMPILE = "javajr.compile";
    public static final String RUN = "javajr.run";

    private final MeterRegistry registry;
    private final Timer sandboxStart;
    private final Timer queueWait;
    private final Timer compile;
    private final Timer run;

    public ExecutionMetrics(MeterRegistry registry, ExecutionStore store) {
        this.registry = registry;
        this.sandboxStart = timer(SANDBOX_START, "Time to start a sandbox container");
        this.queueWait = timer(QUEUE_WAIT, "Time a run waited before it started");
        this.compile = timer(COMPILE, "Time spent compiling");
        this.run = timer(RUN, "Time spent running the program");
        Gauge.builder(ACTIVE, store, s -> s.activeIds().size())
                .description("Executions that have not finished yet")
                .register(registry);
    }

    private Timer timer(String name, String description) {
        return Timer.builder(name)
                .description(description)
                .publishPercentiles(0.5, 0.95)
                .distributionStatisticExpiry(Duration.ofHours(1))
                .register(registry);
    }

    /** Shows how many runs are executing and how many are waiting for a free slot. */
    public void bindPool(ThreadPoolExecutor pool) {
        Gauge.builder(RUNNING, pool, ThreadPoolExecutor::getActiveCount)
                .description("Executions currently being processed")
                .register(registry);
        Gauge.builder(QUEUED, pool, p -> p.getQueue().size())
                .description("Executions waiting for a free slot")
                .register(registry);
    }

    public void queueWait(long millis) {
        queueWait.record(Duration.ofMillis(millis));
    }

    public void sandboxStart(long millis) {
        sandboxStart.record(Duration.ofMillis(millis));
    }

    /** Called once per execution, when it has reached its final status. */
    public void finished(ExecutionResponse response) {
        registry.counter(EXECUTIONS, "status", response.status().name(), "mode", response.mode().name()).increment();
        if (response.compileTimeMs() > 0) {
            compile.record(Duration.ofMillis(response.compileTimeMs()));
        }
        if (response.runTimeMs() > 0) {
            run.record(Duration.ofMillis(response.runTimeMs()));
        }
    }

    /** reason is one of: rate_limited_execution, rate_limited_light, too_many_active, queue_full. */
    public void rejected(String reason) {
        registry.counter(REJECTIONS, "reason", reason).increment();
    }
}