package com.workpilot.workspace.api.dto;

import com.workpilot.workspace.domain.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for changing a workspace member's role.
 */
public record UpdateMemberRoleRequest(
        @NotNull(message = "Role is required")
        WorkspaceRole role
) {
}
