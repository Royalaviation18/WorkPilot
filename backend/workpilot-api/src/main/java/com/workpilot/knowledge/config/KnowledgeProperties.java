package com.workpilot.knowledge.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for document chunking, pgvector embeddings, and RAG synthesis.
 */
@Validated
@ConfigurationProperties(prefix = "workpilot.knowledge")
public record KnowledgeProperties(
        @Min(200) @Max(4000) int chunkSize,
        @Min(0) @Max(1000) int chunkOverlap,
        @Min(1) @Max(25) int searchDefaultLimit,
        ProviderProperties embedding,
        ProviderProperties chat
) {
    public KnowledgeProperties {
        if (chunkSize == 0) {
            chunkSize = 900;
        }
        if (searchDefaultLimit == 0) {
            searchDefaultLimit = 8;
        }
        if (chunkOverlap >= chunkSize) {
            chunkOverlap = Math.max(0, chunkSize / 5);
        }
        if (embedding == null) {
            embedding = new ProviderProperties("none", "http://localhost:11434", "", "nomic-embed-text");
        }
        if (chat == null) {
            chat = new ProviderProperties("none", "http://localhost:11434", "", "llama3.2");
        }
    }

    /**
     * External or local AI provider settings (none | ollama | openai).
     */
    public record ProviderProperties(
            String provider,
            String baseUrl,
            String apiKey,
            String model
    ) {
        public String normalizedProvider() {
            return provider == null ? "none" : provider.trim().toLowerCase();
        }
    }
}
