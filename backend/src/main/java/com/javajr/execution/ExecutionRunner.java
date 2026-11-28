package com.javajr.execution;

import com.javajr.config.ExecutionProperties;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.DiagnosticsService;
import com.javajr.diagnostics.ErrorExplainer;
import com.javajr.diagnostics.Severity;
import com.javajr.diagnostics.StackTraceParser;
import com.javajr.metrics.ExecutionMetrics;
import com.javajr.sandbox.DockerCommands;
import com.javajr.sandbox.ExecResult;
import com.javajr.sandbox.OutputSink;
import com.javajr.sandbox.Sandbox;
import com.javajr.sandbox.SandboxException;
import com.javajr.sandbox.SandboxService;
import com.javajr.sandbox.StreamType;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import com.javajr.sandbox.ProgramInput;
import java.time.Duration;

/** The pipeline for one execution: sandbox -> write source -> compile -> run -> classify -> clean up. */
@Component
public class ExecutionRunner {

    private static final Logger log = LoggerFactory.getLogger(ExecutionRunner.class);

    private static final String SANDBOX_UNAVAILABLE =
            "The execution environment is not available right now. Please try again shortly.";
    private static final String STOPPED_TEXT = "\nProgram stopped by user.\n\nProcess terminated.\n";
    private static final int COMPILE_OUTPUT_LIMIT = 64 * 1024;

    private final SandboxService sandboxService;
    private final ActiveSandboxes active;
    private final ExecutionProperties props;
    private final DiagnosticsService diagnosticsService;
    private final ExecutionMetrics metrics;

    public ExecutionRunner(SandboxService sandboxService, ActiveSandboxes active, ExecutionProperties props,
                           DiagnosticsService diagnosticsService, ExecutionMetrics metrics) {
        this.sandboxService = sandboxService;
        this.active = active;
        this.props = props;
        this.diagnosticsService = diagnosticsService;
        this.metrics = metrics;
    }

    public void run(ExecutionRecord record, String code, SourceInfo info) {
        MDC.put("execution_id", record.id());
        metrics.queueWait(record.ageMillis()); // at this moment, the age is the time spent waiting in the queue
        long startNanos = System.nanoTime();
        Sandbox sandbox = null;
        try {
            if (record.isCancelRequested()) {
                stopped(record);
                return;
            }

            // Debug runs start with the instant static analysis; the findings stay even if the sandbox fails.
            List<Diagnostic> staticFindings = staticFindingsFor(record, code);

            record.transitionTo(ExecutionStatus.COMPILING);
            record.append(EventType.SYSTEM, "Starting sandbox...\n");

            long sandboxStartNanos = System.nanoTime();
            sandbox = sandboxService.create(record.id());
            metrics.sandboxStart(elapsedMs(sandboxStartNanos));
            active.register(record.id(), sandbox);
            if (record.isCancelRequested()) {
                stopped(record);
                return;
            }

            if (!compile(record, sandbox, info, code, staticFindings)) {
                return;
            }
            if (record.mode() == ExecutionMode.COMPILE) {
                record.finish(ExecutionStatus.COMPLETED, "Compilation succeeded.", 0, "\nCompilation succeeded.\n");
                return;
            }
            execute(record, sandbox, info);
        } catch (SandboxException e) {
            log.error("sandbox failure", e);
            record.finish(ExecutionStatus.SANDBOX_ERROR, SANDBOX_UNAVAILABLE, null, "\n" + SANDBOX_UNAVAILABLE + "\n");
        } catch (RuntimeException e) {
            log.error("unexpected execution failure", e);
            systemError(record);
        } finally {
            active.unregister(record.id());
            if (sandbox != null) {
                sandbox.close();
            }
            if (!record.isTerminal()) {
                systemError(record);
            }
            metrics.finished(record.toResponse());
            log.info("execution finished status={} duration_ms={} source_size={}",
                    record.getStatus(), (System.nanoTime() - startNanos) / 1_000_000,
                    code.getBytes(StandardCharsets.UTF_8).length);
            MDC.remove("execution_id");
        }
    }

    private List<Diagnostic> staticFindingsFor(ExecutionRecord record, String code) {
        if (record.mode() != ExecutionMode.DEBUG) {
            return List.of();
        }
        try {
            List<Diagnostic> findings = diagnosticsService.analyze(code).diagnostics();
            if (!findings.isEmpty()) {
                record.setDiagnostics(findings);
            }
            return findings;
        } catch (RuntimeException e) {
            log.warn("static analysis failed", e);
            return List.of();
        }
    }

    /** Returns true when compilation succeeded and the run can continue. */
    private boolean compile(ExecutionRecord record, Sandbox sandbox, SourceInfo info, String code,
        List<Diagnostic> staticFindings) {
        record.append(EventType.SYSTEM, "$ javac " + info.fileName() + "\n");

        StringBuilder output = new StringBuilder();
        OutputSink sink = (stream, text) -> {
            synchronized (output) {
                if (output.length() < COMPILE_OUTPUT_LIMIT) {
                    output.append(text);
                }
            }
            return true;
        };

        long start = System.nanoTime();
        
        boolean lint = record.mode() == ExecutionMode.DEBUG;
        // One docker call both copies the source into the sandbox and compiles it.
        ExecResult result = sandbox.exec(
                DockerCommands.writeAndCompile(info.fileName(), lint, props.javacClassArchive()),
                code, sink, props.compileTimeout());
        record.setCompileMs(elapsedMs(start));

        if (record.isCancelRequested()) {
            stopped(record);
            return false;
        }
        if (result.timedOut()) {
            record.finish(ExecutionStatus.TIMEOUT, "Compilation took too long.", null, "\nCompilation timed out.\n");
            return false;
        }


        if (result.exitCode() == DockerCommands.WRITE_FAILED_EXIT) {
            throw new SandboxException("Could not copy the source into the sandbox");
        }


        String text;
        synchronized (output) {
            text = output.toString().replace(DockerCommands.WORKSPACE + "/", "");
        }
        if (!text.isBlank()) {
            record.append(EventType.COMPILE_OUTPUT, text.endsWith("\n") ? text : text + "\n");
        }

        List<Diagnostic> compilerDiagnostics = JavacOutputParser.parse(text);
        List<Diagnostic> merged = new ArrayList<>(compilerDiagnostics.stream().map(ErrorExplainer::enrich).toList());
        merged.addAll(staticFindings);
        merged.sort(Comparator.comparingInt(Diagnostic::line).thenComparingInt(Diagnostic::column));
        record.setDiagnostics(merged);

        if (result.exitCode() != 0) {
            long errors = compilerDiagnostics.stream().filter(d -> d.severity() == Severity.ERROR).count();
            String message = "Compilation failed with " + Math.max(errors, 1) + " error(s).";
            record.finish(ExecutionStatus.COMPILATION_ERROR, message, result.exitCode(), "\n" + message + "\n");
            return false;
        }
        record.transitionTo(ExecutionStatus.COMPILED);
        return true;
    }

    private void execute(ExecutionRecord record, Sandbox sandbox, SourceInfo info) {
        // A program that reads System.in gets a keyboard: whatever the user types is sent to it. Waiting for a
        // person takes longer than computing, so such a program also gets the longer interactive time limit.
        boolean interactive = info.readsInput();
        Duration timeout = interactive ? props.interactiveTimeout() : props.timeout();
        ProgramInput input = null;
        if (interactive) {
            input = new ProgramInput(props.maxInputBytes());
            record.setInput(input);
        }

        record.transitionTo(ExecutionStatus.RUNNING);
        record.append(EventType.SYSTEM, "$ java " + info.mainClass() + "\n");

        AtomicLong bytes = new AtomicLong();
        OutputSink sink = (stream, text) -> {
            long total = bytes.addAndGet(text.getBytes(StandardCharsets.UTF_8).length);
            if (total > props.maxOutputBytes()) {
                return false;
            }
            record.append(stream == StreamType.STDOUT ? EventType.STDOUT : EventType.STDERR, text);
            return true;
        };

        long start = System.nanoTime();
        List<String> command = DockerCommands.java(info.mainClass());
        ExecResult result = interactive
                ? sandbox.exec(command, input, sink, timeout)
                : sandbox.exec(command, sink, timeout);
        long runMs = elapsedMs(start);
        record.setRunMs(runMs);
        if (!record.isCancelRequested() && !result.timedOut() && !result.outputLimitExceeded()) {
            StackTraceParser.parse(record.stderrText(), info.fileName()).ifPresent(record::setRuntimeError);
        }

        if (record.isCancelRequested()) {
            stopped(record);
        } else if (result.timedOut()) {
            String message = "Time limit exceeded (" + timeout.toSeconds() + "s). The program was stopped.";
            record.finish(ExecutionStatus.TIMEOUT, message, null, "\n" + message + "\n");
        } else if (result.outputLimitExceeded()) {
            String message = "Output limit exceeded (" + props.maxOutputBytes() / 1024 + " KB). The program was stopped.";
            record.finish(ExecutionStatus.OUTPUT_LIMIT, message, null, "\n" + message + "\n");
        } else if (result.exitCode() == 0) {
            record.finish(ExecutionStatus.COMPLETED, "Process finished with exit code 0", 0, finishedText(0, runMs));
        } else if (result.exitCode() == 137 && sandbox.wasOomKilled()) {
            String message = "Memory limit exceeded (" + props.maxMemoryMb() + " MB). The program was stopped.";
            record.finish(ExecutionStatus.MEMORY_LIMIT, message, result.exitCode(), "\n" + message + "\n");
        } else {
            record.finish(ExecutionStatus.RUNTIME_ERROR, "Process finished with exit code " + result.exitCode(),
                    result.exitCode(), finishedText(result.exitCode(), runMs));
        }
    }

    private static void stopped(ExecutionRecord record) {
        record.finish(ExecutionStatus.CANCELLED, "Program stopped by user.", null, STOPPED_TEXT);
    }

    private static void systemError(ExecutionRecord record) {
        String message = "Something went wrong while running your program.";
        record.finish(ExecutionStatus.SYSTEM_ERROR, message, null, "\n" + message + "\n");
    }

    private static String finishedText(int exitCode, long runMs) {
        return "\nProcess finished with exit code " + exitCode + "\nExecution time: "
                + String.format(Locale.ROOT, "%.2f", runMs / 1000.0) + "s\n";
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}