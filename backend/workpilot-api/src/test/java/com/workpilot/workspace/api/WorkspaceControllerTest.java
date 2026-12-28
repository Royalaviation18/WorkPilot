package com.workpilot.workspace.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workpilot.common.config.SecurityConfig;
import com.workpilot.workspace.api.dto.AddWorkspaceMemberRequest;
import com.workpilot.workspace.api.dto.CreateWorkspaceRequest;
import com.workpilot.workspace.api.dto.UpdateMemberRoleRequest;
import com.workpilot.workspace.api.dto.WorkspaceMemberResponse;
import com.workpilot.workspace.api.dto.WorkspaceSummaryResponse;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(WorkspaceController.class)
@Import(SecurityConfig.class)
class WorkspaceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private WorkspaceService workspaceService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void workspacesEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/workspaces"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createWorkspaceReturnsCreatedForAuthenticatedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        when(workspaceService.createWorkspace(eq(userId), any(CreateWorkspaceRequest.class)))
                .thenReturn(new WorkspaceSummaryResponse(
                        workspaceId,
                        "Backend Team",
                        "backend-team",
                        WorkspaceRole.OWNER,
                        userId,
                        Instant.now()
                ));

        mockMvc.perform(post("/api/v1/workspaces")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateWorkspaceRequest("Backend Team", "backend-team")
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(workspaceId.toString()))
                .andExpect(jsonPath("$.slug").value("backend-team"))
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void createWorkspaceValidatesSlugFormat() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/workspaces")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateWorkspaceRequest("Backend Team", "Invalid Slug!")
                        )))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.slug").exists());
    }

    @Test
    void listWorkspacesReturnsUserWorkspaces() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        when(workspaceService.listMyWorkspaces(userId)).thenReturn(List.of(
                new WorkspaceSummaryResponse(
                        workspaceId,
                        "Personal",
                        "personal",
                        WorkspaceRole.OWNER,
                        userId,
                        Instant.now()
                )
        ));

        mockMvc.perform(get("/api/v1/workspaces")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(workspaceId.toString()))
                .andExpect(jsonPath("$[0].role").value("OWNER"));
    }

    @Test
    void memberLifecycleEndpointsDelegateToWorkspaceService() throws Exception {
        UUID actorId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();

        when(workspaceService.addMember(eq(workspaceId), eq(actorId), any(AddWorkspaceMemberRequest.class)))
                .thenReturn(new WorkspaceMemberResponse(
                        memberId, "bob@example.com", "Bob", WorkspaceRole.MEMBER, Instant.now()
                ));
        when(workspaceService.updateMemberRole(
                eq(workspaceId), eq(actorId), eq(memberId), any(UpdateMemberRoleRequest.class)
        ))
                .thenReturn(new WorkspaceMemberResponse(
                        memberId, "bob@example.com", "Bob", WorkspaceRole.ADMIN, Instant.now()
                ));

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/members", workspaceId)
                        .with(jwt().jwt(builder -> builder.subject(actorId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AddWorkspaceMemberRequest("bob@example.com", WorkspaceRole.MEMBER)
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MEMBER"));

        mockMvc.perform(patch("/api/v1/workspaces/{workspaceId}/members/{memberUserId}", workspaceId, memberId)
                        .with(jwt().jwt(builder -> builder.subject(actorId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateMemberRoleRequest(WorkspaceRole.ADMIN)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(delete("/api/v1/workspaces/{workspaceId}/members/{memberUserId}", workspaceId, memberId)
                        .with(jwt().jwt(builder -> builder.subject(actorId.toString()))))
                .andExpect(status().isNoContent());

        verify(workspaceService).removeMember(workspaceId, actorId, memberId);
    }
}
