package com.workpilot.workflow.api.dto;

import com.workpilot.identity.service.UserSummary;
import com.workpilot.workflow.domain.WorkflowAuditLog;
import com.workpilot.workflow.domain.WorkflowRun;
import com.workpilot.workflow.domain.WorkflowRunStatus;
import com.workpilot.workflow.domain.WorkflowRunStep;
import com.workpilot.workflow.domain.WorkflowStepStatus;
import com.workpilot.workflow.domain.WorkflowStepType;
import com.workpilot.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Full execution state, step statuses, and audit trail for a workflow run.
 */
public record WorkflowRunResponse(
        UUID id,
        UUID workspaceId,
        UUID workflowId,
        String workflowName,
        UUID triggeredBy,
        String triggeredByName,
        UUID documentId,
        String inputText,
        WorkflowRunStatus status,
        int currentStepOrder,
        Instant startedAt,
        Instant completedAt,
        Instant createdAt,
        List<RunStepResponse> steps,
        List<AuditLogResponse> auditLogs
) {
    public static WorkflowRunResponse from(
            WorkflowRun run,
            List<WorkflowRunStep> steps,
            List<WorkflowAuditLog> auditLogs,
            Map<UUID, UserSummary> users
    ) {
        return new WorkflowRunResponse(
                run.getId(),
                run.getWorkspaceId(),
                run.getWorkflowId(),
                run.getWorkflowName(),
                run.getTriggeredBy(),
                resolveDisplayName(users, run.getTriggeredBy()),
                run.getDocumentId(),
                run.getInputText(),
                run.getStatus(),
                run.getCurrentStepOrder(),
                run.getStartedAt(),
                run.getCompletedAt(),
                run.getCreatedAt(),
                steps.stream().map(step -> RunStepResponse.from(step, users)).toList(),
                auditLogs.stream().map(log -> AuditLogResponse.from(log, users)).toList()
        );
    }

    private static String resolveDisplayName(Map<UUID, UserSummary> users, UUID userId) {
        if (userId == null) {
            return null;
        }
        UserSummary summary = users.get(userId);
        return summary != null ? summary.fullName() : null;
    }

    /**
     * Step status and output inside a workflow run.
     */
    public record RunStepResponse(
            UUID id,
            int stepOrder,
            String name,
            WorkflowStepType stepType,
            WorkspaceRole requiredRole,
            String configPrompt,
            WorkflowStepStatus status,
            String outputSummary,
            UUID actedBy,
            String actedByName,
            String actionComment,
            Instant startedAt,
            Instant completedAt
    ) {
        public static RunStepResponse from(WorkflowRunStep step, Map<UUID, UserSummary> users) {
            return new RunStepResponse(
                    step.getId(),
                    step.getStepOrder(),
                    step.getName(),
                    step.getStepType(),
                    step.getRequiredRole(),
                    step.getConfigPrompt(),
                    step.getStatus(),
                    step.getOutputSummary(),
                    step.getActedBy(),
                    resolveDisplayName(users, step.getActedBy()),
                    step.getActionComment(),
                    step.getStartedAt(),
                    step.getCompletedAt()
            );
        }
    }

    /**
     * Audit log entry recording who acted on a run/step and when.
     */
    public record AuditLogResponse(
            UUID id,
            Integer stepOrder,
            UUID actorId,
            String actorName,
            String action,
            String details,
            Instant createdAt
    ) {
        public static AuditLogResponse from(WorkflowAuditLog log, Map<UUID, UserSummary> users) {
            return new AuditLogResponse(
                    log.getId(),
                    log.getStepOrder(),
                    log.getActorId(),
                    resolveDisplayName(users, log.getActorId()),
                    log.getAction(),
                    log.getDetails(),
                    log.getCreatedAt()
            );
        }
    }
}
