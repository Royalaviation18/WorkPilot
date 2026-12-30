package com.workpilot.workflow.api.dto;

import com.workpilot.workflow.domain.ApprovalDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for approving or rejecting a paused workflow approval step.
 */
public record StepDecisionRequest(
        @NotNull(message = "Decision is required")
        ApprovalDecision decision,

        @Size(max = 1000, message = "Comment must not exceed 1000 characters")
        String comment
) {
}
