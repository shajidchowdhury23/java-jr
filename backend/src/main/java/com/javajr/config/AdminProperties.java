package com.javajr.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings for administrative endpoints. With no token configured they are switched off. */
@ConfigurationProperties(prefix = "javajr.admin")
public record AdminProperties(String metricsToken) {

    public boolean metricsEnabled() {
        return metricsToken != null && !metricsToken.isBlank();
    }
}