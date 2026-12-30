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
import java.util.UUID;

/**
 * Ordered step template belonging to a {@link WorkflowDefinition}.
 */
@Entity
@Table(name = "workflow_definition_steps", schema = "workflow")
public class WorkflowDefinitionStep {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "workflow_id", nullable = false, updatable = false)
    private UUID workflowId;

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

    protected WorkflowDefinitionStep() {
    }

    public WorkflowDefinitionStep(
            UUID workflowId,
            int stepOrder,
            String name,
            WorkflowStepType stepType,
            WorkspaceRole requiredRole,
            String configPrompt
    ) {
        this.workflowId = workflowId;
        this.stepOrder = stepOrder;
        this.name = name;
        this.stepType = stepType;
        this.requiredRole = requiredRole;
        this.configPrompt = configPrompt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getWorkflowId() {
        return workflowId;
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
}
