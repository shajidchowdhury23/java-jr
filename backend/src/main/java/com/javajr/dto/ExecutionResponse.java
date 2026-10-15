package com.javajr.dto;

import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.RuntimeError;
import com.javajr.execution.ExecutionMode;
import com.javajr.execution.ExecutionStatus;
import java.time.Instant;
import java.util.List;

public record ExecutionResponse(
        String executionId,
        ExecutionMode mode,
        ExecutionStatus status,
        boolean finished,
        String message,
        Integer exitCode,
        String stdout,
        String stderr,
        String compilerOutput,
        List<Diagnostic> diagnostics,
        long compileTimeMs,
        long runTimeMs,
        long totalTimeMs,
        Instant createdAt,
        RuntimeError runtimeError) {
}