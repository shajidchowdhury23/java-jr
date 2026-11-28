package com.javajr.execution;

import com.javajr.config.ExecutionProperties;
import com.javajr.config.SecurityProperties;
import com.javajr.exception.ApiException;
import com.javajr.metrics.ExecutionMetrics;
import com.javajr.service.SourceCodeValidator;
import jakarta.annotation.PreDestroy;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import com.javajr.sandbox.ProgramInput;

/** Admission control and lookup: validates, limits, queues, finds and stops executions. */
@Service
public class ExecutionService {

    private static final String ANONYMOUS = "anonymous";

    private final SourceCodeValidator validator;
    private final ExecutionStore store;
    private final ExecutionRunner runner;
    private final ActiveSandboxes active;
    private final SecurityProperties security;
    private final ExecutionMetrics metrics;
    private final ThreadPoolExecutor pool;
    private final Object admission = new Object();

    public ExecutionService(ExecutionProperties props, SecurityProperties security, SourceCodeValidator validator,
                            ExecutionStore store, ExecutionRunner runner, ActiveSandboxes active,
                            ExecutionMetrics metrics) {
        this.validator = validator;
        this.store = store;
        this.runner = runner;
        this.active = active;
        this.security = security;
        this.metrics = metrics;
        this.pool = new ThreadPoolExecutor(
                props.maxConcurrentExecutions(), props.maxConcurrentExecutions(),
                0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(props.maxQueuedJobs()),
                Thread.ofPlatform().name("exec-", 0).daemon().factory());
        metrics.bindPool(pool);
    }

    public ExecutionRecord submit(String code, ExecutionMode mode) {
        return submit(code, mode, ANONYMOUS);
    }

    /** owner identifies the caller, so one visitor cannot occupy every slot. */
    public ExecutionRecord submit(String code, ExecutionMode mode, String owner) {
        validator.validate(code);
        SourceInfo info = SourceAnalyzer.analyze(code);

        ExecutionRecord record = new ExecutionRecord(UUID.randomUUID().toString().replace("-", ""), mode, owner);
        synchronized (admission) {
            long running = store.activeCountFor(owner);
            if (running >= security.maxActiveExecutionsPerClient()) {
                metrics.rejected("too_many_active");
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ACTIVE_EXECUTIONS",
                        "You already have " + running + " programs running. Stop one or wait for it to finish.");
            }
            store.put(record);
        }

        try {
            pool.execute(() -> runner.run(record, code, info));
        } catch (RejectedExecutionException e) {
            store.remove(record.id());
            metrics.rejected("queue_full");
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


    /** Sends typed text and/or the end of the input to a running program that reads System.in. */
    public void sendInput(String id, String text, boolean endOfInput) {
        ExecutionRecord record = get(id);
        ProgramInput input = record.input();
        if (input == null || record.isTerminal()) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_ACCEPTING_INPUT",
                    "This program is not waiting for input.");
        }
        if (text != null && !text.isEmpty()) {
            switch (input.write(text)) {
                case CLOSED -> throw new ApiException(HttpStatus.CONFLICT, "NOT_ACCEPTING_INPUT",
                        "This program is no longer accepting input.");
                case LIMIT_EXCEEDED -> throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "INPUT_LIMIT",
                        "This program has received the most input a run may take.");
                case ACCEPTED -> record.append(EventType.STDIN, text);
            }
        }
        if (endOfInput) {
            input.end();
            record.append(EventType.SYSTEM, "[end of input]\n");
        }
    }


    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
        active.killAll();
    }
}