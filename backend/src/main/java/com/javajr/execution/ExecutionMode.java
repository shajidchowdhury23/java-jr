package com.javajr.execution;

public enum ExecutionMode {
    /** Compile, then run. */
    RUN,
    /** Compile only. */
    COMPILE,
    /** Compile with all lint warnings, then run, collecting diagnostics. */
    DEBUG
}