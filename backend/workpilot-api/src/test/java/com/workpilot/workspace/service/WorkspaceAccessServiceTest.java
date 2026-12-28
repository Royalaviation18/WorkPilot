package com.workpilot.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.workpilot.common.exception.ApiException;
import com.workpilot.workspace.domain.Workspace;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.repository.WorkspaceMemberRepository;
import com.workpilot.workspace.repository.WorkspaceRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class WorkspaceAccessServiceTest {

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private WorkspaceMemberRepository memberRepository;

    private WorkspaceAccessService accessService;

    @BeforeEach
    void setUp() {
        accessService = new WorkspaceAccessService(workspaceRepository, memberRepository);
    }

    @Test
    void requireAccessReturnsMembershipWhenRoleSufficient() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Workspace workspace = new Workspace("Engineering", "engineering", userId);
        WorkspaceMember member = new WorkspaceMember(workspace, userId, WorkspaceRole.ADMIN);

        when(memberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)).thenReturn(Optional.of(member));

        WorkspaceMember result = accessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);

        assertThat(result).isSameAs(member);
    }

    @Test
    void requireAccessThrowsForbiddenWhenRoleInsufficient() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Workspace workspace = new Workspace("Engineering", "engineering", userId);
        WorkspaceMember viewer = new WorkspaceMember(workspace, userId, WorkspaceRole.VIEWER);

        when(memberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)).thenReturn(Optional.of(viewer));

        assertThatThrownBy(() -> accessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void requireAccessThrowsForbiddenWhenUserNotMemberOfExistingWorkspace() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(memberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)).thenReturn(Optional.empty());
        when(workspaceRepository.existsById(workspaceId)).thenReturn(true);

        assertThatThrownBy(() -> accessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void requireAccessThrowsNotFoundWhenWorkspaceMissing() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(memberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)).thenReturn(Optional.empty());
        when(workspaceRepository.existsById(workspaceId)).thenReturn(false);

        assertThatThrownBy(() -> accessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
