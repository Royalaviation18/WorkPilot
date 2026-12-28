package com.workpilot.workspace.api.dto;

import com.workpilot.workspace.domain.Workspace;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Workspace summary paired with the caller's role in that workspace.
 */
public record WorkspaceSummaryResponse(
        UUID id,
        String name,
        String slug,
        WorkspaceRole role,
        UUID createdBy,
        Instant createdAt
) {
    public static WorkspaceSummaryResponse from(WorkspaceMember membership) {
        Workspace workspace = membership.getWorkspace();
        return new WorkspaceSummaryResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getSlug(),
                membership.getRole(),
                workspace.getCreatedBy(),
                workspace.getCreatedAt()
        );
    }
}
