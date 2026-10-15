package com.javajr.diagnostics.analysis;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.javajr.diagnostics.Confidence;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.Severity;
import java.util.List;
import java.util.function.Consumer;

/** A method named main that is not public static void main(String[] args). */
final class MainMethodRule implements AnalysisRule {

    @Override
    public void check(CompilationUnit unit, Consumer<Diagnostic> report) {
        List<MethodDeclaration> mains =
                unit.findAll(MethodDeclaration.class, method -> method.getNameAsString().equals("main"));
        if (mains.isEmpty() || mains.stream().anyMatch(MainMethodRule::isStandardMain)) {
            return;
        }
        report.accept(Ast.finding(mains.get(0), Severity.POTENTIAL_ISSUE, Confidence.HIGH, "main-signature",
                "'main' is not declared the way Java expects",
                "Java starts a program from exactly: public static void main(String[] args). A different signature "
                        + "(for example a missing static) means Java cannot find where to start."));
    }

    private static boolean isStandardMain(MethodDeclaration method) {
        if (!method.isPublic() || !method.isStatic() || !method.getType().isVoidType()
                || method.getParameters().size() != 1) {
            return false;
        }
        Parameter parameter = method.getParameter(0);
        String type = parameter.getType().asString();
        return (type.equals("String[]") && !parameter.isVarArgs()) || (type.equals("String") && parameter.isVarArgs());
    }
}