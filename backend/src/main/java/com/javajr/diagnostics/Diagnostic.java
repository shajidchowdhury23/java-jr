package com.javajr.diagnostics;

/** One problem found in the source (from the compiler now; static analysis joins in Phase 3). */
public record Diagnostic(int line, int column, Severity severity, String message, String detail) {
}