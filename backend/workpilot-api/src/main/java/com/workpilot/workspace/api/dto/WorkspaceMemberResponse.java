package com.workpilot.workspace.api.dto;

import com.workpilot.identity.service.UserSummary;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Member details within a workspace, enriched with identity profile info when available.
 */
public record WorkspaceMemberResponse(
        UUID userId,
        String email,
        String fullName,
        WorkspaceRole role,
        Instant joinedAt
) {
    public static WorkspaceMemberResponse from(WorkspaceMember member, UserSummary userSummary) {
        return new WorkspaceMemberResponse(
                member.getUserId(),
                userSummary != null ? userSummary.email() : null,
                userSummary != null ? userSummary.fullName() : null,
                member.getRole(),
                member.getCreatedAt()
        );
    }
}
