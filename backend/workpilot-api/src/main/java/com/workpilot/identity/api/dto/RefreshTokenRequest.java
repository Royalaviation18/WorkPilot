package com.workpilot.identity.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload carrying a refresh token for rotation or revocation.
 */
public record RefreshTokenRequest(
        @NotBlank(message = "Refresh token is required")
        String refreshToken
) {
}
