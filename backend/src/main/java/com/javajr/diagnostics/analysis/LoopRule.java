package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.ArrayAccessExpr;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.BooleanLiteralExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.BreakStmt;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.EmptyStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.Optional;
import java.util.function.Consumer;

/** Loops that never end, never run, count the wrong way, overshoot an array, or have an empty body. */
final class LoopRule implements AnalysisRule {

    @Override
    public void check(CompilationUnit unit, Consumer<Diagnostic> report) {
        for (WhileStmt loop : unit.findAll(WhileStmt.class)) {
            checkEndless(loop, Ast.strip(loop.getCondition()), loop.getBody(), report);
            checkEmptyBody(loop, loop.getBody(), report);
        }
        for (DoStmt loop : unit.findAll(DoStmt.class)) {
            checkEndless(loop, Ast.strip(loop.getCondition()), loop.getBody(), report);
        }
        for (ForStmt loop : unit.findAll(ForStmt.class)) {
            Expression condition = loop.getCompare().map(Ast::strip).orElse(null);
            checkEndless(loop, condition, loop.getBody(), report);
            checkEmptyBody(loop, loop.getBody(), report);
            checkCounter(loop, condition, report);
        }
        for (ForEachStmt loop : unit.findAll(ForEachStmt.class)) {
            checkEmptyBody(loop, loop.getBody(), report);
        }
    }

    // ---- endless loops -------------------------------------------------------------------------

    private static void checkEndless(Node loop, Expression condition, Statement body, Consumer<Diagnostic> report) {
        boolean alwaysTrue = condition == null
                || (condition instanceof BooleanLiteralExpr literal && literal.getValue());
        if (!alwaysTrue || hasExit(body)) {
            return;
        }
        report.accept(Ast.finding(loop, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM, "infinite-loop",
                "This loop never ends",
                "The loop condition is always true and nothing inside the loop can leave it (no break, return, throw "
                        + "or System.exit). If this is not intentional, add a way out."));
    }

    private static boolean hasExit(Statement body) {
        if (!body.findAll(ReturnStmt.class).isEmpty() || !body.findAll(ThrowStmt.class).isEmpty()) {
            return true;
        }
        for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
            if (call.getNameAsString().equals("exit")
                    && call.getScope().filter(scope -> scope.toString().equals("System")).isPresent()) {
                return true;
            }
        }
        for (BreakStmt breakStmt : body.findAll(BreakStmt.class)) {
            if (breakStmt.getLabel().isPresent() || breakStmt == body || !insideInnerBreakTarget(breakStmt, body)) {
                return true;
            }
        }
        return false;
    }

    /** A break inside a nested loop or switch leaves that one, not our loop. */
    private static boolean insideInnerBreakTarget(Node node, Node boundary) {
        Node current = node.getParentNode().orElse(null);
        while (current != null && current != boundary) {
            if (current instanceof SwitchStmt || current instanceof ForStmt || current instanceof WhileStmt
                    || current instanceof DoStmt || current instanceof ForEachStmt) {
                return true;
            }
            current = current.getParentNode().orElse(null);
        }
        return false;
    }

    // ---- empty bodies --------------------------------------------------------------------------

    private static void checkEmptyBody(Node loop, Statement body, Consumer<Diagnostic> report) {
        if (body instanceof EmptyStmt) {
            report.accept(Ast.finding(loop, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM, "empty-loop-body",
                    "This loop has an empty body",
                    "A semicolon right after the loop header ends the loop statement, so the code below it is not "
                            + "repeated. Remove the semicolon if that is a mistake."));
        }
    }

    // ---- counting loops: for (int i = a; i < b; i++) -------------------------------------------

    private static void checkCounter(ForStmt loop, Expression condition, Consumer<Diagnostic> report) {
        if (loop.getInitialization().size() != 1 || !(condition instanceof BinaryExpr comparison)) {
            return;
        }
        if (!(loop.getInitialization().get(0) instanceof VariableDeclarationExpr declaration)
                || declaration.getVariables().size() != 1) {
            return;
        }
        VariableDeclarator variable = declaration.getVariable(0);
        String name = variable.getNameAsString();

        // Normalise the comparison to: name OPERATOR bound
        BinaryExpr.Operator operator;
        Expression bound;
        if (Ast.isName(comparison.getLeft(), name)) {
            operator = comparison.getOperator();
            bound = comparison.getRight();
        } else if (Ast.isName(comparison.getRight(), name)) {
            operator = flip(comparison.getOperator());
            bound = comparison.getLeft();
        } else {
            return;
        }
        if (!isOrdering(operator)) {
            return;
        }

        Optional<Integer> start = variable.getInitializer().flatMap(Ast::intValue);
        Optional<Integer> limit = Ast.intValue(bound);
        if (start.isPresent() && limit.isPresent() && !holds(operator, start.get(), limit.get())) {
            report.accept(Ast.finding(loop, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM, "loop-never-runs",
                    "Loop body never runs: '" + condition + "' is false when " + name + " starts at " + start.get(),
                    "The condition is checked before the first pass. Because it is already false, the loop body is "
                            + "skipped completely. Check the start value and the comparison."));
            return;
        }

        int direction = direction(loop, name);
        boolean needsGrowth = operator == BinaryExpr.Operator.LESS || operator == BinaryExpr.Operator.LESS_EQUALS;
        if ((needsGrowth && direction < 0) || (!needsGrowth && direction > 0)) {
            report.accept(Ast.finding(loop, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM, "loop-wrong-direction",
                    "'" + name + "' moves away from the end of the loop",
                    "The condition '" + condition + "' needs " + name + " to " + (needsGrowth ? "grow" : "shrink")
                            + ", but the update makes it " + (needsGrowth ? "smaller" : "larger")
                            + ". The condition stays true, so the loop does not stop. Check ++ and --."));
            return;
        }

        if (operator == BinaryExpr.Operator.LESS_EQUALS && isLengthOf(bound) && usesAsIndex(loop.getBody(), name)) {
            report.accept(Ast.finding(loop, Severity.POTENTIAL_ISSUE, Confidence.MEDIUM, "off-by-one",
                    "Possible off-by-one: '" + condition + "' goes one position past the end",
                    "Positions start at 0, so the last valid position is length - 1. Using <= with the length makes "
                            + name + " reach a position that does not exist. Use < instead."));
        }
    }

    private static boolean isOrdering(BinaryExpr.Operator operator) {
        return operator == BinaryExpr.Operator.LESS || operator == BinaryExpr.Operator.LESS_EQUALS
                || operator == BinaryExpr.Operator.GREATER || operator == BinaryExpr.Operator.GREATER_EQUALS;
    }

    private static BinaryExpr.Operator flip(BinaryExpr.Operator operator) {
        return switch (operator) {
            case LESS -> BinaryExpr.Operator.GREATER;
            case LESS_EQUALS -> BinaryExpr.Operator.GREATER_EQUALS;
            case GREATER -> BinaryExpr.Operator.LESS;
            case GREATER_EQUALS -> BinaryExpr.Operator.LESS_EQUALS;
            default -> operator;
        };
    }

    private static boolean holds(BinaryExpr.Operator operator, int start, int limit) {
        return switch (operator) {
            case LESS -> start < limit;
            case LESS_EQUALS -> start <= limit;
            case GREATER -> start > limit;
            case GREATER_EQUALS -> start >= limit;
            default -> true;
        };
    }

    /** +1 if the update makes the variable grow, -1 if it shrinks, 0 if unknown. */
    private static int direction(ForStmt loop, String name) {
        for (Expression update : loop.getUpdate()) {
            if (update instanceof UnaryExpr unary && Ast.isName(unary.getExpression(), name)) {
                switch (unary.getOperator()) {
                    case PREFIX_INCREMENT, POSTFIX_INCREMENT -> {
                        return 1;
                    }
                    case PREFIX_DECREMENT, POSTFIX_DECREMENT -> {
                        return -1;
                    }
                    default -> { }
                }
            }
            if (update instanceof AssignExpr assign && Ast.isName(assign.getTarget(), name)) {
                Optional<Integer> amount = Ast.intValue(assign.getValue());
                if (amount.isPresent() && amount.get() != 0) {
                    int sign = amount.get() > 0 ? 1 : -1;
                    if (assign.getOperator() == AssignExpr.Operator.PLUS) {
                        return sign;
                    }
                    if (assign.getOperator() == AssignExpr.Operator.MINUS) {
                        return -sign;
                    }
                }
            }
        }
        return 0;
    }

    private static boolean isLengthOf(Expression bound) {
        Expression stripped = Ast.strip(bound);
        if (stripped instanceof FieldAccessExpr access) {
            return access.getNameAsString().equals("length");
        }
        if (stripped instanceof MethodCallExpr call) {
            return call.getArguments().isEmpty()
                    && (call.getNameAsString().equals("size") || call.getNameAsString().equals("length"));
        }
        return false;
    }

    private static boolean usesAsIndex(Statement body, String name) {
        for (ArrayAccessExpr access : body.findAll(ArrayAccessExpr.class)) {
            if (Ast.isName(access.getIndex(), name)) {
                return true;
            }
        }
        for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
            boolean indexing = call.getNameAsString().equals("get") || call.getNameAsString().equals("charAt");
            if (indexing && call.getArguments().size() == 1 && Ast.isName(call.getArgument(0), name)) {
                return true;
            }
        }
        return false;
    }
}