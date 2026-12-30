package com.workpilot.workflow.domain;

/**
 * Execution state of an individual step inside a workflow run.
 */
public enum WorkflowStepStatus {
    PENDING,
    RUNNING,
    WAITING_APPROVAL,
    COMPLETED,
    REJECTED,
    FAILED,
    SKIPPED
}
