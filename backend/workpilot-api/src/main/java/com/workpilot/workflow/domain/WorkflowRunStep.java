package com.workpilot.workflow.domain;

import com.workpilot.workspace.domain.WorkspaceRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Execution state of one step inside a {@link WorkflowRun}.
 */
@Entity
@Table(name = "workflow_run_steps", schema = "workflow")
public class WorkflowRunStep {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "run_id", nullable = false, updatable = false)
    private UUID runId;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "step_type", nullable = false, length = 32)
    private WorkflowStepType stepType;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_role", nullable = false, length = 32)
    private WorkspaceRole requiredRole;

    @Column(name = "config_prompt")
    private String configPrompt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private WorkflowStepStatus status = WorkflowStepStatus.PENDING;

    @Column(name = "output_summary")
    private String outputSummary;

    @Column(name = "acted_by")
    private UUID actedBy;

    @Column(name = "action_comment")
    private String actionComment;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected WorkflowRunStep() {
    }

    public WorkflowRunStep(UUID runId, WorkflowDefinitionStep template) {
        this.runId = runId;
        this.stepOrder = template.getStepOrder();
        this.name = template.getName();
        this.stepType = template.getStepType();
        this.requiredRole = template.getRequiredRole();
        this.configPrompt = template.getConfigPrompt();
        this.status = WorkflowStepStatus.PENDING;
    }

    public void markWaitingApproval() {
        if (this.startedAt == null) {
            this.startedAt = Instant.now();
        }
        this.status = WorkflowStepStatus.WAITING_APPROVAL;
    }

    public void markCompleted(String outputSummary, UUID actedBy, String comment) {
        Instant now = Instant.now();
        if (this.startedAt == null) {
            this.startedAt = now;
        }
        this.status = WorkflowStepStatus.COMPLETED;
        this.outputSummary = outputSummary;
        this.actedBy = actedBy;
        this.actionComment = comment;
        this.completedAt = now;
    }

    public void markRejected(UUID actedBy, String comment) {
        Instant now = Instant.now();
        if (this.startedAt == null) {
            this.startedAt = now;
        }
        this.status = WorkflowStepStatus.REJECTED;
        this.actedBy = actedBy;
        this.actionComment = comment;
        this.outputSummary = comment != null && !comment.isBlank()
                ? "Rejected: " + comment
                : "Rejected by reviewer";
        this.completedAt = now;
    }

    public void markFailed(String errorSummary) {
        Instant now = Instant.now();
        if (this.startedAt == null) {
            this.startedAt = now;
        }
        this.status = WorkflowStepStatus.FAILED;
        this.outputSummary = errorSummary;
        this.completedAt = now;
    }

    public void markSkipped() {
        this.status = WorkflowStepStatus.SKIPPED;
        this.completedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getRunId() {
        return runId;
    }

    public int getStepOrder() {
        return stepOrder;
    }

    public String getName() {
        return name;
    }

    public WorkflowStepType getStepType() {
        return stepType;
    }

    public WorkspaceRole getRequiredRole() {
        return requiredRole;
    }

    public String getConfigPrompt() {
        return configPrompt;
    }

    public WorkflowStepStatus getStatus() {
        return status;
    }

    public String getOutputSummary() {
        return outputSummary;
    }

    public UUID getActedBy() {
        return actedBy;
    }

    public String getActionComment() {
        return actionComment;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
