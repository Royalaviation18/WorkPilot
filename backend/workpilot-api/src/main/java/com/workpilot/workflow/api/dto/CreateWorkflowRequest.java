package com.workpilot.workflow.api.dto;

import com.workpilot.workflow.domain.WorkflowStepType;
import com.workpilot.workspace.domain.WorkspaceRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request body for creating a workspace workflow definition with ordered steps.
 */
public record CreateWorkflowRequest(
        @NotBlank(message = "Workflow name is required")
        @Size(min = 2, max = 150, message = "Workflow name must be between 2 and 150 characters")
        String name,

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @NotEmpty(message = "At least one step is required")
        @Size(max = 15, message = "A workflow can contain at most 15 steps")
        @Valid
        List<StepRequest> steps
) {
    /**
     * Ordered step specification in a new workflow definition.
     */
    public record StepRequest(
            @NotBlank(message = "Step name is required")
            @Size(min = 2, max = 150, message = "Step name must be between 2 and 150 characters")
            String name,

            @NotNull(message = "Step type is required")
            WorkflowStepType stepType,

            WorkspaceRole requiredRole,

            @Size(max = 1000, message = "Step prompt must not exceed 1000 characters")
            String configPrompt
    ) {
    }
}
