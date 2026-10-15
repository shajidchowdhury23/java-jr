package com.javajr.diagnostics;

public interface DiagnosticsService {

    /** Looks for likely mistakes without running the code. Never throws for bad input. */
    AnalysisResult analyze(String code);
}