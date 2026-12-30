package com.workpilot.workflow.api.dto;

import com.workpilot.workflow.domain.WorkflowDefinition;
import com.workpilot.workflow.domain.WorkflowDefinitionStep;
import com.workpilot.workflow.domain.WorkflowStepType;
import com.workpilot.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response representation of a workspace workflow template and its ordered steps.
 */
public record WorkflowDefinitionResponse(
        UUID id,
        UUID workspaceId,
        String name,
        String description,
        UUID createdBy,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        List<StepResponse> steps
) {
    public static WorkflowDefinitionResponse from(
            WorkflowDefinition definition,
            List<WorkflowDefinitionStep> steps
    ) {
        return new WorkflowDefinitionResponse(
                definition.getId(),
                definition.getWorkspaceId(),
                definition.getName(),
                definition.getDescription(),
                definition.getCreatedBy(),
                definition.isActive(),
                definition.getCreatedAt(),
                definition.getUpdatedAt(),
                steps.stream().map(StepResponse::from).toList()
        );
    }

    /**
     * Ordered step definition included in {@link WorkflowDefinitionResponse}.
     */
    public record StepResponse(
            UUID id,
            int stepOrder,
            String name,
            WorkflowStepType stepType,
            WorkspaceRole requiredRole,
            String configPrompt
    ) {
        public static StepResponse from(WorkflowDefinitionStep step) {
            return new StepResponse(
                    step.getId(),
                    step.getStepOrder(),
                    step.getName(),
                    step.getStepType(),
                    step.getRequiredRole(),
                    step.getConfigPrompt()
            );
        }
    }
}
