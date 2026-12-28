package com.workpilot.workspace.api;

import com.workpilot.workspace.api.dto.AddWorkspaceMemberRequest;
import com.workpilot.workspace.api.dto.CreateWorkspaceRequest;
import com.workpilot.workspace.api.dto.UpdateMemberRoleRequest;
import com.workpilot.workspace.api.dto.WorkspaceMemberResponse;
import com.workpilot.workspace.api.dto.WorkspaceSummaryResponse;
import com.workpilot.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for multi-tenant workspace management and member RBAC.
 */
@RestController
@RequestMapping("/api/v1/workspaces")
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @PostMapping
    public ResponseEntity<WorkspaceSummaryResponse> createWorkspace(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateWorkspaceRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workspaceService.createWorkspace(userId, request));
    }

    @GetMapping
    public ResponseEntity<List<WorkspaceSummaryResponse>> listMyWorkspaces(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workspaceService.listMyWorkspaces(userId));
    }

    @GetMapping("/{workspaceId}")
    public ResponseEntity<WorkspaceSummaryResponse> getWorkspace(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workspaceService.getWorkspace(workspaceId, userId));
    }

    @GetMapping("/{workspaceId}/members")
    public ResponseEntity<List<WorkspaceMemberResponse>> listMembers(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workspaceService.listMembers(workspaceId, userId));
    }

    @PostMapping("/{workspaceId}/members")
    public ResponseEntity<WorkspaceMemberResponse> addMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @Valid @RequestBody AddWorkspaceMemberRequest request
    ) {
        UUID actorUserId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workspaceService.addMember(workspaceId, actorUserId, request));
    }

    @PatchMapping("/{workspaceId}/members/{memberUserId}")
    public ResponseEntity<WorkspaceMemberResponse> updateMemberRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID memberUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request
    ) {
        UUID actorUserId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(
                workspaceService.updateMemberRole(workspaceId, actorUserId, memberUserId, request)
        );
    }

    @DeleteMapping("/{workspaceId}/members/{memberUserId}")
    public ResponseEntity<Void> removeMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID memberUserId
    ) {
        UUID actorUserId = UUID.fromString(jwt.getSubject());
        workspaceService.removeMember(workspaceId, actorUserId, memberUserId);
        return ResponseEntity.noContent().build();
    }
}
