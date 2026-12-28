package com.workpilot.events;

import java.util.UUID;

/**
 * Domain event published when a document is uploaded and stored in object storage.
 */
public record DocumentUploadedEvent(
        EventMetadata metadata,
        UUID documentId,
        UUID uploadedBy,
        String originalFilename,
        String contentType,
        long sizeBytes,
        String storageBucket,
        String storageKey,
        String checksumSha256
) {
}
