package com.javajr.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ErrorExplainerTest {

    @Test
    void explainsDivisionByZero() {
        String text = ErrorExplainer.explainException("java.lang.ArithmeticException", "/ by zero", "");
        assertTrue(text.contains("zero"));
    }

    @Test
    void explainsIndexErrorsWithTheActualNumbers() {
        String text = ErrorExplainer.explainException(
                "java.lang.ArrayIndexOutOfBoundsException", "Index 5 out of bounds for length 3", "");
        assertTrue(text.contains("position 5"));
        assertTrue(text.contains("only 3"));
        assertTrue(text.contains("0 to 2"));
    }

    @Test
    void mentionsMissingKeyboardInputForScanner() {
        String text = ErrorExplainer.explainException("java.util.NoSuchElementException", "No line found",
                "at java.base/java.util.Scanner.nextLine(Scanner.java:1660)");
                assertTrue(text.contains("input box"));
    }

    @Test
    void fallsBackToAGenericSentenceForUnknownExceptions() {
        String text = ErrorExplainer.explainException("com.demo.MyCustomException", "oops", "");
        assertTrue(text.contains("MyCustomException"));
    }

    @Test
    void explainsCommonCompileErrors() {
        assertTrue(ErrorExplainer.explainCompileError("';' expected").contains("semicolon"));
        assertTrue(ErrorExplainer.explainCompileError("cannot find symbol").contains("spelling"));
        assertTrue(ErrorExplainer.explainCompileError("missing return statement").contains("return"));
    }

    @Test
    void fillsInDetailsFromTheMessage() {
        String text = ErrorExplainer.explainCompileError("incompatible types: possible lossy conversion from double to int");
        assertTrue(text.contains("double"));
        assertTrue(text.contains("(int)"));
    }

    @Test
    void returnsNullForUnknownCompileErrors() {
        assertNull(ErrorExplainer.explainCompileError("some brand new javac message"));
    }

    @Test
    void explainsLintWarnings() {
        assertNotNull(ErrorExplainer.explainWarning("[rawtypes] found raw type: List"));
        assertNull(ErrorExplainer.explainWarning("not a lint warning"));
    }

    @Test
    void enrichKeepsTheOriginalFieldsAndAddsAnExplanation() {
        Diagnostic original = new Diagnostic(3, 5, Severity.ERROR, "';' expected", null, null);

        Diagnostic enriched = ErrorExplainer.enrich(original);

        assertEquals(3, enriched.line());
        assertEquals("';' expected", enriched.message());
        assertNotNull(enriched.explanation());
    }
}