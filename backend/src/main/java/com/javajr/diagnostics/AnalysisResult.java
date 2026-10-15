package com.javajr.diagnostics;

import java.util.List;

/** parsed is false when the code has syntax errors, so no analysis could be done. */
public record AnalysisResult(boolean parsed, List<Diagnostic> diagnostics) {

    public static AnalysisResult skipped() {
        return new AnalysisResult(false, List.of());
    }
}