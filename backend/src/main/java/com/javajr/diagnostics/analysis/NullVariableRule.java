package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NullLiteralExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.function.Consumer;

/**
 * A local variable set to null that is never assigned again or null-checked, yet has a method called on it.
 * Deliberately narrow: general null analysis would produce too many false alarms.
 */
final class NullVariableRule implements AnalysisRule {

    @Override
    public void check(CompilationUnit unit, Consumer<Diagnostic> report) {
        for (VariableDeclarator declarator : unit.findAll(VariableDeclarator.class)) {
            if (!(declarator.getParentNode().orElse(null) instanceof VariableDeclarationExpr)) {
                continue;
            }
            if (declarator.getInitializer().isEmpty()
                    || !(Ast.strip(declarator.getInitializer().get()) instanceof NullLiteralExpr)) {
                continue;
            }
            Node scope = Ast.enclosingScope(declarator);
            if (scope == null) {
                continue;
            }
            String name = declarator.getNameAsString();

            boolean reassigned = scope.findAll(AssignExpr.class).stream()
                    .anyMatch(assign -> Ast.isName(assign.getTarget(), name));
            boolean checked = scope.findAll(BinaryExpr.class).stream()
                    .anyMatch(binary -> (binary.getOperator() == BinaryExpr.Operator.EQUALS
                            || binary.getOperator() == BinaryExpr.Operator.NOT_EQUALS)
                            && (Ast.isName(binary.getLeft(), name) || Ast.isName(binary.getRight(), name)));
            if (reassigned || checked) {
                continue;
            }

            scope.findAll(MethodCallExpr.class).stream()
                    .filter(call -> call.getScope().filter(target -> Ast.isName(target, name)).isPresent())
                    .findFirst()
                    .ifPresent(call -> report.accept(Ast.finding(call, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM,
                            "null-variable",
                            "'" + name + "' is null here, so calling " + call.getNameAsString() + "() will crash",
                            "'" + name + "' was set to null and never given another value, so it holds no object. "
                                    + "Calling a method on it throws a NullPointerException. Give it a value first, "
                                    + "or check for null before using it.")));
        }
    }
}