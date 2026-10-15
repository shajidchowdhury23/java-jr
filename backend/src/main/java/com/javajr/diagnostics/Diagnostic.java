package com.javajr.diagnostics;

/**
 * One problem found in the source.
 * explanation is a beginner-friendly hint; rule and confidence are set for static-analysis findings.
 */
public record Diagnostic(
        int line,
        int column,
        Severity severity,
        String message,
        String detail,
        String explanation,
        String rule,
        Confidence confidence) {

    /** Compiler diagnostics have no rule id or confidence. */
    public Diagnostic(int line, int column, Severity severity, String message, String detail, String explanation) {
        this(line, column, severity, message, detail, explanation, null, null);
    }

    public Diagnostic withExplanation(String text) {
        return new Diagnostic(line, column, severity, message, detail, text, rule, confidence);
    }
}