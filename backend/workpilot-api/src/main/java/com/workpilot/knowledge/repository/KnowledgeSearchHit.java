package com.workpilot.knowledge.repository;

import java.util.UUID;

/**
 * Ranked workspace document chunk returned from knowledge search.
 */
public record KnowledgeSearchHit(
        UUID chunkId,
        UUID documentId,
        String documentFilename,
        int chunkIndex,
        String content,
        String snippet,
        double score,
        String matchType
) {
}
