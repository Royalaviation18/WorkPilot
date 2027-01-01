package com.workpilot.knowledge.api.dto;

import com.workpilot.document.domain.DocumentStatus;
import java.util.List;
import java.util.UUID;

/**
 * Extracted chunk preview and metadata for an uploaded workspace document.
 */
public record DocumentPreviewResponse(
        UUID documentId,
        String originalFilename,
        String contentType,
        long sizeBytes,
        DocumentStatus status,
        String errorMessage,
        List<ChunkPreview> chunks
) {
    /**
     * Single ordered passage belonging to the previewed document.
     */
    public record ChunkPreview(
            UUID id,
            int chunkIndex,
            String content,
            int tokenEstimate
    ) {
    }
}
