package com.javajr.security;

import com.javajr.config.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Works out who is calling: the connection address, or the proxy-reported one when that is trusted. */
@Component
public class ClientIdentity {

    private static final Pattern ADDRESS_LIKE = Pattern.compile("^[0-9a-fA-F:.]{3,45}$");

    private final SecurityProperties properties;

    public ClientIdentity(SecurityProperties properties) {
        this.properties = properties;
    }

    public String of(HttpServletRequest request) {
        if (properties.trustForwardedHeaders()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                // The last entry is the one our own proxy added; earlier ones can be faked by the caller.
                String[] parts = forwarded.split(",");
                String candidate = parts[parts.length - 1].trim();
                if (ADDRESS_LIKE.matcher(candidate).matches()) {
                    return candidate;
                }
            }
        }
        return request.getRemoteAddr();
    }
}