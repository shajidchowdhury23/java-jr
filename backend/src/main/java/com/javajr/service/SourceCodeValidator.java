package com.javajr.service;

import com.javajr.config.AppProperties;
import com.javajr.exception.ApiException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Validates untrusted source code before it reaches any compiler or sandbox. */
@Component
public class SourceCodeValidator {

    private final AppProperties properties;

    public SourceCodeValidator(AppProperties properties) {
        this.properties = properties;
    }

    public void validate(String code) {
        if (code == null || code.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_SOURCE", "Source code must not be empty.");
        }
        if (code.indexOf('\0') >= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SOURCE", "Source code contains invalid characters.");
        }
        int size = code.getBytes(StandardCharsets.UTF_8).length;
        if (size > properties.maxSourceSizeBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "SOURCE_TOO_LARGE",
                    "Source code is " + size + " bytes; the limit is " + properties.maxSourceSizeBytes() + " bytes.");
        }
    }
}