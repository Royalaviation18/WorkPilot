package com.workpilot.workspace.service;

import com.workpilot.common.exception.ApiException;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.repository.WorkspaceMemberRepository;
import com.workpilot.workspace.repository.WorkspaceRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reusable tenant-isolation and RBAC guard for all workspace-scoped operations.
 */
@Service
@Transactional(readOnly = true)
public class WorkspaceAccessService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository memberRepository;

    public WorkspaceAccessService(
            WorkspaceRepository workspaceRepository,
            WorkspaceMemberRepository memberRepository
    ) {
        this.workspaceRepository = workspaceRepository;
        this.memberRepository = memberRepository;
    }

    public WorkspaceMember requireAccess(UUID workspaceId, UUID userId, WorkspaceRole minimumRole) {
        WorkspaceMember membership = memberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> workspaceRepository.existsById(workspaceId)
                        ? ApiException.forbidden("You are not a member of this workspace")
                        : ApiException.notFound("Workspace not found"));

        if (!membership.getRole().hasAtLeast(minimumRole)) {
            throw ApiException.forbidden("Insufficient workspace permissions");
        }

        return membership;
    }
}
