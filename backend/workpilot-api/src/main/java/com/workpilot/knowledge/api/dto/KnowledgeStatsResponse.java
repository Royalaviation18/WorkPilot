package com.workpilot.knowledge.api.dto;

/**
 * Summary counts and active AI/search capabilities for a workspace's knowledge index.
 */
public record KnowledgeStatsResponse(
        long totalDocuments,
        long indexedDocuments,
        long processingDocuments,
        long failedDocuments,
        long totalChunks,
        long embeddedChunks,
        String embeddingProvider,
        String chatProvider
) {
}
