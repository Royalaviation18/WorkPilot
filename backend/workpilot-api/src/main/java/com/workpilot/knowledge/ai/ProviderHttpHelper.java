package com.workpilot.knowledge.ai;

import com.workpilot.knowledge.config.KnowledgeProperties.ProviderProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

/**
 * Shared HTTP configuration helpers for external/local AI model providers.
 */
final class ProviderHttpHelper {

    private ProviderHttpHelper() {
    }

    static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "http://localhost:11434";
        }
        return baseUrl.trim().replaceAll("/+$", "");
    }

    static void applyBearerAuthIfPresent(RestClient.RequestBodySpec spec, ProviderProperties props) {
        if (props.apiKey() != null && !props.apiKey().isBlank()) {
            spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey().trim());
        }
    }
}
