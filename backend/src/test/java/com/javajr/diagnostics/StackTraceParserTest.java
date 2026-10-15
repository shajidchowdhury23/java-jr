package com.javajr.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StackTraceParserTest {

    @Test
    void parsesAnUncaughtException() {
        String stderr = "Exception in thread \"main\" java.lang.ArithmeticException: / by zero\n"
                + "\tat Main.calculate(Main.java:12)\n"
                + "\tat Main.main(Main.java:5)\n";

        RuntimeError error = StackTraceParser.parse(stderr, "Main.java").orElseThrow();

        assertEquals("java.lang.ArithmeticException", error.exceptionType());
        assertEquals("/ by zero", error.message());
        assertEquals(12, error.line());
        assertTrue(error.stackTrace().contains("at Main.main(Main.java:5)"));
        assertTrue(error.explanation().toLowerCase().contains("zero"));
    }

    @Test
    void usesTheFirstFrameInTheUsersFileNotInTheJdk() {
        String stderr = "Exception in thread \"main\" java.lang.NumberFormatException: For input string: \"abc\"\n"
                + "\tat java.base/java.lang.NumberFormatException.forInputString(NumberFormatException.java:67)\n"
                + "\tat java.base/java.lang.Integer.parseInt(Integer.java:661)\n"
                + "\tat Main.main(Main.java:7)\n";

        RuntimeError error = StackTraceParser.parse(stderr, "Main.java").orElseThrow();

        assertEquals(7, error.line());
        assertTrue(error.explanation().contains("abc"));
    }

    @Test
    void handlesExceptionsWithoutAMessage() {
        String stderr = "Exception in thread \"main\" java.lang.NullPointerException\n\tat Main.main(Main.java:3)\n";

        RuntimeError error = StackTraceParser.parse(stderr, "Main.java").orElseThrow();

        assertEquals("java.lang.NullPointerException", error.exceptionType());
        assertNull(error.message());
        assertEquals(3, error.line());
    }

    @Test
    void ignoresOutputBeforeTheException() {
        String stderr = "some warning\nException in thread \"main\" java.lang.IllegalStateException: boom\n"
                + "\tat Main.main(Main.java:2)\n";

        RuntimeError error = StackTraceParser.parse(stderr, "Main.java").orElseThrow();

        assertTrue(error.stackTrace().startsWith("Exception in thread"));
    }

    @Test
    void recognisesAMissingMainMethod() {
        String stderr = "Error: Main method not found in class Main, please define the main method as:\n"
                + "   public static void main(String[] args)\n";

        RuntimeError error = StackTraceParser.parse(stderr, "Main.java").orElseThrow();

        assertEquals("MainMethodNotFound", error.exceptionType());
        assertNull(error.line());
        assertTrue(error.explanation().contains("main"));
    }

    @Test
    void returnsNothingWhenThereIsNoException() {
        assertTrue(StackTraceParser.parse("just some text\n", "Main.java").isEmpty());
        assertTrue(StackTraceParser.parse("", "Main.java").isEmpty());
        assertTrue(StackTraceParser.parse(null, "Main.java").isEmpty());
    }
}