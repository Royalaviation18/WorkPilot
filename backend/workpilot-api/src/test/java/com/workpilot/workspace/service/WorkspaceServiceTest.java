package com.workpilot.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class WorkspaceServiceTest {

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private WorkspaceMemberRepository memberRepository;

    @Mock
    private WorkspaceAccessService accessService;

    @Mock
    private UserDirectory userDirectory;

    private WorkspaceService workspaceService;

    @BeforeEach
    void setUp() {
        workspaceService = new WorkspaceService(
                workspaceRepository,
                memberRepository,
                accessService,
                userDirectory
        );
    }

    @Test
    void createWorkspaceGeneratesSlugAndAssignsCreatorAsOwner() {
        UUID userId = UUID.randomUUID();
        when(workspaceRepository.existsBySlug("backend-team")).thenReturn(false);
        when(workspaceRepository.saveAndFlush(any(Workspace.class))).thenAnswer(invocation -> {
            Workspace saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(saved, "createdAt", Instant.now());
            return saved;
        });
        when(memberRepository.save(any(WorkspaceMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkspaceSummaryResponse response = workspaceService.createWorkspace(
                userId,
                new CreateWorkspaceRequest("Backend Team", null)
        );

        assertThat(response.name()).isEqualTo("Backend Team");
        assertThat(response.slug()).isEqualTo("backend-team");
        assertThat(response.role()).isEqualTo(WorkspaceRole.OWNER);
        assertThat(response.createdBy()).isEqualTo(userId);
    }

    @Test
    void createWorkspaceRejectsDuplicateExplicitSlug() {
        when(workspaceRepository.existsBySlug("backend-team")).thenReturn(true);

        assertThatThrownBy(() -> workspaceService.createWorkspace(
                UUID.randomUUID(),
                new CreateWorkspaceRequest("Backend Team", "backend-team")
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void addMemberPreventsAdminFromAssigningOwnerRole() {
        UUID workspaceId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Workspace workspace = new Workspace("Backend", "backend", UUID.randomUUID());
        WorkspaceMember adminMembership = new WorkspaceMember(workspace, adminId, WorkspaceRole.ADMIN);

        when(accessService.requireAccess(workspaceId, adminId, WorkspaceRole.ADMIN)).thenReturn(adminMembership);

        assertThatThrownBy(() -> workspaceService.addMember(
                workspaceId,
                adminId,
                new AddWorkspaceMemberRequest("bob@example.com", WorkspaceRole.OWNER)
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void addMemberAddsActiveUserAndReturnsEnrichedResponse() {
        UUID workspaceId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID bobId = UUID.randomUUID();
        Workspace workspace = new Workspace("Backend", "backend", ownerId);
        WorkspaceMember ownerMembership = new WorkspaceMember(workspace, ownerId, WorkspaceRole.OWNER);

        when(accessService.requireAccess(workspaceId, ownerId, WorkspaceRole.ADMIN)).thenReturn(ownerMembership);
        when(userDirectory.findByEmail("bob@example.com"))
                .thenReturn(Optional.of(new UserSummary(bobId, "bob@example.com", "Bob", true)));
        when(memberRepository.findByWorkspaceIdAndUserId(workspaceId, bobId)).thenReturn(Optional.empty());
        when(memberRepository.save(any(WorkspaceMember.class))).thenAnswer(invocation -> {
            WorkspaceMember saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "createdAt", Instant.now());
            return saved;
        });

        WorkspaceMemberResponse response = workspaceService.addMember(
                workspaceId,
                ownerId,
                new AddWorkspaceMemberRequest("bob@example.com", WorkspaceRole.MEMBER)
        );

        assertThat(response.userId()).isEqualTo(bobId);
        assertThat(response.email()).isEqualTo("bob@example.com");
        assertThat(response.fullName()).isEqualTo("Bob");
        assertThat(response.role()).isEqualTo(WorkspaceRole.MEMBER);
    }

    @Test
    void updateMemberRoleBlocksDemotingLastOwner() {
        UUID workspaceId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        Workspace workspace = new Workspace("Backend", "backend", ownerId);
        WorkspaceMember ownerMembership = new WorkspaceMember(workspace, ownerId, WorkspaceRole.OWNER);

        when(accessService.requireAccess(workspaceId, ownerId, WorkspaceRole.ADMIN)).thenReturn(ownerMembership);
        when(memberRepository.findByWorkspaceIdAndUserId(workspaceId, ownerId))
                .thenReturn(Optional.of(ownerMembership));
        when(memberRepository.countByWorkspaceIdAndRole(workspaceId, WorkspaceRole.OWNER)).thenReturn(1L);

        assertThatThrownBy(() -> workspaceService.updateMemberRole(
                workspaceId,
                ownerId,
                ownerId,
                new UpdateMemberRoleRequest(WorkspaceRole.ADMIN)
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void removeMemberAllowsVoluntaryLeaveWhenAnotherOwnerExists() {
        UUID workspaceId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        Workspace workspace = new Workspace("Backend", "backend", ownerId);
        WorkspaceMember ownerMembership = new WorkspaceMember(workspace, ownerId, WorkspaceRole.OWNER);

        when(accessService.requireAccess(workspaceId, ownerId, WorkspaceRole.VIEWER)).thenReturn(ownerMembership);
        when(memberRepository.findByWorkspaceIdAndUserId(workspaceId, ownerId))
                .thenReturn(Optional.of(ownerMembership));
        when(memberRepository.countByWorkspaceIdAndRole(workspaceId, WorkspaceRole.OWNER)).thenReturn(2L);

        workspaceService.removeMember(workspaceId, ownerId, ownerId);

        verify(memberRepository).delete(ownerMembership);
    }
}
