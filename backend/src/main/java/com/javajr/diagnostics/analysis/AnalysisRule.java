package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.javajr.diagnostics.Diagnostic;
import java.util.function.Consumer;

/** One small, independent check over the parsed code. */
interface AnalysisRule {

    void check(CompilationUnit unit, Consumer<Diagnostic> report);
}