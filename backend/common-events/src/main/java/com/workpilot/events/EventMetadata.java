package com.workpilot.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Standard envelope metadata shared across versioned Kafka domain events.
 */
public record EventMetadata(
        UUID eventId,
        String eventType,
        String schemaVersion,
        Instant occurredAt,
        UUID workspaceId,
        String correlationId
) {
    public static EventMetadata of(String eventType, String schemaVersion, UUID workspaceId, String correlationId) {
        return new EventMetadata(
                UUID.randomUUID(),
                eventType,
                schemaVersion,
                Instant.now(),
                workspaceId,
                correlationId
        );
    }
}
