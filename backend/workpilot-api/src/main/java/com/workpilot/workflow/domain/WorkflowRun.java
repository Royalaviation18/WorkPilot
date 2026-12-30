package com.workpilot.workflow.domain;

import com.workpilot.common.persistence.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Execution instance of a workspace workflow stored in {@code workflow.workflow_runs}.
 */
@Entity
@Table(name = "workflow_runs", schema = "workflow")
public class WorkflowRun extends BaseAuditEntity {

    @Column(name = "workspace_id", nullable = false, updatable = false)
    private UUID workspaceId;

    @Column(name = "workflow_id", nullable = false, updatable = false)
    private UUID workflowId;

    @Column(name = "workflow_name", nullable = false, length = 150)
    private String workflowName;

    @Column(name = "triggered_by", nullable = false, updatable = false)
    private UUID triggeredBy;

    @Column(name = "document_id")
    private UUID documentId;

    @Column(name = "input_text")
    private String inputText;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private WorkflowRunStatus status = WorkflowRunStatus.PENDING;

    @Column(name = "current_step_order", nullable = false)
    private int currentStepOrder;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected WorkflowRun() {
    }

    public WorkflowRun(
            UUID workspaceId,
            UUID workflowId,
            String workflowName,
            UUID triggeredBy,
            UUID documentId,
            String inputText
    ) {
        this.workspaceId = workspaceId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.triggeredBy = triggeredBy;
        this.documentId = documentId;
        this.inputText = inputText;
        this.status = WorkflowRunStatus.RUNNING;
        this.startedAt = Instant.now();
    }

    public void awaitApproval(int stepOrder) {
        this.status = WorkflowRunStatus.WAITING_APPROVAL;
        this.currentStepOrder = stepOrder;
    }

    public void markRunning(int stepOrder) {
        this.status = WorkflowRunStatus.RUNNING;
        this.currentStepOrder = stepOrder;
    }

    public void markCompleted(int lastStepOrder) {
        this.status = WorkflowRunStatus.COMPLETED;
        this.currentStepOrder = lastStepOrder;
        this.completedAt = Instant.now();
    }

    public void markRejected(int stepOrder) {
        this.status = WorkflowRunStatus.REJECTED;
        this.currentStepOrder = stepOrder;
        this.completedAt = Instant.now();
    }

    public void markFailed(int stepOrder) {
        this.status = WorkflowRunStatus.FAILED;
        this.currentStepOrder = stepOrder;
        this.completedAt = Instant.now();
    }

    public void markCancelled() {
        this.status = WorkflowRunStatus.CANCELLED;
        this.completedAt = Instant.now();
    }

    public UUID getWorkspaceId() {
        return workspaceId;
    }

    public UUID getWorkflowId() {
        return workflowId;
    }

    public String getWorkflowName() {
        return workflowName;
    }

    public UUID getTriggeredBy() {
        return triggeredBy;
    }

    public UUID getDocumentId() {
        return documentId;
    }

    public String getInputText() {
        return inputText;
    }

    public WorkflowRunStatus getStatus() {
        return status;
    }

    public int getCurrentStepOrder() {
        return currentStepOrder;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
