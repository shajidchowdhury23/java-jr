package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.function.Consumer;

/** A local variable that is never read. Assigning to it does not count as using it. */
final class UnusedVariableRule implements AnalysisRule {

    @Override
    public void check(CompilationUnit unit, Consumer<Diagnostic> report) {
        for (VariableDeclarator declarator : unit.findAll(VariableDeclarator.class)) {
            Node parent = declarator.getParentNode().orElse(null);
            if (!(parent instanceof VariableDeclarationExpr)) {
                continue; // fields are not checked
            }
            if (parent.getParentNode().orElse(null) instanceof ForEachStmt) {
                continue; // loop variables are often only there to count passes
            }
            String name = declarator.getNameAsString();
            if (name.startsWith("_")) {
                continue;
            }
            Node scope = Ast.enclosingScope(declarator);
            if (scope == null) {
                continue;
            }

            boolean used = scope.findAll(NameExpr.class).stream()
                    .anyMatch(use -> use.getNameAsString().equals(name) && !isPlainAssignmentTarget(use));
            if (!used) {
                report.accept(Ast.finding(declarator, Severity.WARNING, Confidence.HIGH, "unused-variable",
                        "Unused variable '" + name + "'",
                        "The variable '" + name + "' is created but its value is never used. Remove it, or use it: "
                                + "an unused variable often points to a typo or unfinished code."));
            }
        }
    }

    private static boolean isPlainAssignmentTarget(NameExpr name) {
        Node parent = name.getParentNode().orElse(null);
        return parent instanceof AssignExpr assign
                && assign.getOperator() == AssignExpr.Operator.ASSIGN
                && assign.getTarget() == name;
    }
}