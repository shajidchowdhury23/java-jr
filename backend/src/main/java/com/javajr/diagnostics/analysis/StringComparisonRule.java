package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.function.Consumer;

/** == or != with a text literal: it compares objects, not the text inside them. */
final class StringComparisonRule implements AnalysisRule {

    @Override
    public void check(CompilationUnit unit, Consumer<Diagnostic> report) {
        for (BinaryExpr expression : unit.findAll(BinaryExpr.class)) {
            BinaryExpr.Operator operator = expression.getOperator();
            if (operator != BinaryExpr.Operator.EQUALS && operator != BinaryExpr.Operator.NOT_EQUALS) {
                continue;
            }
            boolean hasLiteral = Ast.strip(expression.getLeft()) instanceof StringLiteralExpr
                    || Ast.strip(expression.getRight()) instanceof StringLiteralExpr;
            if (hasLiteral) {
                String symbol = operator == BinaryExpr.Operator.EQUALS ? "==" : "!=";
                report.accept(Ast.finding(expression, Severity.POTENTIAL_ISSUE, Confidence.HIGH, "string-equality",
                        "Text is compared with " + symbol + " instead of .equals()",
                        symbol + " checks whether two variables point to the same object, not whether the text is the "
                                + "same. Use a.equals(b) to compare text (and !a.equals(b) for \"not equal\")."));
            }
        }
    }
}