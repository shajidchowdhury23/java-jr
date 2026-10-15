package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.function.Consumer;

/** catch blocks with no statements and no comment. */
final class EmptyCatchRule implements AnalysisRule {

    @Override
    public void check(CompilationUnit unit, Consumer<Diagnostic> report) {
        for (CatchClause clause : unit.findAll(CatchClause.class)) {
            BlockStmt body = clause.getBody();
            if (body.getStatements().isEmpty() && body.getAllContainedComments().isEmpty()) {
                report.accept(Ast.finding(clause, Severity.WARNING, Confidence.HIGH, "empty-catch",
                        "Empty catch block hides errors",
                        "Errors caught here are silently ignored, which makes bugs very hard to find. At least print "
                                + "the error (for example e.printStackTrace();) or handle it properly."));
            }
        }
    }
}