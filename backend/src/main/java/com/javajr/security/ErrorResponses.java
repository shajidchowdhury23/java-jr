package com.javajr.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javajr.config.RequestIdFilter;
import com.javajr.dto.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.slf4j.MDC;
import org.springframework.http.MediaType;

/** Writes the standard error body from inside a servlet filter (where the exception handler cannot help). */
final class ErrorResponses {

    private ErrorResponses() {
    }

    static void write(HttpServletResponse response, ObjectMapper mapper, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(),
                new ApiError(Instant.now(), status, code, message, MDC.get(RequestIdFilter.MDC_KEY), null));
    }
}