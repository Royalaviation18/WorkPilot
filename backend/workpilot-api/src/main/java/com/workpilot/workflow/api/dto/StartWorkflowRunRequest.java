package com.workpilot.workflow.api.dto;

import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Optional runtime context when triggering a workflow execution run.
 */
public record StartWorkflowRunRequest(
        UUID documentId,

        @Size(max = 1000, message = "Input text must not exceed 1000 characters")
        String inputText
) {
}
