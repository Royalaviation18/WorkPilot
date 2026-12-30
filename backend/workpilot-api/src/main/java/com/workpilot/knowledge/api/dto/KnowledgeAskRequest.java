package com.workpilot.knowledge.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for workspace knowledge Q&amp;A.
 */
public record KnowledgeAskRequest(
        @NotBlank(message = "Question is required")
        @Size(min = 2, max = 500, message = "Question must be between 2 and 500 characters")
        String question,

        @Min(1)
        @Max(20)
        Integer limit
) {
}
