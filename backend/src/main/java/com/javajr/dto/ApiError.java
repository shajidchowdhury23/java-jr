package com.javajr.dto;

import java.time.Instant;
import java.util.List;

/** Consistent error body returned by every failing API call. */
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        String requestId,
        List<FieldViolation> violations) {

    public record FieldViolation(String field, String message) {
    }
}