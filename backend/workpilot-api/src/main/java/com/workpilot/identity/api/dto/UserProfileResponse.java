package com.workpilot.identity.api.dto;

import com.workpilot.identity.domain.User;
import com.workpilot.identity.domain.UserStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Public user profile returned by authentication and current-user endpoints.
 */
public record UserProfileResponse(
        UUID id,
        String email,
        String fullName,
        UserStatus status,
        Instant createdAt
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getStatus(),
                user.getCreatedAt()
        );
    }
}
