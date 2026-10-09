package com.javajr.execution;

import com.javajr.config.ExecutionProperties;
import com.javajr.exception.ApiException;
import com.javajr.service.SourceCodeValidator;
import jakarta.annotation.PreDestroy;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Admission control and lookup: validates, queues, finds and stops executions. */
@Service
public class ExecutionService {

    private final SourceCodeValidator validator;
    private final ExecutionStore store;
    private final ExecutionRunner runner;
    private final ActiveSandboxes active;
    private final ThreadPoolExecutor pool;

    public ExecutionService(ExecutionProperties props, SourceCodeValidator validator, ExecutionStore store,
                            ExecutionRunner runner, ActiveSandboxes active) {
        this.validator = validator;
        this.store = store;
        this.runner = runner;
        this.active = active;
        this.pool = new ThreadPoolExecutor(
                props.maxConcurrentExecutions(), props.maxConcurrentExecutions(),
                0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(props.maxQueuedJobs()),
                Thread.ofPlatform().name("exec-", 0).daemon().factory());
    }

    public ExecutionRecord submit(String code, ExecutionMode mode) {
        validator.validate(code);
        SourceInfo info = SourceAnalyzer.analyze(code);

        ExecutionRecord record = new ExecutionRecord(UUID.randomUUID().toString().replace("-", ""), mode);
        store.put(record);
        try {
            pool.execute(() -> runner.run(record, code, info));
        } catch (RejectedExecutionException e) {
            store.remove(record.id());
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "EXECUTION_QUEUE_FULL",
                    "The server is busy running other programs. Please try again in a moment.");
        }
        return record;
    }

    public ExecutionRecord get(String id) {
        return store.find(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "EXECUTION_NOT_FOUND", "Execution not found or expired."));
    }

    /** Idempotent. Kills the sandbox if one exists; cancels immediately if the run is still queued. */
    public ExecutionRecord stop(String id) {
        ExecutionRecord record = get(id);
        if (record.isTerminal()) {
            return record;
        }
        record.requestCancel();
        boolean killed = active.kill(id);
        if (!killed && record.getStatus() == ExecutionStatus.QUEUED) {
            record.finish(ExecutionStatus.CANCELLED, "Program stopped by user.", null,
                    "Program stopped by user.\n\nProcess terminated.\n");
        }
        return record;
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
        active.killAll();
    }
}