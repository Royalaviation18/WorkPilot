package com.workpilot.workspace.api.dto;

import com.workpilot.workspace.domain.WorkspaceRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for adding an existing registered user to a workspace.
 */
public record AddWorkspaceMemberRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        @NotNull(message = "Role is required")
        WorkspaceRole role
) {
}
