package com.workpilot.workflow.domain;

/**
 * Lifecycle status of a workflow execution run.
 */
public enum WorkflowRunStatus {
    PENDING,
    RUNNING,
    WAITING_APPROVAL,
    COMPLETED,
    REJECTED,
    FAILED,
    CANCELLED
}
