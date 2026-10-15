package com.javajr.formatting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.exception.ApiException;
import org.junit.jupiter.api.Test;

class GoogleJavaFormatterServiceTest {

    private static final String MESSY = """
            public class Main{
            public static void main(String[]args){
            System.out.println("Hello");
            if(true){
            System.out.println("Java");
            }
            }
            }
            """;

    private final FormatterService service = new GoogleJavaFormatterService();

    private static String withoutWhitespace(String text) {
        return text.replaceAll("\\s+", "");
    }

    @Test
    void fixesIndentationBracesAndSpacing() {
        FormatResult result = service.format(MESSY);

        assertTrue(result.changed());
        assertTrue(result.formatted().contains("public class Main {"));
        assertTrue(result.formatted().contains("\n    public static void main(String[] args) {"));
        assertTrue(result.formatted().contains("\n        if (true) {"));
        assertTrue(result.formatted().contains("\n            System.out.println(\"Java\");"));
    }

    @Test
    void doesNotChangeProgramTokens() {
        assertEquals(withoutWhitespace(MESSY), withoutWhitespace(service.format(MESSY).formatted()));
    }

    @Test
    void isIdempotent() {
        String once = service.format(MESSY).formatted();
        FormatResult twice = service.format(once);

        assertFalse(twice.changed());
        assertEquals(once, twice.formatted());
    }

    @Test
    void rejectsCodeWithSyntaxErrors() {
        ApiException error = assertThrows(ApiException.class,
                () -> service.format("public class Main { void f( }"));

        assertEquals("FORMAT_SYNTAX_ERROR", error.getCode());
        assertEquals(422, error.getStatus().value());
    }
}