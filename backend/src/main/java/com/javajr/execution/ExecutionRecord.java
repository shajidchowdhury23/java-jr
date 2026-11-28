package com.javajr.execution;

import com.javajr.diagnostics.Diagnostic;
import com.javajr.dto.ExecutionResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.javajr.diagnostics.RuntimeError;
import com.javajr.sandbox.ProgramInput;
/**
 * The live state of one execution: its status, numbered events and results.
 * Thread-safe. Listeners are called while a lock is held, so they must never block.
 */
public final class ExecutionRecord {

    /** Returned by subscribe(); cancel() stops further callbacks. */
    public interface Subscription {
        void cancel();
    }

    private static final Logger log = LoggerFactory.getLogger(ExecutionRecord.class);

    private final String id;
    private final ExecutionMode mode;
    private final String owner;
    private final Instant createdAt = Instant.now();
    private final long createdNanos = System.nanoTime();
    private final Object lock = new Object();

    private ExecutionStatus status = ExecutionStatus.QUEUED;
    private final List<ExecutionEvent> events = new ArrayList<>();
    private final List<Consumer<ExecutionEvent>> listeners = new ArrayList<>();
    private final StringBuilder stdout = new StringBuilder();
    private final StringBuilder stderr = new StringBuilder();
    private final StringBuilder compilerOutput = new StringBuilder();
    private List<Diagnostic> diagnostics = List.of();
    private RuntimeError runtimeError;
    private Integer exitCode;
    private String message;
    private long compileMs;
    private long runMs;
    private long totalMs = -1;
    private Instant finishedAt;
    private long nextSeq = 1;
    private volatile boolean cancelRequested;
    private volatile ProgramInput input;

    public ExecutionRecord(String id, ExecutionMode mode) {
        this(id, mode, "anonymous");
    }

    public ExecutionRecord(String id, ExecutionMode mode, String owner) {
        this.id = id;
        this.mode = mode;
        this.owner = owner;
    }

    /** Who started this execution (a client address); used to limit simultaneous runs per visitor. */
    public String owner() {
        return owner;
    }

    /** Milliseconds since this execution was created (at the start of a run, this is its time in the queue). */
    public long ageMillis() {
        return (System.nanoTime() - createdNanos) / 1_000_000;
    }

    public String id() {
        return id;
    }

    public ExecutionMode mode() {
        return mode;
    }

    public boolean isCancelRequested() {
        return cancelRequested;
    }

    public void requestCancel() {
        cancelRequested = true;
    }

    /** The program's keyboard; only present for programs that read standard input. */
    public ProgramInput input() {
        return input;
    }

    public void setInput(ProgramInput input) {
        this.input = input;
    }


    public ExecutionStatus getStatus() {
        synchronized (lock) {
            return status;
        }
    }

    public boolean isTerminal() {
        return getStatus().isTerminal();
    }

    public Instant finishedAt() {
        synchronized (lock) {
            return finishedAt;
        }
    }

    public void append(EventType type, String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        synchronized (lock) {
            switch (type) {
                case STDOUT -> stdout.append(text);
                case STDERR -> stderr.append(text);
                case COMPILE_OUTPUT -> compilerOutput.append(text);
                default -> { }
            }
            publish(new ExecutionEvent(nextSeq++, type, text, null));
        }
    }

    /** Moves to the next status if the state machine allows it. Returns false otherwise (e.g. already finished). */
    public boolean transitionTo(ExecutionStatus next) {
        synchronized (lock) {
            if (!status.canTransitionTo(next)) {
                return false;
            }
            status = next;
            if (next.isTerminal()) {
                finishedAt = Instant.now();
                totalMs = (System.nanoTime() - createdNanos) / 1_000_000;
            }
            publish(new ExecutionEvent(nextSeq++, EventType.STATUS, null, next));
            return true;
        }
    }

    /** Ends the execution. The first terminal status wins; later attempts are ignored and return false. */
    public boolean finish(ExecutionStatus terminal, String message, Integer exitCode, String systemText) {
        if (!terminal.isTerminal()) {
            throw new IllegalArgumentException(terminal + " is not a terminal status");
        }
        synchronized (lock) {
            if (!status.canTransitionTo(terminal)) {
                return false;
            }
            this.message = message;
            this.exitCode = exitCode;
            append(EventType.SYSTEM, systemText);
            return transitionTo(terminal);
        }
    }

    public void setDiagnostics(List<Diagnostic> diagnostics) {
        synchronized (lock) {
            this.diagnostics = List.copyOf(diagnostics);
        }
    }

    public void setRuntimeError(RuntimeError runtimeError) {
        synchronized (lock) {
            this.runtimeError = runtimeError;
        }
    }

    public String stderrText() {
        synchronized (lock) {
            return stderr.toString();
        }
    }


    public void setCompileMs(long compileMs) {
        synchronized (lock) {
            this.compileMs = compileMs;
        }
    }

    public void setRunMs(long runMs) {
        synchronized (lock) {
            this.runMs = runMs;
        }
    }

    public List<ExecutionEvent> eventsAfter(long afterSeq) {
        synchronized (lock) {
            int from = (int) Math.min(Math.max(afterSeq, 0), events.size());
            return List.copyOf(events.subList(from, events.size()));
        }
    }

    /** Replays events after afterSeq, then delivers new ones live, with no gap in between. */
    public Subscription subscribe(long afterSeq, Consumer<ExecutionEvent> listener) {
        synchronized (lock) {
            for (ExecutionEvent event : events) {
                if (event.seq() > afterSeq) {
                    deliver(listener, event);
                }
            }
            listeners.add(listener);
        }
        return () -> {
            synchronized (lock) {
                listeners.remove(listener);
            }
        };
    }

    public ExecutionResponse toResponse() {
        synchronized (lock) {
            long total = totalMs >= 0 ? totalMs : (System.nanoTime() - createdNanos) / 1_000_000;
            return new ExecutionResponse(id, mode, status, status.isTerminal(), message, exitCode,
                    stdout.toString(), stderr.toString(), compilerOutput.toString(),
                    List.copyOf(diagnostics), compileMs, runMs, total, createdAt, runtimeError);
        }
    }

    private void publish(ExecutionEvent event) {
        events.add(event);
        for (Consumer<ExecutionEvent> listener : List.copyOf(listeners)) {
            deliver(listener, event);
        }
    }

    private static void deliver(Consumer<ExecutionEvent> listener, ExecutionEvent event) {
        try {
            listener.accept(event);
        } catch (RuntimeException e) {
            log.warn("execution listener failed", e);
        }
    }
}