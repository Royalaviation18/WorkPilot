package com.workpilot.knowledge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.workpilot.common.exception.ApiException;
import com.workpilot.knowledge.config.KnowledgeProperties;
import com.workpilot.knowledge.config.KnowledgeProperties.ProviderProperties;
import com.workpilot.knowledge.repository.KnowledgeSearchHit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * {@link AnswerSynthesisClient} supporting Ollama, OpenAI-compatible chat endpoints, and extractive fallback.
 */
@Component
public class HttpAnswerSynthesisClient implements AnswerSynthesisClient {

    private static final Logger log = LoggerFactory.getLogger(HttpAnswerSynthesisClient.class);

    private final RestClient restClient;
    private final ProviderProperties properties;

    public HttpAnswerSynthesisClient(
            @Qualifier("knowledgeRestClient") RestClient restClient,
            KnowledgeProperties knowledgeProperties
    ) {
        this.restClient = restClient;
        this.properties = knowledgeProperties.chat();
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
    public String synthesize(String question, List<KnowledgeSearchHit> hits) {
        if (hits == null || hits.isEmpty()) {
            return "No indexed workspace passages matched your question yet.";
        }

        if (!isEnabled()) {
            return buildExtractiveSummary(hits);
        }

        String contextBlock = hits.stream()
                .map(hit -> "[Source: " + hit.documentFilename() + " | Chunk #" + (hit.chunkIndex() + 1) + "]\n"
                        + hit.content())
                .collect(Collectors.joining("\n\n---\n\n"));

        List<Map<String, String>> messages = List.of(
                Map.of(
                        "role", "system",
                        "content", "You are WorkPilot Knowledge Assistant. Answer concisely using ONLY the provided workspace document excerpts. Cite filenames inline."
                ),
                Map.of(
                        "role", "user",
                        "content", "Question: " + question + "\n\nContext:\n" + contextBlock
                )
        );

        String baseUrl = ProviderHttpHelper.normalizeBaseUrl(properties.baseUrl());
        try {
            return switch (properties.normalizedProvider()) {
                case "ollama" -> askOllama(baseUrl, messages);
                case "openai" -> askOpenAi(baseUrl, messages);
                default -> buildExtractiveSummary(hits);
            };
        } catch (RestClientException ex) {
            log.error("Failed to call chat provider={}", properties.normalizedProvider(), ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to generate answer from configured AI provider");
        }
    }

    private String askOllama(String baseUrl, List<Map<String, String>> messages) {
        JsonNode response = restClient.post()
                .uri(baseUrl + "/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "model", properties.model(),
                        "stream", false,
                        "messages", messages
                ))
                .retrieve()
                .body(JsonNode.class);

        String content = response != null ? response.path("message").path("content").asText("") : "";
        if (content.isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Configured Ollama model returned an empty answer");
        }
        return content.trim();
    }

    private String askOpenAi(String baseUrl, List<Map<String, String>> messages) {
        RestClient.RequestBodySpec request = restClient.post()
                .uri(baseUrl + "/v1/chat/completions")
                .contentType(MediaType.APPLICATION_JSON);
        ProviderHttpHelper.applyBearerAuthIfPresent(request, properties);

        JsonNode response = request
                .body(Map.of("model", properties.model(), "messages", messages))
                .retrieve()
                .body(JsonNode.class);

        JsonNode choices = response != null ? response.path("choices") : null;
        String content = (choices != null && choices.isArray() && !choices.isEmpty())
                ? choices.get(0).path("message").path("content").asText("")
                : "";
        if (content.isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Configured AI provider returned an empty answer");
        }
        return content.trim();
    }

    private static String buildExtractiveSummary(List<KnowledgeSearchHit> hits) {
        KnowledgeSearchHit top = hits.get(0);
        StringBuilder builder = new StringBuilder();
        builder.append("Top matching excerpt from ")
                .append(top.documentFilename())
                .append(" (Chunk #")
                .append(top.chunkIndex() + 1)
                .append("):\n\n")
                .append(trimPreview(top.content(), 420));

        if (hits.size() > 1) {
            builder.append("\n\nAlso matched in ");
            String otherSources = hits.stream()
                    .skip(1)
                    .map(KnowledgeSearchHit::documentFilename)
                    .distinct()
                    .limit(3)
                    .collect(Collectors.joining(", "));
            builder.append(otherSources).append(".");
        }
        return builder.toString();
    }

    private static String trimPreview(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text == null ? "" : text;
        }
        return text.substring(0, maxLen).trim() + "…";
    }
}
