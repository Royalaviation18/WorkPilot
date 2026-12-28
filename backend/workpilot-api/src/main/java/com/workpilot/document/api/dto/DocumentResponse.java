package com.workpilot.document.api.dto;

import com.workpilot.document.domain.Document;
import com.workpilot.document.domain.DocumentStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Metadata representation of an uploaded document.
 */
public record DocumentResponse(
        UUID id,
        UUID workspaceId,
        UUID uploadedBy,
        String originalFilename,
        String contentType,
        long sizeBytes,
        String checksumSha256,
        DocumentStatus status,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt
) {
    public static DocumentResponse from(Document document) {
        return new DocumentResponse(
                document.getId(),
                document.getWorkspaceId(),
                document.getUploadedBy(),
                document.getOriginalFilename(),
                document.getContentType(),
                document.getSizeBytes(),
                document.getChecksumSha256(),
                document.getStatus(),
                document.getErrorMessage(),
                document.getCreatedAt(),
                document.getUpdatedAt()
        );
    }
}
