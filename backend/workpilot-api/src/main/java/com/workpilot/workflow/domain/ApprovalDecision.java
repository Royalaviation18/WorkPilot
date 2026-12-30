package com.workpilot.workflow.domain;

/**
 * Decision submitted for a workflow step paused at {@code WAITING_APPROVAL}.
 */
public enum ApprovalDecision {
    APPROVE,
    REJECT
}
