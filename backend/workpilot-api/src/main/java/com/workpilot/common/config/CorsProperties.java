package com.workpilot.common.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurable CORS origins for browser clients.
 */
@ConfigurationProperties(prefix = "workpilot.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public List<String> resolvedAllowedOrigins() {
        if (allowedOrigins == null || allowedOrigins.isEmpty()) {
            return List.of("http://localhost:5173", "http://127.0.0.1:5173");
        }
        return allowedOrigins;
    }
}
