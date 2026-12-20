package com.workpilot.identity.api.dto;

/**
 * Token pair and authenticated user profile returned after registration, login, or token refresh.
 */
public record AuthResponse(
        String tokenType,
        String accessToken,
        long expiresInSeconds,
        String refreshToken,
        UserProfileResponse user
) {
}
