package com.workpilot.identity.service;

import java.util.UUID;

/**
 * Lightweight user projection exposed across module boundaries without leaking JPA entities.
 */
public record UserSummary(
        UUID id,
        String email,
        String fullName,
        boolean active
) {
}
