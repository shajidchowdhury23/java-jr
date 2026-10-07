package com.javajr.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.javajr.config.AppProperties;
import com.javajr.exception.ApiException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class SourceCodeValidatorTest {

    private final SourceCodeValidator validator =
            new SourceCodeValidator(new AppProperties("21", 20, List.of("http://localhost:5173")));

    @Test
    void acceptsNormalSource() {
        assertDoesNotThrow(() -> validator.validate("class A {}"));
    }

    @Test
    void rejectsBlankSource() {
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate("   "));
        assertEquals("EMPTY_SOURCE", ex.getCode());
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void rejectsNullSource() {
        assertThrows(ApiException.class, () -> validator.validate(null));
    }

    @Test
    void rejectsNulCharacter() {
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate("class A {}\0"));
        assertEquals("INVALID_SOURCE", ex.getCode());
    }

    @Test
    void rejectsOversizedSourceUsingByteLength() {
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate("é".repeat(15)));
        assertEquals("SOURCE_TOO_LARGE", ex.getCode());
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, ex.getStatus());
    }
}