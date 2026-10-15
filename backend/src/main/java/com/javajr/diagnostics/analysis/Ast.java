package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.InitializerDeclaration;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.Optional;

/** Small helpers shared by the rules. */
final class Ast {

    private Ast() {
    }

    /** Removes surrounding parentheses: ((x)) becomes x. */
    static Expression strip(Expression expression) {
        Expression current = expression;
        while (current instanceof EnclosedExpr enclosed) {
            current = enclosed.getInner();
        }
        return current;
    }

    static boolean isName(Expression expression, String name) {
        return strip(expression) instanceof NameExpr nameExpr && nameExpr.getNameAsString().equals(name);
    }

    /** The method, constructor or initializer block containing this node (null for fields). */
    static Node enclosingScope(Node node) {
        Node current = node.getParentNode().orElse(null);
        while (current != null) {
            if (current instanceof CallableDeclaration<?> || current instanceof InitializerDeclaration) {
                return current;
            }
            current = current.getParentNode().orElse(null);
        }
        return null;
    }

    /** A plain decimal int literal, optionally with a leading minus or plus. */
    static Optional<Integer> intValue(Expression expression) {
        Expression e = strip(expression);
        try {
            if (e instanceof IntegerLiteralExpr literal) {
                return Optional.of(Integer.parseInt(literal.getValue().replace("_", "")));
            }
            if (e instanceof UnaryExpr unary && unary.getExpression() instanceof IntegerLiteralExpr inner) {
                int value = Integer.parseInt(inner.getValue().replace("_", ""));
                if (unary.getOperator() == UnaryExpr.Operator.MINUS) {
                    return Optional.of(-value);
                }
                if (unary.getOperator() == UnaryExpr.Operator.PLUS) {
                    return Optional.of(value);
                }
            }
        } catch (NumberFormatException ignored) {
            // Hex, octal or out-of-range literal: treat as unknown.
        }
        return Optional.empty();
    }

    static Diagnostic finding(Node node, Severity severity, Confidence confidence, String rule,
                              String message, String explanation) {
        int line = node.getRange().map(range -> range.begin.line).orElse(1);
        int column = node.getRange().map(range -> range.begin.column).orElse(1);
        return new Diagnostic(line, column, severity, message, null, explanation, rule, confidence);
    }
}