package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.BooleanLiteralExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.Set;
import java.util.function.Consumer;

/** Conditions that never change, compare a value with itself, or assign instead of compare. */
final class ConstantConditionRule implements AnalysisRule {

    private static final Set<BinaryExpr.Operator> COMPARISONS = Set.of(
            BinaryExpr.Operator.EQUALS, BinaryExpr.Operator.NOT_EQUALS,
            BinaryExpr.Operator.LESS, BinaryExpr.Operator.LESS_EQUALS,
            BinaryExpr.Operator.GREATER, BinaryExpr.Operator.GREATER_EQUALS);

    @Override
    public void check(CompilationUnit unit, Consumer<Diagnostic> report) {
        // while (true) and do/while are deliberately not reported here: that is a common idiom
        // (endless loops are handled by LoopRule).
        for (IfStmt statement : unit.findAll(IfStmt.class)) {
            checkConstant(statement.getCondition(), report);
            checkAssignment(statement.getCondition(), report);
        }
        for (ConditionalExpr expression : unit.findAll(ConditionalExpr.class)) {
            checkConstant(expression.getCondition(), report);
        }
        for (WhileStmt statement : unit.findAll(WhileStmt.class)) {
            checkAssignment(statement.getCondition(), report);
        }
        for (DoStmt statement : unit.findAll(DoStmt.class)) {
            checkAssignment(statement.getCondition(), report);
        }
        for (ForStmt statement : unit.findAll(ForStmt.class)) {
            statement.getCompare().ifPresent(condition -> checkAssignment(condition, report));
        }
        for (BinaryExpr comparison : unit.findAll(BinaryExpr.class)) {
            checkSelfComparison(comparison, report);
        }
    }

    private static void checkConstant(Expression condition, Consumer<Diagnostic> report) {
        Expression stripped = Ast.strip(condition);
        if (stripped instanceof BooleanLiteralExpr literal) {
            report.accept(Ast.finding(stripped, Severity.WARNING, Confidence.HIGH, "constant-condition",
                    "Condition is always " + literal.getValue(),
                    "A condition written as the plain value true or false never changes, so one of the branches can "
                            + "never run. This is often left over from testing."));
        }
    }

    private static void checkAssignment(Expression condition, Consumer<Diagnostic> report) {
        Expression stripped = Ast.strip(condition);
        if (stripped instanceof AssignExpr assign && assign.getOperator() == AssignExpr.Operator.ASSIGN) {
            report.accept(Ast.finding(stripped, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM, "assignment-in-condition",
                    "Assignment (=) inside a condition",
                    "A single = stores a value, while == compares two values. If you wanted to compare, use ==."));
        }
    }

    private static void checkSelfComparison(BinaryExpr comparison, Consumer<Diagnostic> report) {
        if (!COMPARISONS.contains(comparison.getOperator())) {
            return;
        }
        Expression left = Ast.strip(comparison.getLeft());
        Expression right = Ast.strip(comparison.getRight());
        if (left instanceof NameExpr a && right instanceof NameExpr b && a.getNameAsString().equals(b.getNameAsString())) {
            report.accept(Ast.finding(comparison, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM, "self-comparison",
                    "'" + a.getNameAsString() + "' is compared with itself",
                    "Comparing a value with itself always gives the same answer. You probably meant to compare two "
                            + "different variables."));
        }
    }
}