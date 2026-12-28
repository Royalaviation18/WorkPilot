package com.workpilot.workspace.service;

import com.workpilot.common.exception.ApiException;
import com.workpilot.identity.service.UserDirectory;
import com.workpilot.identity.service.UserSummary;
import com.workpilot.workspace.api.dto.AddWorkspaceMemberRequest;
import com.workpilot.workspace.api.dto.CreateWorkspaceRequest;
import com.workpilot.workspace.api.dto.UpdateMemberRoleRequest;
import com.workpilot.workspace.api.dto.WorkspaceMemberResponse;
import com.workpilot.workspace.api.dto.WorkspaceSummaryResponse;
import com.workpilot.workspace.domain.Workspace;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.repository.WorkspaceMemberRepository;
import com.workpilot.workspace.repository.WorkspaceRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages workspace creation, listing, and member RBAC lifecycle.
 */
@Service
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository memberRepository;
    private final WorkspaceAccessService accessService;
    private final UserDirectory userDirectory;

    public WorkspaceService(
            WorkspaceRepository workspaceRepository,
            WorkspaceMemberRepository memberRepository,
            WorkspaceAccessService accessService,
            UserDirectory userDirectory
    ) {
        this.workspaceRepository = workspaceRepository;
        this.memberRepository = memberRepository;
        this.accessService = accessService;
        this.userDirectory = userDirectory;
    }

    @Transactional
    public WorkspaceSummaryResponse createWorkspace(UUID creatorUserId, CreateWorkspaceRequest request) {
        String trimmedName = request.name().trim();
        String slug = resolveUniqueSlug(trimmedName, request.slug());

        Workspace workspace = new Workspace(trimmedName, slug, creatorUserId);
        try {
            workspace = workspaceRepository.saveAndFlush(workspace);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("Workspace slug is already in use");
        }

        WorkspaceMember ownerMembership = new WorkspaceMember(workspace, creatorUserId, WorkspaceRole.OWNER);
        ownerMembership = memberRepository.save(ownerMembership);

        return WorkspaceSummaryResponse.from(ownerMembership);
    }

    @Transactional(readOnly = true)
    public List<WorkspaceSummaryResponse> listMyWorkspaces(UUID userId) {
        return memberRepository.findAllByUserIdWithWorkspace(userId).stream()
                .map(WorkspaceSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public WorkspaceSummaryResponse getWorkspace(UUID workspaceId, UUID userId) {
        WorkspaceMember membership = accessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);
        return WorkspaceSummaryResponse.from(membership);
    }

    @Transactional(readOnly = true)
    public List<WorkspaceMemberResponse> listMembers(UUID workspaceId, UUID userId) {
        accessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);

        List<WorkspaceMember> members = memberRepository.findAllByWorkspaceIdOrderByCreatedAtAsc(workspaceId);
        List<UUID> userIds = members.stream().map(WorkspaceMember::getUserId).toList();
        Map<UUID, UserSummary> profiles = userDirectory.findAllByIds(userIds);

        return members.stream()
                .map(member -> WorkspaceMemberResponse.from(member, profiles.get(member.getUserId())))
                .toList();
    }

    @Transactional
    public WorkspaceMemberResponse addMember(UUID workspaceId, UUID actorUserId, AddWorkspaceMemberRequest request) {
        WorkspaceMember actor = accessService.requireAccess(workspaceId, actorUserId, WorkspaceRole.ADMIN);

        if (request.role() == WorkspaceRole.OWNER && actor.getRole() != WorkspaceRole.OWNER) {
            throw ApiException.forbidden("Only workspace owners can assign the OWNER role");
        }

        UserSummary targetUser = userDirectory.findByEmail(request.email())
                .filter(UserSummary::active)
                .orElseThrow(() -> ApiException.notFound("Registered user not found for email"));

        if (memberRepository.findByWorkspaceIdAndUserId(workspaceId, targetUser.id()).isPresent()) {
            throw ApiException.conflict("User is already a member of this workspace");
        }

        WorkspaceMember added = memberRepository.save(
                new WorkspaceMember(actor.getWorkspace(), targetUser.id(), request.role())
        );
        return WorkspaceMemberResponse.from(added, targetUser);
    }

    @Transactional
    public WorkspaceMemberResponse updateMemberRole(
            UUID workspaceId,
            UUID actorUserId,
            UUID targetUserId,
            UpdateMemberRoleRequest request
    ) {
        WorkspaceMember actor = accessService.requireAccess(workspaceId, actorUserId, WorkspaceRole.ADMIN);
        WorkspaceMember target = memberRepository.findByWorkspaceIdAndUserId(workspaceId, targetUserId)
                .orElseThrow(() -> ApiException.notFound("Workspace member not found"));

        boolean involvesOwnerRole = target.getRole() == WorkspaceRole.OWNER || request.role() == WorkspaceRole.OWNER;
        if (involvesOwnerRole && actor.getRole() != WorkspaceRole.OWNER) {
            throw ApiException.forbidden("Only workspace owners can modify or grant the OWNER role");
        }

        if (target.getRole() == WorkspaceRole.OWNER && request.role() != WorkspaceRole.OWNER) {
            ensureNotLastOwner(workspaceId);
        }

        target.updateRole(request.role());
        target = memberRepository.save(target);

        UserSummary profile = userDirectory.findAllByIds(List.of(targetUserId)).get(targetUserId);
        return WorkspaceMemberResponse.from(target, profile);
    }

    @Transactional
    public void removeMember(UUID workspaceId, UUID actorUserId, UUID targetUserId) {
        WorkspaceMember actor = accessService.requireAccess(workspaceId, actorUserId, WorkspaceRole.VIEWER);
        boolean selfRemoval = actorUserId.equals(targetUserId);

        if (!selfRemoval && !actor.getRole().hasAtLeast(WorkspaceRole.ADMIN)) {
            throw ApiException.forbidden("Insufficient workspace permissions");
        }

        WorkspaceMember target = memberRepository.findByWorkspaceIdAndUserId(workspaceId, targetUserId)
                .orElseThrow(() -> ApiException.notFound("Workspace member not found"));

        if (!selfRemoval && target.getRole() == WorkspaceRole.OWNER && actor.getRole() != WorkspaceRole.OWNER) {
            throw ApiException.forbidden("Only workspace owners can remove another owner");
        }

        if (target.getRole() == WorkspaceRole.OWNER) {
            ensureNotLastOwner(workspaceId);
        }

        memberRepository.delete(target);
    }

    private void ensureNotLastOwner(UUID workspaceId) {
        if (memberRepository.countByWorkspaceIdAndRole(workspaceId, WorkspaceRole.OWNER) <= 1) {
            throw ApiException.badRequest("Workspace must have at least one OWNER");
        }
    }

    private String resolveUniqueSlug(String name, String requestedSlug) {
        if (requestedSlug != null && !requestedSlug.isBlank()) {
            String normalized = requestedSlug.trim().toLowerCase(Locale.ROOT);
            if (workspaceRepository.existsBySlug(normalized)) {
                throw ApiException.conflict("Workspace slug is already in use");
            }
            return normalized;
        }

        String base = toSlug(name);
        if (!workspaceRepository.existsBySlug(base)) {
            return base;
        }

        String suffix = "-" + UUID.randomUUID().toString().substring(0, 6);
        int maxBaseLen = Math.min(base.length(), 80 - suffix.length());
        return base.substring(0, maxBaseLen) + suffix;
    }

    private static String toSlug(String name) {
        String slug = name.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.length() < 2) {
            return "workspace-" + UUID.randomUUID().toString().substring(0, 6);
        }
        return slug.length() > 80 ? slug.substring(0, 80).replaceAll("-+$", "") : slug;
    }
}
