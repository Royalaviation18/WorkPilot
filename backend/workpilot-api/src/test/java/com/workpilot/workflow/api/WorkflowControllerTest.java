package com.workpilot.workflow.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.workpilot.common.config.SecurityConfig;
import com.workpilot.workflow.api.dto.WorkflowDefinitionResponse;
import com.workpilot.workflow.api.dto.WorkflowRunResponse;
import com.workpilot.workflow.domain.WorkflowRunStatus;
import com.workpilot.workflow.domain.WorkflowStepType;
import com.workpilot.workflow.service.WorkflowService;
import com.workpilot.workspace.domain.WorkspaceRole;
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

@WebMvcTest(WorkflowController.class)
@Import(SecurityConfig.class)
class WorkflowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WorkflowService workflowService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void workflowEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/workflows", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createListRunApproveAndDeleteWorkForAuthenticatedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        UUID workflowId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();

        WorkflowDefinitionResponse defResponse = new WorkflowDefinitionResponse(
                workflowId,
                workspaceId,
                "Spec Review",
                "Check and approve",
                userId,
                true,
                Instant.now(),
                Instant.now(),
                List.of(new WorkflowDefinitionResponse.StepResponse(
                        UUID.randomUUID(),
                        1,
                        "Approve",
                        WorkflowStepType.APPROVAL,
                        WorkspaceRole.ADMIN,
                        null
                ))
        );

        WorkflowRunResponse waitingRun = new WorkflowRunResponse(
                runId,
                workspaceId,
                workflowId,
                "Spec Review",
                userId,
                "Rohit",
                null,
                "Check spec",
                WorkflowRunStatus.WAITING_APPROVAL,
                1,
                Instant.now(),
                null,
                Instant.now(),
                List.of(),
                List.of()
        );

        when(workflowService.createDefinition(eq(workspaceId), eq(userId), any())).thenReturn(defResponse);
        when(workflowService.listDefinitions(workspaceId, userId)).thenReturn(List.of(defResponse));
        when(workflowService.startRun(eq(workspaceId), eq(workflowId), eq(userId), any())).thenReturn(waitingRun);
        when(workflowService.decideStep(eq(workspaceId), eq(runId), eq(1), eq(userId), any())).thenReturn(waitingRun);

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/workflows", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Spec Review\",\"steps\":[{\"name\":\"Approve\",\"stepType\":\"APPROVAL\"}]}")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Spec Review"));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/workflows", workspaceId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(workflowId.toString()));

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/workflows/{workflowId}/runs", workspaceId, workflowId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inputText\":\"Check spec\"}")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING_APPROVAL"));

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/workflows/runs/{runId}/steps/1/decision",
                        workspaceId, runId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"comment\":\"Approved\"}")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(runId.toString()));

        mockMvc.perform(delete("/api/v1/workspaces/{workspaceId}/workflows/{workflowId}", workspaceId, workflowId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isNoContent());

        verify(workflowService).deleteDefinition(workspaceId, workflowId, userId);
    }
}
