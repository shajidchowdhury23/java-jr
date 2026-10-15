package com.javajr.diagnostics.analysis;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.javajr.diagnostics.AnalysisResult;
import com.javajr.diagnostics.Diagnostic;
import com.javajr.diagnostics.DiagnosticsService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Parses the code with JavaParser and runs every rule. A broken rule never breaks the others. */
@Service
public class StaticAnalysisService implements DiagnosticsService {

    private static final Logger log = LoggerFactory.getLogger(StaticAnalysisService.class);

    private final List<AnalysisRule> rules = List.of(
            new UnusedVariableRule(),
            new ConstantConditionRule(),
            new LoopRule(),
            new EmptyCatchRule(),
            new StringComparisonRule(),
            new NullVariableRule(),
            new MainMethodRule());

    @Override
    public AnalysisResult analyze(String code) {
        CompilationUnit unit;
        try {
            ParserConfiguration configuration =
                    new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21);
            ParseResult<CompilationUnit> parsed = new JavaParser(configuration).parse(code);
            if (!parsed.isSuccessful() || parsed.getResult().isEmpty()) {
                return AnalysisResult.skipped();
            }
            unit = parsed.getResult().get();
        } catch (StackOverflowError e) {
            return AnalysisResult.skipped(); // absurdly deep nesting
        }

        List<Diagnostic> found = new ArrayList<>();
        for (AnalysisRule rule : rules) {
            try {
                rule.check(unit, found::add);
            } catch (RuntimeException | StackOverflowError e) {
                log.warn("analysis rule {} failed: {}", rule.getClass().getSimpleName(), e.toString());
            }
        }
        found.sort(Comparator.comparingInt(Diagnostic::line).thenComparingInt(Diagnostic::column));
        return new AnalysisResult(true, List.copyOf(found));
    }
}