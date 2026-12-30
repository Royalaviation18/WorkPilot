package com.workpilot.knowledge.repository;

import java.util.UUID;

/**
 * Persistence record representing one chunk row in {@code knowledge.document_chunks}.
 */
public record DocumentChunkRecord(
        UUID id,
        UUID workspaceId,
        UUID documentId,
        int chunkIndex,
        String content,
        int tokenEstimate,
        float[] embedding
) {
}
