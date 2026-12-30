package com.workpilot.knowledge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.workpilot.knowledge.config.KnowledgeProperties;
import com.workpilot.knowledge.config.KnowledgeProperties.ProviderProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * {@link EmbeddingClient} supporting disabled mode ({@code none}), Ollama, and OpenAI-compatible endpoints.
 */
@Component
public class HttpEmbeddingClient implements EmbeddingClient {

    private static final Logger log = LoggerFactory.getLogger(HttpEmbeddingClient.class);

    private final RestClient restClient;
    private final ProviderProperties properties;

    public HttpEmbeddingClient(
            @Qualifier("knowledgeRestClient") RestClient restClient,
            KnowledgeProperties knowledgeProperties
    ) {
        this.restClient = restClient;
        this.properties = knowledgeProperties.embedding();
    }

    @Override
    public boolean isEnabled() {
        String provider = properties.normalizedProvider();
        return "ollama".equals(provider) || "openai".equals(provider);
    }

    @Override
    public String providerName() {
        return properties.normalizedProvider();
    }

    @Override
    public float[] embed(String text) {
        List<float[]> vectors = embedBatch(List.of(text));
        return vectors.isEmpty() ? null : vectors.get(0);
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) {
        if (!isEnabled() || texts == null || texts.isEmpty()) {
            return List.of();
        }

        String provider = properties.normalizedProvider();
        String baseUrl = ProviderHttpHelper.normalizeBaseUrl(properties.baseUrl());

        return switch (provider) {
            case "ollama" -> embedOllama(baseUrl, texts);
            case "openai" -> embedOpenAi(baseUrl, texts);
            default -> List.of();
        };
    }

    private List<float[]> embedOllama(String baseUrl, List<String> texts) {
        JsonNode response = restClient.post()
                .uri(baseUrl + "/api/embed")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("model", properties.model(), "input", texts))
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.has("embeddings") || !response.get("embeddings").isArray()) {
            log.warn("Unexpected Ollama embedding response shape");
            throw new IllegalStateException("Invalid embedding response from Ollama");
        }

        List<float[]> results = new ArrayList<>();
        for (JsonNode arrayNode : response.get("embeddings")) {
            results.add(toFloatArray(arrayNode));
        }
        return results;
    }

    private List<float[]> embedOpenAi(String baseUrl, List<String> texts) {
        RestClient.RequestBodySpec request = restClient.post()
                .uri(baseUrl + "/v1/embeddings")
                .contentType(MediaType.APPLICATION_JSON);
        ProviderHttpHelper.applyBearerAuthIfPresent(request, properties);

        JsonNode response = request
                .body(Map.of("model", properties.model(), "input", texts))
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.has("data") || !response.get("data").isArray()) {
            log.warn("Unexpected OpenAI-compatible embedding response shape");
            throw new IllegalStateException("Invalid embedding response from provider");
        }

        List<float[]> results = new ArrayList<>();
        for (JsonNode item : response.get("data")) {
            results.add(toFloatArray(item.get("embedding")));
        }
        return results;
    }

    private static float[] toFloatArray(JsonNode arrayNode) {
        if (arrayNode == null || !arrayNode.isArray()) {
            return new float[0];
        }
        float[] vector = new float[arrayNode.size()];
        for (int i = 0; i < arrayNode.size(); i++) {
            vector[i] = (float) arrayNode.get(i).asDouble();
        }
        return vector;
    }
}
