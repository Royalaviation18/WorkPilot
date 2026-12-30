package com.workpilot.workflow.api;

import com.workpilot.workflow.api.dto.CreateWorkflowRequest;
import com.workpilot.workflow.api.dto.StartWorkflowRunRequest;
import com.workpilot.workflow.api.dto.StepDecisionRequest;
import com.workpilot.workflow.api.dto.WorkflowDefinitionResponse;
import com.workpilot.workflow.api.dto.WorkflowRunResponse;
import com.workpilot.workflow.service.WorkflowService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Workspace-scoped REST endpoints for workflow definitions, execution runs, approvals, and audit trails.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/workflows")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping
    public ResponseEntity<List<WorkflowDefinitionResponse>> listDefinitions(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workflowService.listDefinitions(workspaceId, userId));
    }

    @PostMapping
    public ResponseEntity<WorkflowDefinitionResponse> createDefinition(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @Valid @RequestBody CreateWorkflowRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.createDefinition(workspaceId, userId, request));
    }

    @DeleteMapping("/{workflowId}")
    public ResponseEntity<Void> deleteDefinition(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID workflowId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        workflowService.deleteDefinition(workspaceId, workflowId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{workflowId}/runs")
    public ResponseEntity<WorkflowRunResponse> startRun(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID workflowId,
            @Valid @RequestBody(required = false) StartWorkflowRunRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.startRun(workspaceId, workflowId, userId, request));
    }

    @GetMapping("/runs")
    public ResponseEntity<List<WorkflowRunResponse>> listRuns(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workflowService.listRuns(workspaceId, userId));
    }

    @GetMapping("/runs/{runId}")
    public ResponseEntity<WorkflowRunResponse> getRun(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID runId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workflowService.getRun(workspaceId, runId, userId));
    }

    @PostMapping("/runs/{runId}/steps/{stepOrder}/decision")
    public ResponseEntity<WorkflowRunResponse> decideStep(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID runId,
            @PathVariable int stepOrder,
            @Valid @RequestBody StepDecisionRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workflowService.decideStep(workspaceId, runId, stepOrder, userId, request));
    }

    @PostMapping("/runs/{runId}/cancel")
    public ResponseEntity<WorkflowRunResponse> cancelRun(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID runId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(workflowService.cancelRun(workspaceId, runId, userId));
    }
}
